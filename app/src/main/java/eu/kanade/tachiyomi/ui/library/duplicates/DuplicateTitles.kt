package eu.kanade.tachiyomi.ui.library.duplicates

import java.text.Normalizer

/**
 * Groups items with the same title, ignoring case, accents, punctuation and tags like "(Official)".
 *
 * @return Groups of two or more by their normalized title.
 */
internal fun <T> List<T>.findDuplicateTitles(titleOf: (T) -> String): Map<String, List<T>> {
    return groupBy { normalizeTitle(titleOf(it)) }
        .filterValues { it.size > 1 }
        .toSortedMap()
}

internal fun normalizeTitle(title: String): String {
    val normalized = Normalizer.normalize(title, Normalizer.Form.NFKD)
        .lowercase()
        .replace(TAG_REGEX, " ")
        .replace(ACCENT_REGEX, "")
        .replace("&", "and")
        .replace(SEPARATOR_REGEX, "")
    // Titles made of symbols only
    return normalized.ifEmpty { title.trim().lowercase() }
}

// Other text in brackets can matter, e.g. "(Side Story)" or "(Season 2)"
private val TAG_REGEX = Regex("""[(\[](official|manga|manhwa|manhua|webtoon|comic|english|en)[)\]]""")

// Only accents of Latin, Greek and Cyrillic letters: the marks of Japanese kana make another letter
private val ACCENT_REGEX = Regex("[\u0300-\u036f]")
private val SEPARATOR_REGEX = Regex("""[^\p{L}\p{M}\p{N}]""")
