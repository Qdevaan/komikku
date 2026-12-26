package eu.kanade.tachiyomi.ui.stats

import androidx.compose.runtime.Immutable
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.history.repository.HistoryRepository
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.recap.model.ReadingRecap
import tachiyomi.domain.recap.model.RecapPeriod
import tachiyomi.domain.recap.model.findTopGenres
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth
import java.time.ZoneId

class RecapScreenModel(
    private val historyRepository: HistoryRepository = Injekt.get(),
    private val getManga: GetManga = Injekt.get(),
    private val privateLibrary: PrivateLibrary = Injekt.get(),
) : StateScreenModel<RecapScreenModel.State>(State()) {

    private val period = MutableStateFlow(state.value.period)

    init {
        screenModelScope.launchIO {
            combine(period, privateLibrary.subscribeHiddenIds(), ::Pair).collectLatest { (period, hiddenIds) ->
                // Nothing private stays on the screen while the rest is loading
                mutableState.update { State(period = period) }
                val result = load(period, hiddenIds)
                mutableState.update { State(period = period, result = result) }
            }
        }
    }

    private suspend fun load(period: RecapPeriod, hiddenIds: Set<Long>): Result {
        val recap = getRecap(period, hiddenIds)
        val mangas = recap.titles.mapNotNull { title -> getManga.await(title.mangaId)?.let { it to title.chapters } }
        return Result(
            recap = recap,
            previousChapters = getRecap(period.previous, hiddenIds).chapters,
            topTitles = mangas.take(TOP_COUNT),
            topGenres = findTopGenres(mangas.map { (manga, chapters) -> manga.genre.orEmpty() to chapters }, TOP_COUNT),
        )
    }

    private suspend fun getRecap(period: RecapPeriod, hiddenIds: Set<Long>): ReadingRecap {
        val zone = ZoneId.systemDefault()
        val chapters = historyRepository.getReadBetween(
            from = period.start.atStartOfDay(zone).toInstant(),
            until = period.end.atStartOfDay(zone).toInstant(),
        )
        return ReadingRecap.of(period, chapters.filterNot { it.mangaId in hiddenIds }, zone)
    }

    fun show(period: RecapPeriod) {
        if (period.start <= LocalDate.now()) this.period.value = period
    }

    fun showMonths() = show(RecapPeriod.Month(YearMonth.now()))

    fun showYears() = show(RecapPeriod.WholeYear(Year.now()))

    /** @property result Null while it's loading. */
    @Immutable
    data class State(
        val period: RecapPeriod = RecapPeriod.Month(YearMonth.now()),
        val result: Result? = null,
    ) {
        val hasNext: Boolean get() = period.next.start <= LocalDate.now()
    }

    /**
     * @property topTitles With the number of chapters.
     * @property topGenres With the number of chapters.
     */
    @Immutable
    data class Result(
        val recap: ReadingRecap,
        val previousChapters: Int,
        val topTitles: List<Pair<Manga, Int>>,
        val topGenres: List<Pair<String, Int>>,
    )

    private companion object {
        const val TOP_COUNT = 5
    }
}
