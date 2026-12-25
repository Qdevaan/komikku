package eu.kanade.domain.manga.interactor

import eu.kanade.domain.privatelibrary.interactor.MakePrivateAutomatically
import tachiyomi.domain.manga.interactor.FetchInterval
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.domain.manga.repository.MangaRepository
import java.time.Instant
import java.time.ZonedDateTime

class UpdateManga(
    private val mangaRepository: MangaRepository,
    private val fetchInterval: FetchInterval,
    // KMK -->
    private val makePrivateAutomatically: MakePrivateAutomatically,
    // KMK <--
) {

    suspend fun await(mangaUpdate: MangaUpdate): Boolean {
        // KMK -->
        if (mangaUpdate.favorite == true) makePrivateAutomatically.await(mangaUpdate.id)
        // KMK <--
        return mangaRepository.update(mangaUpdate)
    }

    suspend fun awaitAll(mangaUpdates: List<MangaUpdate>): Boolean {
        // KMK -->
        // Used by migrations, which keep an entry in the library it was in
        makePrivateAutomatically.awaitSourceRules(mangaUpdates.filter { it.favorite == true }.map { it.id })
        // KMK <--
        return mangaRepository.updateAll(mangaUpdates)
    }

    suspend fun awaitUpdateFetchInterval(
        manga: Manga,
        dateTime: ZonedDateTime = ZonedDateTime.now(),
        window: Pair<Long, Long> = fetchInterval.getWindow(dateTime),
    ): Boolean {
        return mangaRepository.update(
            fetchInterval.toMangaUpdate(manga, dateTime, window),
        )
    }

    suspend fun awaitUpdateLastUpdate(mangaId: Long): Boolean {
        return mangaRepository.update(MangaUpdate(id = mangaId, lastUpdate = Instant.now().toEpochMilli()))
    }

    suspend fun awaitUpdateCoverLastModified(mangaId: Long): Boolean {
        return mangaRepository.update(MangaUpdate(id = mangaId, coverLastModified = Instant.now().toEpochMilli()))
    }

    suspend fun awaitUpdateFavorite(
        mangaId: Long,
        favorite: Boolean,
        // KMK -->
        isSync: Boolean = false,
        // KMK <--
    ): Boolean {
        val dateAdded = when (favorite) {
            true -> Instant.now().toEpochMilli()
            false -> 0
        }
        // KMK -->
        if (favorite) {
            if (isSync) {
                makePrivateAutomatically.awaitSourceRules(listOf(mangaId))
            } else {
                makePrivateAutomatically.await(mangaId)
            }
        }
        // KMK <--
        return mangaRepository.update(
            MangaUpdate(id = mangaId, favorite = favorite, dateAdded = dateAdded),
        )
    }
}
