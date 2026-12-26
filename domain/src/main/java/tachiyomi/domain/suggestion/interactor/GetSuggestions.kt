package tachiyomi.domain.suggestion.interactor

import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.rating.service.TitleRatings
import tachiyomi.domain.suggestion.model.TasteProfile
import tachiyomi.domain.suggestion.model.getLiking

/**
 * Finds titles in the library that the user hasn't started and probably likes. Private titles are neither suggested nor
 * a reason for a suggestion. Everything is worked out on the phone.
 */
class GetSuggestions(
    private val getLibraryManga: GetLibraryManga,
    private val titleRatings: TitleRatings,
    private val privateLibrary: PrivateLibrary,
    private val now: () -> Long = System::currentTimeMillis,
) {

    suspend fun await(limit: Int): List<Suggestion> {
        val privateIds = privateLibrary.awaitIds()
        val library = getLibraryManga.await().filter { it.manga.id !in privateIds }.distinctBy { it.manga.id }
        val likings = library.mapNotNull { item ->
            item.getLiking(titleRatings.get(item.manga), now())?.let { item.manga.genre.orEmpty() to it }
        }
        // It would only be guessing
        if (likings.size < MIN_TITLES) return emptyList()

        val taste = TasteProfile.of(likings)
        return library
            .filter { !it.hasStarted && it.lastRead <= 0 && !titleRatings.get(it.manga).isDropped }
            .map { it.manga to taste.rate(it.manga.genre.orEmpty()) }
            .filter { (_, score) -> score > 0 }
            .sortedByDescending { (_, score) -> score }
            .take(limit)
            .map { (manga, _) -> Suggestion(manga, taste.getReasons(manga.genre.orEmpty(), count = 2)) }
    }

    /** Titles that the user liked so much that they may want more like it. */
    suspend fun awaitFavorites(): List<Manga> {
        val privateIds = privateLibrary.awaitIds()
        return getLibraryManga.await()
            .filter { it.manga.id !in privateIds }
            .filter { (it.getLiking(titleRatings.get(it.manga), now()) ?: 0.0) >= FAVORITE }
            .map { it.manga }
            .distinctBy { it.id }
    }

    /** @property reasons Genres that the user likes. */
    data class Suggestion(val manga: Manga, val reasons: List<String>)

    private companion object {
        const val MIN_TITLES = 3
        const val FAVORITE = 1.5
    }
}
