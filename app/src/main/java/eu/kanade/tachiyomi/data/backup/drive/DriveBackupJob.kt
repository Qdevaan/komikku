package eu.kanade.tachiyomi.data.backup.drive

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import com.google.android.gms.common.api.ApiException
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.data.backup.BackupNotifier
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.i18n.kmk.KMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Copies the latest automatic backup to Google Drive, once there is a connection. */
class DriveBackupJob(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    private val preferences: BackupPreferences = Injekt.get()

    override suspend fun doWork(): Result {
        if (!preferences.driveBackup.get()) return Result.success()

        return try {
            val folder = Injekt.get<StorageManager>().getAutomaticBackupsDirectory()
                ?: throw IOException("No storage folder")
            val files = folder.listFiles().orEmpty().mapNotNull { file ->
                val name = file.name ?: return@mapNotNull null
                DriveBackupUploader.LocalBackup(name) { file.openInputStream().use { it.readBytes() } }
            }
            DriveBackupUploader(Injekt.get(), BuildConfig.APPLICATION_ID, getDeviceId()).upload(files)

            preferences.lastDriveBackup.set(System.currentTimeMillis())
            preferences.driveBackupError.delete()
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Failed to back up to Google Drive" }
            val isTemporary = e is IOException || (e as? DriveException)?.isTemporary == true
            if (isTemporary && runAttemptCount < MAX_RETRIES) return Result.retry()
            showError(context.driveErrorMessage(e))
            Result.failure()
        }
    }

    /** Shows a notification only for a new problem, and not again with every backup. */
    private fun showError(message: String) {
        if (preferences.driveBackupError.get() != message) BackupNotifier(context).showBackupError(message)
        preferences.driveBackupError.set(message)
    }

    private fun getDeviceId(): String {
        return preferences.driveDeviceId.get().ifEmpty {
            UUID.randomUUID().toString().also(preferences.driveDeviceId::set)
        }
    }

    companion object {
        private const val TAG = "DriveBackup"
        private const val MAX_RETRIES = 5

        fun startIfEnabled(context: Context) {
            if (!Injekt.get<BackupPreferences>().driveBackup.get()) return
            val request = OneTimeWorkRequestBuilder<DriveBackupJob>()
                .addTag(TAG)
                .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            context.workManager.enqueueUniqueWork(TAG, ExistingWorkPolicy.REPLACE, request)
        }
    }
}

/** Tells what went wrong, and what to do about it if there is something. */
fun Context.driveErrorMessage(error: Exception): String = when (error) {
    is SignInRequiredException -> stringResource(KMR.strings.drive_backup_error_signed_out)
    is DriveBackupUploader.NotEncryptedException -> stringResource(KMR.strings.drive_backup_error_not_encrypted)
    is ApiException -> stringResource(KMR.strings.drive_backup_error_sign_in, error.statusCode.toString())
    is DriveException -> when (error.reason) {
        "storageQuotaExceeded" -> stringResource(KMR.strings.drive_backup_error_full)
        "accessNotConfigured" -> stringResource(KMR.strings.drive_backup_error_api_off)
        else -> stringResource(KMR.strings.drive_backup_error, error.message.orEmpty())
    }
    is IOException -> stringResource(KMR.strings.drive_backup_error_connection)
    else -> stringResource(KMR.strings.drive_backup_error, error.message ?: error.javaClass.simpleName)
}
