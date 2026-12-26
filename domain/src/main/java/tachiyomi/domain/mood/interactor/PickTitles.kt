package tachiyomi.domain.mood.interactor

import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.mood.model.Wish
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.rating.service.TitleRatings
import tachiyomi.domain.suggestion.model.TasteProfile
import tachiyomi.domain.suggestion.model.getLiking
import kotlin.random.Random

/** Picks something to read from the library. Leaves out private titles, dropped ones, and those without new chapters. */
class PickTitles(
    private val getLibraryManga: GetLibraryManga,
    private val titleRatings: TitleRatings,
    private val privateLibrary: PrivateLibrary,
    private val random: Random = Random.Default,
    private val now: () -> Long = System::currentTimeMillis,
) {

    /** @return everything that fits all of the [wishes], in a new order each time, what the user probably likes sooner. */
    suspend fun await(wishes: Set<Wish>): List<LibraryManga> {
        val privateIds = privateLibrary.awaitIds()
        val library = getLibraryManga.await().filter { it.manga.id !in privateIds }.distinctBy { it.manga.id }
        val taste = TasteProfile.of(
            library.mapNotNull { item ->
                item.getLiking(titleRatings.get(item.manga), now())?.let { item.manga.genre.orEmpty() to it }
            },
        )
        return library
            .filter { it.unreadCount > 0 && !titleRatings.get(it.manga).isDropped }
            .filter { item -> wishes.all { it.fits(item) } }
            .map { it to random.nextDouble() + taste.rate(it.manga.genre.orEmpty()) }
            .sortedByDescending { (_, score) -> score }
            .map { (item, _) -> item }
    }
}
