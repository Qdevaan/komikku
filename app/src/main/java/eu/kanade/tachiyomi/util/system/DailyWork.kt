package eu.kanade.tachiyomi.util.system

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Runs the worker [T] once a day at [hour], or never again if it's null. */
inline fun <reified T : CoroutineWorker> Context.setupDailyWork(name: String, hour: Int?) {
    if (hour == null) {
        workManager.cancelUniqueWork(name)
        return
    }
    val request = PeriodicWorkRequestBuilder<T>(1, TimeUnit.DAYS)
        .setInitialDelay(getDelayUntil(hour, LocalDateTime.now()).toMillis(), TimeUnit.MILLISECONDS)
        .addTag(name)
        .build()
    workManager.enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
}

fun getDelayUntil(hour: Int, now: LocalDateTime): Duration {
    val timeToday = now.toLocalDate().atTime(hour, 0)
    return Duration.between(now, if (timeToday > now) timeToday else timeToday.plusDays(1))
}
