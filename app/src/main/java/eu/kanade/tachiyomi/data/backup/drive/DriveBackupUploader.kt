package eu.kanade.tachiyomi.data.backup.drive

import eu.kanade.tachiyomi.data.backup.BackupFinder
import tachiyomi.domain.backup.service.BackupEncryption

/**
 * Copies the latest automatic backups to Google Drive, and deletes the old ones of this phone there. Backups of other
 * phones stay, and so do the ones from before the app was installed again.
 *
 * @param applicationId The storage folder can have backups of another version of the app too. Those are left alone.
 */
class DriveBackupUploader(
    private val client: DriveBackupClient,
    private val applicationId: String,
    private val deviceId: String,
) {
    class LocalBackup(val name: String, val read: () -> ByteArray)

    /**
     * @throws NotEncryptedException if the latest backup isn't encrypted. It never leaves the phone then.
     */
    suspend fun upload(files: List<LocalBackup>) {
        val ownFiles = files.filter { it.name.startsWith("${applicationId}_") && BackupFinder.getDate(it.name) != null }
        val uploaded = client.getBackups().filter { it.deviceId == deviceId }
        listOf(false, true).forEach { onlyPrivate ->
            uploadLatest(
                files = ownFiles.filter { BackupFinder.isOnlyPrivate(it.name) == onlyPrivate },
                uploaded = uploaded.filter { it.isOnlyPrivate == onlyPrivate },
            )
        }
    }

    private suspend fun uploadLatest(files: List<LocalBackup>, uploaded: List<DriveBackup>) {
        val latest = files.maxByOrNull { BackupFinder.getDate(it.name)!! } ?: return
        var keep = MAX_BACKUPS
        if (uploaded.none { it.name == latest.name }) {
            val data = latest.read()
            if (!BackupEncryption.isEncrypted(data)) throw NotEncryptedException()
            client.upload(latest.name, data, deviceId)
            keep--
        }
        // Only now, so a failed upload never leaves fewer backups
        uploaded.drop(keep).forEach { client.delete(it.id) }
    }

    class NotEncryptedException : Exception("The backup isn't encrypted")

    companion object {
        const val MAX_BACKUPS = 4
    }
}
