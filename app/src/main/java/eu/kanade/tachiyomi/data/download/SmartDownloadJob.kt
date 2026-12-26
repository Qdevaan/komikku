package eu.kanade.tachiyomi.data.download

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.download.service.DownloadPreferences
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.TimeUnit

/** Runs [SmartDownloader] after reading, after a library update and when the setting changes. */
class SmartDownloadJob(context: Context, workerParams: WorkerParameters) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        try {
            SmartDownloader().update(removeRead = inputData.getBoolean(KEY_REMOVE_READ, false))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Couldn't get the next chapters ready" }
            return Result.failure()
        }
        return Result.success()
    }

    companion object {
        private const val TAG = "SmartDownloads"
        private const val KEY_REMOVE_READ = "remove_read"

        // The reader still has to save what was read
        private const val DELAY_SECONDS = 5L

        /** Does nothing if the user didn't turn it on. */
        fun start(context: Context, removeRead: Boolean) {
            if (Injekt.get<DownloadPreferences>().smartDownloads.get() <= 0) return
            val request = OneTimeWorkRequestBuilder<SmartDownloadJob>()
                .setInitialDelay(DELAY_SECONDS, TimeUnit.SECONDS)
                .setInputData(workDataOf(KEY_REMOVE_READ to removeRead))
                .addTag(TAG)
                .build()
            context.workManager.enqueueUniqueWork(TAG, ExistingWorkPolicy.REPLACE, request)
        }

        fun startOnChange(context: Context, scope: CoroutineScope) {
            Injekt.get<DownloadPreferences>().smartDownloads.changes()
                .drop(1)
                .onEach { start(context, removeRead = false) }
                .launchIn(scope)
        }
    }
}
