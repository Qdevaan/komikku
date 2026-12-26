package tachiyomi.domain.pagemark.model

import kotlinx.serialization.Serializable
import tachiyomi.domain.manga.model.Manga

/**
 * A page that the user wants to find again. Titles and chapters are identified by their addresses, so marks survive a
 * restored backup.
 *
 * @property page Counted from 0.
 * @property createdAt In milliseconds.
 */
@Serializable
data class PageMark(
    val title: Title,
    val chapter: Chapter,
    val page: Int,
    val note: String = "",
    val createdAt: Long = 0,
) {
    fun isSamePlace(other: PageMark): Boolean {
        return title == other.title && chapter == other.chapter && page == other.page
    }

    @Serializable
    data class Title(val source: Long, val url: String)

    /** @property owner The title that the chapter belongs to, which is another one than [PageMark.title] if that's merged. */
    @Serializable
    data class Chapter(val url: String, val owner: Title)
}

fun Manga.toMarkTitle() = PageMark.Title(source, url)
