package eu.kanade.tachiyomi.data.sync.drive

import android.content.Context
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.backup.drive.DriveBackupClient
import eu.kanade.tachiyomi.data.backup.drive.driveErrorMessage
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupSourcePreferences
import eu.kanade.tachiyomi.data.sync.SyncNotifier
import eu.kanade.tachiyomi.data.sync.service.SyncData
import eu.kanade.tachiyomi.data.sync.service.SyncService
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.service.BackupEncryption
import tachiyomi.i18n.kmk.KMR
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Syncs the user's phones through a file in their own Google Drive. The file is always encrypted with a password that
 * all the phones share, so Google can't read it.
 *
 * Every sync adds a new file first and only then deletes the ones it has read. If two phones sync at the same time
 * there are two files afterwards, and the next sync brings them together, so nothing gets lost.
 */
class DriveSyncService(
    context: Context,
    json: Json,
    syncPreferences: SyncPreferences,
    private val notifier: SyncNotifier,
    private val client: DriveBackupClient,
    private val encryption: BackupEncryption,
    private val userData: SyncedUserData,
    private val protoBuf: ProtoBuf,
) : SyncService(context, json, syncPreferences) {

    override suspend fun doSync(syncData: SyncData): Backup? {
        return try {
            sync(syncData.backup ?: return null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: BackupEncryption.PasswordRequiredException) {
            logcat(LogPriority.ERROR, e)
            notifier.showSyncError(context.stringResource(KMR.strings.drive_sync_wrong_password))
            null
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Sync with Google Drive failed" }
            notifier.showSyncError(context.driveErrorMessage(e))
            null
        }
    }

    /** @return what to take over on this phone. */
    suspend fun sync(local: Backup): Backup {
        // It must never leave the phone without encryption
        if (!encryption.isEnabled()) throw BackupEncryption.PasswordRequiredException()

        val files = client.getSyncFiles()
        val remotes = files.map { decode(client.download(it)) }
        val merged = remotes.fold(local) { result, remote ->
            mergeSyncData(SyncData(backup = result), SyncData(backup = remote)).backup ?: result
        }

        val remotePreferences = remotes.flatMap { it.backupPreferences }.distinctBy { it.key }
        val userPreferences = mergeUserData(remotes, onlyPrivate = !syncPreferences.getSyncSettings().appSettings)
        val userKeys = userPreferences.mapTo(HashSet()) { it.key }

        val shared = merged.copy(
            backupPreferences = local.backupPreferences.orElse(remotePreferences).filter { it.key !in userKeys } +
                userPreferences,
            backupSourcePreferences = local.backupSourcePreferences.orElseSources(
                remotes.flatMap { it.backupSourcePreferences },
            ),
            // The other sync services leave these out, but a new phone needs them
            backupExtensionStores = local.backupExtensionStores.ifEmpty {
                remotes.firstNotNullOfOrNull { remote -> remote.backupExtensionStores.ifEmpty { null } }.orEmpty()
            },
            backupFeeds = local.backupFeeds.ifEmpty {
                remotes.firstNotNullOfOrNull { remote -> remote.backupFeeds.ifEmpty { null } }.orEmpty()
            },
        )
        client.uploadSyncFile(encode(shared), syncPreferences.uniqueDeviceID())
        userData.saveBase(userPreferences)
        files.forEach { client.delete(it.id) }

        // Otherwise the first sync of a phone would only send its library, and not get the one from the other phones
        if (remotes.isNotEmpty() && syncPreferences.lastSyncTimestamp.get() == 0L) {
            syncPreferences.lastSyncTimestamp.set(1L)
        }

        // Settings that this phone has already stay as they are, and the user's data was taken over above
        val localKeys = local.backupPreferences.mapTo(HashSet()) { it.key }
        val localSourceKeys = local.backupSourcePreferences.associate { source ->
            source.sourceKey to source.prefs.mapTo(HashSet()) { it.key }
        }
        return shared.copy(
            backupPreferences = shared.backupPreferences.filter { it.key !in localKeys && it.key !in userKeys },
            backupSourcePreferences = shared.backupSourcePreferences.map { source ->
                source.copy(prefs = source.prefs.filter { it.key !in localSourceKeys[source.sourceKey].orEmpty() })
            },
        )
    }

    private fun mergeUserData(remotes: List<Backup>, onlyPrivate: Boolean): List<BackupPreference> {
        if (remotes.isEmpty()) return userData.merge(emptyList(), onlyPrivate)
        // Each time with what it already took over from the ones before
        return remotes.map { userData.merge(it.backupPreferences, onlyPrivate) }.last()
    }

    private fun List<BackupPreference>.orElse(others: List<BackupPreference>): List<BackupPreference> {
        return (this + others).distinctBy { it.key }
    }

    private fun List<BackupSourcePreferences>.orElseSources(
        others: List<BackupSourcePreferences>,
    ): List<BackupSourcePreferences> {
        return (this + others).groupBy { it.sourceKey }.map { (sourceKey, sources) ->
            BackupSourcePreferences(sourceKey, sources.flatMap { it.prefs }.distinctBy { it.key })
        }
    }

    private fun encode(backup: Backup): ByteArray {
        val output = ByteArrayOutputStream()
        GZIPOutputStream(output).use { it.write(protoBuf.encodeToByteArray(Backup.serializer(), backup)) }
        return encryption.encryptIfEnabled(output.toByteArray())
    }

    private fun decode(file: ByteArray): Backup {
        val data = GZIPInputStream(encryption.decrypt(file).inputStream()).use { it.readBytes() }
        return protoBuf.decodeFromByteArray(Backup.serializer(), data)
    }
}
