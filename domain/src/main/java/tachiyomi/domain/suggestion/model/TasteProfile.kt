package tachiyomi.domain.suggestion.model

import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.rating.model.TitleRating
import kotlin.time.Duration.Companion.days

/** Which genres the user likes and dislikes, judging by what they read. */
class TasteProfile private constructor(private val scores: Map<String, Double>) {

    /** Above 0 if the user probably likes something with these genres. */
    fun rate(genres: List<String>): Double {
        val names = genres.normalized()
        // Few genres say little, so they count less
        return names.sumOf { scores[it] ?: 0.0 } / (names.size + 2)
    }

    /** The genres that speak for it most, as they're written in [genres]. */
    fun getReasons(genres: List<String>, count: Int): List<String> {
        return genres.map { it.trim() }
            .distinctBy { it.lowercase() }
            .filter { (scores[it.lowercase()] ?: 0.0) > 0 }
            .sortedByDescending { scores[it.lowercase()] }
            .take(count)
    }

    companion object {
        /** @param titles The genres of each title, with how much the user likes it, see [getLiking]. */
        fun of(titles: List<Pair<List<String>, Double>>): TasteProfile {
            val scores = titles
                .flatMap { (genres, liking) -> genres.normalized().map { it to liking } }
                .groupBy({ (genre, _) -> genre }, { (_, liking) -> liking })
                // One title isn't enough to know
                .mapValues { (_, likings) -> likings.sum() / (likings.size + 2) }
            return TasteProfile(scores)
        }

        private fun List<String>.normalized(): Set<String> {
            return map { it.trim().lowercase() }.filterTo(LinkedHashSet()) { it.isNotEmpty() }
        }
    }
}

/**
 * How much the user likes a title, from about -2 to 2.5, or null if nothing tells.
 *
 * @param now In milliseconds.
 */
fun LibraryManga.getLiking(rating: TitleRating, now: Long): Double? = when {
    rating.isDropped -> -2.0
    rating.stars > 0 -> listOf(-2.0, -1.0, 0.5, 1.5, 2.5)[rating.stars.coerceAtMost(TitleRating.MAX_STARS) - 1]
    !hasStarted -> null
    unreadCount <= 0 && readCount >= FEW_CHAPTERS -> 1.5
    // Tried and left
    unreadCount > 0 && readCount <= FEW_CHAPTERS && lastRead < now - LONG_AGO -> -0.5
    else -> (0.3 + readCount / 20.0).coerceAtMost(1.5)
}

private const val FEW_CHAPTERS = 3
private val LONG_AGO = 60.days.inWholeMilliseconds
