package eu.kanade.tachiyomi.data.translate

import kotlin.math.max
import kotlin.math.min

/** Puts the lines of text on a page together to what somebody says, since a single line can't be translated well. */
object SpeechBubbles {

    data class Line(val text: String, val box: Box)

    data class Bubble(val text: String, val box: Box)

    data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val width: Int get() = right - left
        val height: Int get() = bottom - top

        operator fun plus(other: Box) =
            Box(min(left, other.left), min(top, other.top), max(right, other.right), max(bottom, other.bottom))
    }

    /** @param hasSpaces False for languages that don't put spaces between words, like Japanese. */
    fun group(lines: List<Line>, hasSpaces: Boolean): List<Bubble> {
        val rest = lines.filter { line -> line.text.any { it.isLetterOrDigit() } }.toMutableList()
        val bubbles = mutableListOf<Bubble>()
        while (rest.isNotEmpty()) {
            val members = mutableListOf(rest.removeAt(0))
            var index = 0
            while (index < members.size) {
                val member = members[index++]
                val near = rest.filter { isSameBubble(member, it) }
                members += near
                rest -= near.toSet()
            }
            bubbles += toBubble(members, hasSpaces)
        }
        return bubbles
    }

    private val Line.isVertical: Boolean get() = text.length > 1 && box.height > box.width * 1.5

    /** The size of a letter. */
    private val Line.size: Int get() = if (isVertical) box.width else box.height

    private fun isSameBubble(first: Line, second: Line): Boolean {
        val smaller = min(first.size, second.size)
        // Sounds and shouts next to a bubble have another size
        if (max(first.size, second.size) > smaller * MAX_SIZE_DIFFERENCE) return false

        val gapX = max(first.box.left, second.box.left) - min(first.box.right, second.box.right)
        val gapY = max(first.box.top, second.box.top) - min(first.box.bottom, second.box.bottom)
        val isVertical = if (first.text.length == 1) second.isVertical else first.isVertical
        // Lines are next to each other, and they overlap in the other direction
        return if (isVertical) {
            (gapX <= smaller * MAX_GAP && gapY <= 0) || (gapX <= 0 && gapY <= smaller * MAX_GAP_IN_LINE)
        } else {
            (gapY <= smaller * MAX_GAP && gapX <= 0) || (gapY <= 0 && gapX <= smaller * MAX_GAP_IN_LINE)
        }
    }

    private fun toBubble(lines: List<Line>, hasSpaces: Boolean): Bubble {
        val isVertical = lines.count { it.isVertical } * 2 > lines.size
        val sorted = if (isVertical) {
            // Vertical lines go from right to left
            lines.sortedByDescending { it.box.left + it.box.right }
        } else {
            lines.sortedBy { it.box.top + it.box.bottom }
        }
        return Bubble(
            text = sorted.joinToString(if (hasSpaces) " " else "") { it.text.trim() }
                // Words that are split at the end of a line
                .replace(Regex("(\\p{L})- (?=\\p{Ll})"), "$1"),
            box = lines.map { it.box }.reduce(Box::plus),
        )
    }

    private const val MAX_SIZE_DIFFERENCE = 1.8f
    private const val MAX_GAP = 1f
    private const val MAX_GAP_IN_LINE = 0.6f
}
