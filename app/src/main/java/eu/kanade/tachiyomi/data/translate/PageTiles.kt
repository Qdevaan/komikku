package eu.kanade.tachiyomi.data.translate

import kotlin.math.min

/**
 * Long strips are too long to find small text in, so they're looked at in parts. The parts overlap, since text at the
 * edge of one is cut in half.
 */
object PageTiles {

    /**
     * @property top Where the part starts, including the overlap.
     * @property ownTop From here to [ownBottom], text belongs to this part and not to one of its neighbors.
     */
    data class Tile(val top: Int, val bottom: Int, val ownTop: Int, val ownBottom: Int) {
        /** @param center The middle of the text on the whole page. */
        fun owns(center: Int): Boolean = center in ownTop..<ownBottom
    }

    fun split(width: Int, height: Int): List<Tile> {
        val size = width * 2
        // One page is better looked at as a whole
        if (height <= size * 3 / 2) return listOf(Tile(0, height, 0, height))
        val overlap = width / 4
        return (0..<height step size).map { top ->
            val bottom = min(top + size, height)
            Tile(
                top = (top - overlap).coerceAtLeast(0),
                bottom = min(bottom + overlap, height),
                ownTop = top,
                ownBottom = bottom,
            )
        }
    }
}
