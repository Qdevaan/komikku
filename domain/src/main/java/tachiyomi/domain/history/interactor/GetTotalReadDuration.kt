package tachiyomi.domain.history.interactor

import tachiyomi.domain.history.repository.HistoryRepository

class GetTotalReadDuration(
    private val repository: HistoryRepository,
) {

    suspend fun await(/* KMK --> */ hiddenMangaIds: Set<Long> = emptySet() /* KMK <-- */): Long {
        // KMK -->
        if (hiddenMangaIds.isNotEmpty()) {
            return repository.getReadDurationByManga().filterKeys { it !in hiddenMangaIds }.values.sum()
        }
        // KMK <--
        return repository.getTotalReadDuration()
    }
}
