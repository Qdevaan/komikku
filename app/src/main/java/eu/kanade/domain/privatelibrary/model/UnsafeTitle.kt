package eu.kanade.domain.privatelibrary.model

enum class SourceRating {
    /** No 18+ titles, or not known. */
    SAFE,

    /** Has some 18+ titles between others. */
    MIXED,

    /** Only has 18+ titles. */
    ADULT,
}

/**
 * Whether a title is 18+ or may be. When in doubt it counts as unsafe: a safe title in the private library is easy to
 * move, but an unsafe one in the main library may have been seen already.
 */
internal fun isUnsafeTitle(title: String, tags: Collection<String>, sourceRating: SourceRating): Boolean {
    return when {
        sourceRating == SourceRating.ADULT -> true
        UNSAFE_TITLE_REGEX.containsMatchIn(title) -> true
        tags.any(UNSAFE_TAG_REGEX::containsMatchIn) -> true
        // There's nothing to tell it by
        else -> sourceRating == SourceRating.MIXED && !tags.hasAny()
    }
}

/**
 * Most extensions only tell whether they have any 18+ titles, so the names have to show which ones have nothing else.
 */
internal fun isAdultSourceName(name: String): Boolean = ADULT_SOURCE_REGEX.containsMatchIn(name)

internal fun Collection<String>.hasAny(): Boolean = any(String::isNotBlank)

private val UNSAFE_TITLE_REGEX = Regex(
    """hentai|porn|uncensored|nsfw|\br-?18|\b18\+|\+18\b""",
    RegexOption.IGNORE_CASE,
)

private val ADULT_SOURCE_REGEX = Regex(
    """hentai|porn|xxx|sex|adult|nsfw|18|milf|erot|\bero|lewd|smut|doujin|rule ?34|r34""",
    RegexOption.IGNORE_CASE,
)

private val UNSAFE_TAG_REGEX = Regex(
    """(?<!non-)hentai|porn|smut|lewd|nsfw|erotic|ecchi|nudity|suggestive|explicit|""" +
        """\badult|\bmature|\bsexual\b|\bsex\b|\br-?18|\b18\+|\+18\b|""" +
        // Adult sites often only use tags like these
        """\bxxx|uncensored|\bmilf|ahegao|breasts|\bboobs|blow ?job|cream ?pie|nakadashi|\banal\b|\boral\b|paizuri|""" +
        """futanari|netorare|\bntr\b|incest|\brape\b|bondage|\bbdsm\b|doujin|gang ?bang|group sex|masturbation|""" +
        """\bnude\b|\bnaked\b|tentacles|\bfetish|prostitut""",
    RegexOption.IGNORE_CASE,
)
