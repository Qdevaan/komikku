package tachiyomi.domain.rating.model

import kotlinx.serialization.Serializable

/**
 * What the user thinks of a title. It stays on the phone, unlike the scores of trackers.
 *
 * @property stars 1 to 5, or 0 if there are none.
 * @property isDropped Whether the user doesn't want to go on with it.
 */
@Serializable
data class TitleRating(
    val stars: Int = 0,
    val isDropped: Boolean = false,
) {
    companion object {
        const val MAX_STARS = 5
        val NONE = TitleRating()
    }
}
