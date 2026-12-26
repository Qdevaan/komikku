package eu.kanade.tachiyomi.ui.home

import android.app.Application
import androidx.compose.runtime.Immutable
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.tachiyomi.data.library.LibraryUpdateJob
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.history.interactor.GetContinueReading
import tachiyomi.domain.manga.model.MangaCover
import tachiyomi.domain.updates.interactor.GetUpdates
import tachiyomi.domain.updates.model.UpdatesWithRelations
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.ZonedDateTime

class HomeTabScreenModel(
    private val getContinueReading: GetContinueReading = Injekt.get(),
    private val getUpdates: GetUpdates = Injekt.get(),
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

    fun updateLibrary(): Boolean = LibraryUpdateJob.startNow(Injekt.get<Application>())

    /** The lists are null while they're loading. */
    @Immutable
    data class State(
        val continueReading: ImmutableList<GetContinueReading.Item>? = null,
        val newChapters: ImmutableList<NewChapters>? = null,
    ) {
        val isEmpty: Boolean get() = continueReading?.isEmpty() == true && newChapters?.isEmpty() == true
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
