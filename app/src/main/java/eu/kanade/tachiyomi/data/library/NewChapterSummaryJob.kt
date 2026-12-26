package eu.kanade.tachiyomi.data.library

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import eu.kanade.tachiyomi.util.system.setupDailyWork
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import tachiyomi.domain.library.service.NewChapterAlerts
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.updates.interactor.GetUpdates
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** Tells once a day which titles have new chapters, instead of after every library update. Never private ones. */
class NewChapterSummaryJob(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val alerts = Injekt.get<NewChapterAlerts>()
        if (!alerts.dailySummary.get()) return Result.success()

        val now = System.currentTimeMillis()
        val start = alerts.getSummaryStart(now)
        val getManga = Injekt.get<GetManga>()
        val titles = Injekt.get<GetUpdates>().await(read = false, after = -1)
            .filter { it.dateFetch > start }
            .map { it.mangaId }
            .distinct()
            .mapNotNull { getManga.await(it) }
            // The user knows about the others already
            .filterNot(alerts::isRightAway)
            .map { it.title }
        if (titles.isNotEmpty()) LibraryUpdateNotifier(context).showDailySummary(titles)
        alerts.setSummarized(now)
        return Result.success()
    }

    companion object {
        private const val TAG = "NewChapterSummary"

        /** Keeps the job in line with the settings. */
        fun start(context: Context, scope: CoroutineScope) {
            val alerts = Injekt.get<NewChapterAlerts>()
            combine(alerts.dailySummary.changes(), alerts.summaryHour.changes()) { isOn, hour -> hour.takeIf { isOn } }
                .distinctUntilChanged()
                .onEach { context.setupDailyWork<NewChapterSummaryJob>(TAG, it) }
                .launchIn(scope)
        }
    }
}
