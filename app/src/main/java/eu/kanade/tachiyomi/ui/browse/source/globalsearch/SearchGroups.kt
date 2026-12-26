package eu.kanade.tachiyomi.ui.browse.source.globalsearch

import androidx.compose.runtime.Immutable
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.ui.library.duplicates.normalizeTitle
import tachiyomi.domain.manga.model.Manga

/** The same series, as found in one or more sources. */
@Immutable
data class SearchGroup(
    val key: String,
    val results: List<Result>,
) {
    /** The one in the library, or else the one of the best source. */
    val first: Manga get() = results.first().manga
    val sourceCount: Int get() = results.distinctBy { it.source.id }.size

    @Immutable
    data class Result(val source: Source, val manga: Manga)
}

/** Compares titles with what the user typed, ignoring case, accents and punctuation. */
internal class TitleQuery(query: String) {
    private val whole = normalizeTitle(query)
    private val words = query.split(WHITESPACE)
        .filter { word -> word.any(Char::isLetterOrDigit) }
        .map(::normalizeTitle)

    /**
     * How well [normalizedTitle] matches, from 0 for the same title. Null when it doesn't have all the words.
     */
    fun rank(normalizedTitle: String): Int? = when {
        whole.isEmpty() -> null
        normalizedTitle == whole -> 0
        normalizedTitle.startsWith(whole) -> 1
        whole in normalizedTitle -> 2
        words.isNotEmpty() && words.all { it in normalizedTitle } -> 3
        else -> null
    }

    private companion object {
        val WHITESPACE = Regex("\\s+")
    }
}

/**
 * Puts results with the same title together, the best matches first. Sources also return titles that don't look like
 * the search, for example because it matches another name of the series. Those come last instead of being left out.
 *
 * @param items In the order of the sources to prefer.
 * @param normalize Can be replaced by one that remembers its results.
 */
internal fun groupSearchResults(
    query: String,
    items: Map<Source, SearchItemResult>,
    normalize: (String) -> String = ::normalizeTitle,
): List<SearchGroup> {
    class Group {
        val results = mutableListOf<SearchGroup.Result>()
        var bestPosition = Int.MAX_VALUE
    }

    val groups = LinkedHashMap<String, Group>()
    items.forEach { (source, item) ->
        if (item !is SearchItemResult.Success) return@forEach
        item.result.forEachIndexed { position, manga ->
            val group = groups.getOrPut(normalize(manga.title)) { Group() }
            group.results += SearchGroup.Result(source, manga)
            group.bestPosition = minOf(group.bestPosition, position)
        }
    }

    val titleQuery = TitleQuery(query)
    return groups
        .map { (key, group) ->
            Triple(
                // The sort is stable, so the order of the sources stays the same otherwise
                SearchGroup(key, group.results.sortedByDescending { it.manga.favorite }),
                titleQuery.rank(key) ?: Int.MAX_VALUE,
                group.bestPosition,
            )
        }
        .sortedWith(compareBy({ it.second }, { -it.first.sourceCount }, { it.third }))
        .map { it.first }
}

/** Finds titles of the library by title, author or artist, the best matches first. */
internal class LibrarySearch(library: List<Manga>) {

    private val entries = library.map { manga ->
        Entry(
            manga = manga,
            // Also the title of the source, when the user gave it another one
            titles = listOf(manga.title, manga.ogTitle).distinct().map(::normalizeTitle),
            people = listOfNotNull(manga.author, manga.artist).distinct().map(::normalizeTitle),
        )
    }

    fun find(query: String, limit: Int): List<Manga> {
        val titleQuery = TitleQuery(query)
        return entries
            .mapNotNull { entry ->
                val rank = entry.titles.mapNotNull(titleQuery::rank).minOrNull()
                    ?: entry.people.mapNotNull(titleQuery::rank).minOrNull()?.let { it + PEOPLE_RANK }
                    ?: return@mapNotNull null
                entry.manga to rank
            }
            .sortedWith(compareBy({ it.second }, { it.first.title.lowercase() }))
            .take(limit)
            .map { it.first }
    }

    private class Entry(val manga: Manga, val titles: List<String>, val people: List<String>)

    private companion object {
        const val PEOPLE_RANK = 10
    }
}
