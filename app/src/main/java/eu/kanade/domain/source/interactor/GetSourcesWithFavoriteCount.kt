package eu.kanade.domain.source.interactor

import eu.kanade.domain.source.service.SourcePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import tachiyomi.core.common.util.lang.compareToWithCollator
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.source.model.Source
import tachiyomi.domain.source.repository.SourceRepository
import tachiyomi.source.local.isLocal
import java.util.Collections

class GetSourcesWithFavoriteCount(
    private val repository: SourceRepository,
    private val preferences: SourcePreferences,
    // KMK -->
    private val mangaRepository: MangaRepository,
    private val privateLibrary: PrivateLibrary,
    // KMK <--
) {

    fun subscribe(): Flow<List<Pair<Source, Long>>> {
        return combine(
            preferences.migrationSortingDirection.changes(),
            preferences.migrationSortingMode.changes(),
            // KMK -->
            getVisibleSources(),
            // KMK <--
        ) { direction, mode, list ->
            list
                .filterNot { it.first.isLocal() }
                .sortedWith(sortFn(direction, mode))
        }
    }

    // KMK -->
    /** Leaves out the private entries while they're locked, and the sources that only have such entries. */
    private fun getVisibleSources(): Flow<List<Pair<Source, Long>>> {
        return combine(
            repository.getSourcesWithFavoriteCount(),
            privateLibrary.subscribeHiddenIds(),
        ) { sources, hiddenIds ->
            if (hiddenIds.isEmpty()) return@combine sources
            val hiddenCounts = mangaRepository.getFavorites()
                .filter { it.id in hiddenIds }
                .groupingBy { it.source }
                .eachCount()
            sources.map { (source, count) -> source to count - (hiddenCounts[source.id] ?: 0) }
                .filter { (_, count) -> count > 0 }
        }
    }
    // KMK <--

    private fun sortFn(
        direction: SetMigrateSorting.Direction,
        sorting: SetMigrateSorting.Mode,
    ): java.util.Comparator<Pair<Source, Long>> {
        val sortFn: (Pair<Source, Long>, Pair<Source, Long>) -> Int = { a, b ->
            when (sorting) {
                SetMigrateSorting.Mode.ALPHABETICAL -> {
                    when {
                        a.first.isStub && !b.first.isStub -> -1
                        b.first.isStub && !a.first.isStub -> 1
                        else -> a.first.name.lowercase().compareToWithCollator(b.first.name.lowercase())
                    }
                }
                SetMigrateSorting.Mode.TOTAL -> {
                    when {
                        a.first.isStub && !b.first.isStub -> -1
                        b.first.isStub && !a.first.isStub -> 1
                        else -> a.second.compareTo(b.second)
                    }
                }
            }
        }

        return when (direction) {
            SetMigrateSorting.Direction.ASCENDING -> Comparator(sortFn)
            SetMigrateSorting.Direction.DESCENDING -> Collections.reverseOrder(sortFn)
        }
    }
}
