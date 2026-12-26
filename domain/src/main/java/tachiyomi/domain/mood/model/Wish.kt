package tachiyomi.domain.mood.model

import eu.kanade.tachiyomi.source.model.SManga
import tachiyomi.domain.library.model.LibraryManga

/** What the user feels like reading. */
enum class Wish(private val matches: (LibraryManga) -> Boolean) {
    SHORT({ it.totalChapters <= MAX_SHORT }),
    FINISHED({ it.manga.status == COMPLETED || it.manga.status == PUBLISHING_FINISHED }),
    NOT_STARTED({ !it.hasStarted }),

    FUNNY("comedy", "funny", "parody", "gag"),
    EXCITING("action", "adventure", "martial arts", "sports", "thriller"),
    ROMANTIC("romance", "love", "shoujo ai", "shounen ai"),
    SCARY("horror", "survival", "ghost", "zombie"),
    MYSTERIOUS("mystery", "detective", "psychological", "crime"),
    CALM("slice of life", "iyashikei", "cooking", "food", "school life"),
    SAD("drama", "tragedy"),
    MAGICAL("fantasy", "magic", "isekai", "reincarnation"),
    ;

    /** @param words One of the genres has to contain one of these. */
    constructor(vararg words: String) : this(
        { item -> item.manga.genre.orEmpty().any { genre -> words.any { genre.contains(it, ignoreCase = true) } } },
    )

    fun fits(item: LibraryManga): Boolean = matches(item)
}

private const val MAX_SHORT = 40
private const val COMPLETED = SManga.COMPLETED.toLong()
private const val PUBLISHING_FINISHED = SManga.PUBLISHING_FINISHED.toLong()
