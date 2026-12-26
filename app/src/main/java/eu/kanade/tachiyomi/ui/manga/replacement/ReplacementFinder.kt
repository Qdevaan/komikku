package eu.kanade.tachiyomi.ui.manga.replacement

import eu.kanade.tachiyomi.ui.library.duplicates.normalizeTitle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Looks for the same title in other sources, a few at a time.
 *
 * @param S A source.
 * @param M A title in a source.
 * @param search Returns the titles that a source finds.
 * @param countChapters Loads the chapters of a title.
 */
internal class ReplacementFinder<S, M>(
    private val titleOf: (M) -> String,
    private val search: suspend (S, query: String) -> List<M>,
    private val countChapters: suspend (M) -> Chapters,
    private val timeout: Duration = 30.seconds,
    private val parallelSearches: Int = 5,
) {

    /**
     * Only takes titles that are the same, apart from things like case and punctuation. A wrong one would take the place
     * of the title in the library.
     */
    suspend fun find(
        titles: Collection<String>,
        sources: List<S>,
        onSourceDone: (Replacement<S, M>?) -> Unit,
    ) = coroutineScope {
        val normalizedTitles = titles.mapTo(HashSet(), ::normalizeTitle)
        val query = titles.first()
        val semaphore = Semaphore(parallelSearches)
        sources
            .map { source ->
                async {
                    semaphore.withPermit { onSourceDone(findIn(source, query, normalizedTitles)) }
                }
            }
            .awaitAll()
    }

    private suspend fun findIn(source: S, query: String, normalizedTitles: Set<String>): Replacement<S, M>? {
        return try {
            withTimeoutOrNull(timeout) {
                val manga = search(source, query).firstOrNull { normalizeTitle(titleOf(it)) in normalizedTitles }
                    ?: return@withTimeoutOrNull null
                val chapters = countChapters(manga)
                if (chapters.count == 0) null else Replacement(source, manga, chapters)
            }
        } catch (e: Throwable) {
            // An extension can throw anything, also a cancellation of its own
            if (e is CancellationException) currentCoroutineContext().ensureActive()
            null
        }
    }

    data class Chapters(val count: Int, val latest: Double?)
}

/** @property latest The number of the last chapter, if the source has numbers. */
internal data class Replacement<S, M>(val source: S, val manga: M, val chapters: ReplacementFinder.Chapters) {
    /** Whether the user could go on reading there. */
    fun hasChapterAfter(lastRead: Double?): Boolean {
        return lastRead == null || (chapters.latest ?: return false) >= lastRead
    }
}

/** Puts those with the newest chapters first. Those that end before the chapter the user reads are last. */
internal fun <S, M> List<Replacement<S, M>>.sortedForReader(lastRead: Double?): List<Replacement<S, M>> {
    return sortedWith(
        compareByDescending<Replacement<S, M>> { it.hasChapterAfter(lastRead) }
            .thenByDescending { it.chapters.latest ?: -1.0 }
            .thenByDescending { it.chapters.count },
    )
}
