package eu.kanade.tachiyomi.ui.mood

import androidx.compose.runtime.Immutable
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.update
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.mood.interactor.PickTitles
import tachiyomi.domain.mood.model.Wish
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class MoodPickerScreenModel(
    private val pickTitles: PickTitles = Injekt.get(),
    private val getNextChapters: GetNextChapters = Injekt.get(),
) : StateScreenModel<MoodPickerScreenModel.State>(State()) {

    private var pickJob: Job? = null

    init {
        pick()
    }

    fun toggle(wish: Wish) {
        mutableState.update { it.copy(wishes = if (wish in it.wishes) it.wishes - wish else it.wishes + wish) }
        pick()
    }

    private fun pick() {
        pickJob?.cancel()
        pickJob = screenModelScope.launchIO {
            val titles = pickTitles.await(state.value.wishes)
            mutableState.update { it.copy(titles = titles, index = 0) }
        }
    }

    /** Starts again after the last one. */
    fun showNext() {
        mutableState.update { it.copy(index = if (it.index < it.titles.orEmpty().lastIndex) it.index + 1 else 0) }
    }

    suspend fun getChapter(title: LibraryManga): Chapter? = getNextChapters.await(title.manga.id).firstOrNull()

    /** @property titles Null while they're loading. */
    @Immutable
    data class State(
        val wishes: Set<Wish> = emptySet(),
        val titles: List<LibraryManga>? = null,
        val index: Int = 0,
    ) {
        val current: LibraryManga? get() = titles?.getOrNull(index)
    }
}
