package eu.kanade.tachiyomi.ui.library.duplicates

import androidx.compose.runtime.Immutable
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.manga.interactor.SmartSearchMerge
import eu.kanade.domain.manga.interactor.UpdateManga
import exh.source.MERGED_SOURCE_ID
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import tachiyomi.core.common.preference.plusAssign
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetMergedReferencesById
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.source.service.SourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class DuplicatesScreenModel(
    private val getLibraryManga: GetLibraryManga = Injekt.get(),
    private val getMergedReferencesById: GetMergedReferencesById = Injekt.get(),
    private val smartSearchMerge: SmartSearchMerge = Injekt.get(),
    private val updateManga: UpdateManga = Injekt.get(),
    private val sourceManager: SourceManager = Injekt.get(),
    private val libraryPreferences: LibraryPreferences = Injekt.get(),
    private val privateLibrary: PrivateLibrary = Injekt.get(),
) : StateScreenModel<DuplicatesScreenModel.State>(State()) {

    private val _errors = Channel<Unit>(Channel.CONFLATED)
    val errors = _errors.receiveAsFlow()

    init {
        screenModelScope.launchIO {
            combine(
                getLibraryManga.subscribe(),
                privateLibrary.subscribeHiddenIds(),
                libraryPreferences.ignoredDuplicateTitles.changes(),
                ::Triple,
            )
                .collectLatest { (library, hiddenIds, ignoredTitles) ->
                    val groups = findGroups(library.filterNot { it.id in hiddenIds }, ignoredTitles)
                    mutableState.update { it.copy(isLoading = false, groups = groups) }
                }
        }
    }

    private suspend fun findGroups(library: List<LibraryManga>, ignoredTitles: Set<String>): List<Group> {
        // An entry in several categories is listed once for each of them
        val entries = library.distinctBy { it.id }
        // Entries that were merged, but also kept in the library
        val mergedIds = entries
            .filter { it.manga.source == MERGED_SOURCE_ID }
            .flatMap { merged ->
                getMergedReferencesById.await(merged.id).mapNotNull { it.mangaId }.filter { it != merged.id }
            }
            .toSet()

        return entries
            .filterNot { it.id in mergedIds }
            .findDuplicateTitles { it.manga.title }
            .filterKeys { it !in ignoredTitles }
            // Two merged entries can't be merged with each other
            .filterValues { group -> group.any { it.manga.source != MERGED_SOURCE_ID } }
            .map { (key, group) ->
                Group(
                    key = key,
                    // Continue with the one that is read
                    entries = group.sortedByDescending { it.lastRead },
                    sourceNames = group.associate { it.id to sourceManager.getOrStub(it.manga.source).toString() },
                )
            }
    }

    fun ignore(group: Group) {
        libraryPreferences.ignoredDuplicateTitles += group.key
    }

    /**
     * Merges the entries into one and takes the separate ones out of the library. Their chapters, progress and downloads
     * stay with the merged entry.
     */
    fun merge(group: Group) {
        if (state.value.mergingKey != null) return
        mutableState.update { it.copy(mergingKey = group.key) }
        screenModelScope.launchNonCancellable {
            try {
                val mangas = group.entries.map { it.manga }
                val (merged, separate) = mangas.partition { it.source == MERGED_SOURCE_ID }
                var targetId = (merged + separate).first().id
                separate.filter { it.id != targetId }.forEach { manga ->
                    targetId = smartSearchMerge.smartSearchMerge(manga, targetId).id
                }
                updateManga.awaitAll(separate.map { MangaUpdate(id = it.id, favorite = false) })
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
                _errors.send(Unit)
            } finally {
                mutableState.update { it.copy(mergingKey = null) }
            }
        }
    }

    @Immutable
    data class Group(
        /** The normalized title. */
        val key: String,
        val entries: List<LibraryManga>,
        val sourceNames: Map<Long, String>,
    )

    @Immutable
    data class State(
        val isLoading: Boolean = true,
        val groups: List<Group> = emptyList(),
        val mergingKey: String? = null,
    )
}
