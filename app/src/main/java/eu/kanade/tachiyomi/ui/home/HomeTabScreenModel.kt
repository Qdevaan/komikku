package eu.kanade.tachiyomi.ui.home

import android.app.Application
import androidx.compose.runtime.Immutable
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.home.HomeSection
import eu.kanade.presentation.home.SectionOrder
import eu.kanade.tachiyomi.data.library.LibraryUpdateJob
import eu.kanade.tachiyomi.data.suggestion.RelatedSuggestions
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.history.interactor.GetContinueReading
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaCover
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.rating.service.TitleRatings
import tachiyomi.domain.readnext.service.ReadNextList
import tachiyomi.domain.suggestion.interactor.GetSuggestions
import tachiyomi.domain.updates.interactor.GetUpdates
import tachiyomi.domain.updates.model.UpdatesWithRelations
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.ZonedDateTime

class HomeTabScreenModel(
    private val getContinueReading: GetContinueReading = Injekt.get(),
    private val getUpdates: GetUpdates = Injekt.get(),
    private val readNextList: ReadNextList = Injekt.get(),
    private val getSuggestions: GetSuggestions = Injekt.get(),
    private val relatedSuggestions: RelatedSuggestions = Injekt.get(),
    private val titleRatings: TitleRatings = Injekt.get(),
    private val privateLibrary: PrivateLibrary = Injekt.get(),
    private val uiPreferences: UiPreferences = Injekt.get(),
) : StateScreenModel<HomeTabScreenModel.State>(State()) {

    init {
        screenModelScope.launchIO {
            getContinueReading.subscribe(MAX_ITEMS)
                .catch {
                    logcat(LogPriority.ERROR, it)
                    emit(emptyList())
                }
                .collect { items ->
                    mutableState.update { it.copy(continueReading = items.toImmutableList()) }
                }
        }
        screenModelScope.launchIO {
            getUpdates.subscribe(
                instant = ZonedDateTime.now().minusMonths(1).toInstant(),
                unread = true,
                started = null,
                bookmarked = null,
                hideExcludedScanlators = true,
            )
                .combine(titleRatings.subscribeDroppedIds()) { updates, droppedIds ->
                    updates.filter { it.mangaId !in droppedIds }
                }
                .distinctUntilChanged()
                .catch {
                    logcat(LogPriority.ERROR, it)
                    emit(emptyList())
                }
                .collect { updates ->
                    mutableState.update {
                        it.copy(newChapters = updates.groupByManga().take(MAX_ITEMS).toImmutableList())
                    }
                }
        }
    }

    init {
        screenModelScope.launchIO {
            readNextList.subscribe()
                .catch {
                    logcat(LogPriority.ERROR, it)
                    emit(emptyList())
                }
                .collect { mangas ->
                    mutableState.update { it.copy(readNext = mangas.toImmutableList()) }
                }
        }
    }

    init {
        screenModelScope.launchIO {
            combine(
                uiPreferences.homeSuggestions.changes(),
                titleRatings.changes(),
                privateLibrary.subscribeIds(),
            ) { isOn, _, _ -> isOn }
                .collectLatest { isOn ->
                    if (!isOn) {
                        mutableState.update { it.copy(forYou = persistentListOf(), related = null) }
                        return@collectLatest
                    }
                    // What the user was reading is more important when the app opens
                    state.first { it.continueReading != null }
                    try {
                        val forYou = getSuggestions.await(MAX_ITEMS).toImmutableList()
                        mutableState.update { it.copy(forYou = forYou) }
                        val related = relatedSuggestions.await()
                        mutableState.update { it.copy(related = related) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e)
                    }
                }
        }
    }

    init {
        screenModelScope.launchIO {
            uiPreferences.homeSections.changes().collect { names ->
                val sections = SectionOrder.fromNames(names, HomeSection.entries).visible.toImmutableList()
                mutableState.update { it.copy(sections = sections) }
            }
        }
    }

    fun updateLibrary(): Boolean = LibraryUpdateJob.startNow(Injekt.get<Application>())

    /** The lists are null while they're loading. */
    @Immutable
    data class State(
        val continueReading: ImmutableList<GetContinueReading.Item>? = null,
        val newChapters: ImmutableList<NewChapters>? = null,
        /** Unlike the others it's optional, so there's nothing in its place while it's loading. */
        val readNext: ImmutableList<Manga> = persistentListOf(),
        /** From the library, and not started yet. */
        val forYou: ImmutableList<GetSuggestions.Suggestion> = persistentListOf(),
        /** Not in the library yet. */
        val related: RelatedSuggestions.Result? = null,
        val sections: ImmutableList<HomeSection> = persistentListOf(),
    ) {
        val isEmpty: Boolean get() = continueReading?.isEmpty() == true && newChapters?.isEmpty() == true && readNext.isEmpty()
    }

    data class NewChapters(
        val mangaId: Long,
        val title: String,
        val coverData: MangaCover,
        val count: Int,
    )

    private companion object {
        private const val MAX_ITEMS = 12
    }
}

internal fun List<UpdatesWithRelations>.groupByManga(): List<HomeTabScreenModel.NewChapters> {
    return groupBy { it.mangaId }.map { (mangaId, updates) ->
        HomeTabScreenModel.NewChapters(
            mangaId = mangaId,
            title = updates.first().mangaTitle,
            coverData = updates.first().coverData,
            count = updates.size,
        )
    }
}
