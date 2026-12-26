package eu.kanade.tachiyomi.data.download

import android.content.Context
import android.text.format.Formatter
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.notify
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.i18n.kmk.KMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.TimeUnit

/** Cleans up a few times a day if the user turned it on. The notification never names a title. */
class LowStorageJob(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        try {
            LowStorageCleaner().clean()?.let(::showNotification)
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Couldn't clean up downloads" }
            return Result.failure()
        }
        return Result.success()
    }

    private fun showNotification(result: LowStorageCleaner.Result) {
        val notification = context.notificationBuilder(Notifications.CHANNEL_COMMON) {
            val size = Formatter.formatShortFileSize(context, result.freedSpace)
            setSmallIcon(R.drawable.ic_komikku)
            setContentTitle(context.stringResource(KMR.strings.low_storage_cleaned_title, size))
            setContentText(context.stringResource(KMR.strings.low_storage_cleaned_text, result.chapters))
            setAutoCancel(true)
        }
            .build()
        context.notify(Notifications.ID_LOW_STORAGE_CLEANUP, notification)
    }

    companion object {
        private const val TAG = "LowStorageCleanup"
        private const val INTERVAL_HOURS = 6L

        /** Keeps the job in line with the settings. */
        fun start(context: Context, scope: CoroutineScope) {
            Injekt.get<DownloadPreferences>().lowStorageCleanup.changes()
                .map { it > 0 }
                .distinctUntilChanged()
                .onEach { isOn -> setupTask(context, isOn) }
                .launchIn(scope)
        }

        private fun setupTask(context: Context, isOn: Boolean) {
            if (!isOn) {
                context.workManager.cancelUniqueWork(TAG)
                return
            }
            val request = PeriodicWorkRequestBuilder<LowStorageJob>(INTERVAL_HOURS, TimeUnit.HOURS)
                .setConstraints(Constraints(requiresBatteryNotLow = true))
                .addTag(TAG)
                .build()
            context.workManager.enqueueUniquePeriodicWork(TAG, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
