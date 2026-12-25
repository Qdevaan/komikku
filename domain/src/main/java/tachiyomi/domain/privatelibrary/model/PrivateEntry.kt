package tachiyomi.domain.privatelibrary.model

import tachiyomi.domain.manga.model.Manga

/**
 * Identifies a private entry by source and url. Database ids change when a backup is restored, these don't.
 */
data class PrivateEntry(
    val source: Long,
    val url: String,
) {
    fun serialize(): String = "$source$SEPARATOR$url"

    companion object {
        private const val SEPARATOR = '|'

        fun parse(value: String): PrivateEntry? {
            val source = value.substringBefore(SEPARATOR, "").toLongOrNull() ?: return null
            return PrivateEntry(source, value.substringAfter(SEPARATOR))
        }
    }
}

fun Manga.toPrivateEntry() = PrivateEntry(source, url)
