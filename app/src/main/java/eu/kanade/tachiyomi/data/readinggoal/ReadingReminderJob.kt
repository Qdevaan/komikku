package eu.kanade.tachiyomi.data.readinggoal

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.notify
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.readinggoal.service.ReadingGoal
import tachiyomi.domain.readinggoal.service.ReadingGoalPreferences
import tachiyomi.i18n.kmk.KMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Reminds of the reading goal once a day, unless it's reached. It never names a title. */
class ReadingReminderJob(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val progress = Injekt.get<ReadingGoal>().getProgress(includePrivate = true)
        if (progress.goal > 0 && !progress.isReached) showNotification()
        return Result.success()
    }

    private fun showNotification() {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val notification = context.notificationBuilder(Notifications.CHANNEL_READING_REMINDER) {
            setSmallIcon(R.drawable.ic_komikku)
            setContentTitle(context.stringResource(KMR.strings.reading_goal_reminder_title))
            setContentText(context.stringResource(KMR.strings.reading_goal_reminder_text))
            setContentIntent(PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE))
            setAutoCancel(true)
        }
            .build()
        context.notify(Notifications.ID_READING_REMINDER, notification)
    }

    companion object {
        private const val TAG = "ReadingReminder"

        /** Keeps the job in line with the settings. */
        fun start(context: Context, scope: CoroutineScope) {
            val preferences = Injekt.get<ReadingGoalPreferences>()
            combine(
                preferences.dailyGoal.changes(),
                preferences.remind.changes(),
                preferences.reminderHour.changes(),
            ) { goal, remind, hour -> hour.takeIf { goal > 0 && remind } }
                .distinctUntilChanged()
                .onEach { setupTask(context, it) }
                .launchIn(scope)
        }

        private fun setupTask(context: Context, hour: Int?) {
            if (hour == null) {
                context.workManager.cancelUniqueWork(TAG)
                return
            }
            val request = PeriodicWorkRequestBuilder<ReadingReminderJob>(1, TimeUnit.DAYS)
                .setInitialDelay(getDelay(LocalDateTime.now(), hour).toMillis(), TimeUnit.MILLISECONDS)
                .addTag(TAG)
                .build()
            context.workManager.enqueueUniquePeriodicWork(
                TAG,
                ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
                request,
            )
        }

        internal fun getDelay(now: LocalDateTime, hour: Int): Duration {
            val timeToday = now.toLocalDate().atTime(hour, 0)
            return Duration.between(now, if (timeToday > now) timeToday else timeToday.plusDays(1))
        }
    }
}
