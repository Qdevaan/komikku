package eu.kanade.tachiyomi.ui.reader.viewer.pager

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Finds the panels of a page by filling the empty space between them, starting at the edges of the page. What the
 * fill can't get to is a panel.
 */
object PanelFinder {

    /** The longest side doesn't have to be longer than this. More pixels only make it slower. */
    const val TARGET_SIZE = 600

    /** The position of a panel, where the page goes from 0 to 1 in both directions. */
    data class Panel(val left: Float, val top: Float, val right: Float, val bottom: Float)

    /**
     * @param pixels the colors of the page, row by row
     * @param isRightToLeft whether the panel at the right comes first
     * @return the panels in the order to read them, or nothing if the page is better shown as a whole
     */
    fun find(pixels: IntArray, width: Int, height: Int, isRightToLeft: Boolean): List<Panel> {
        if (width < MIN_SIZE || height < MIN_SIZE || pixels.size < width * height) return emptyList()

        val brightness = IntArray(width * height) { brightnessOf(pixels[it]) }
        val background = findBackground(brightness, width, height) ?: return emptyList()
        val isEmpty = fillFromEdges(brightness, width, height, background)

        val pageArea = width * height
        val (large, small) = findBoxes(isEmpty, width, height)
            .filter { it.area >= pageArea * MIN_DETAIL_AREA }
            .let(::mergeOverlapping)
            .partition { it.area >= pageArea * MIN_PANEL_AREA }
        val panels = mergeOverlapping(addDetails(large, small, max(width, height) * MAX_DETAIL_DISTANCE))

        if (panels.size !in 2..MAX_PANELS) return emptyList()
        if (panels.sumOf { it.area } < pageArea * MIN_COVERED_AREA) return emptyList()

        // Two pages next to each other are read one after the other
        val pages = if (width > height) splitPages(panels, width / 2, isRightToLeft) else listOf(panels)
        return pages.flatMap { sort(it, isRightToLeft) }
            .map {
                Panel(
                    left = it.left.toFloat() / width,
                    top = it.top.toFloat() / height,
                    right = it.right.toFloat() / width,
                    bottom = it.bottom.toFloat() / height,
                )
            }
    }

    private fun brightnessOf(color: Int): Int {
        return ((color shr 16 and 0xFF) * 299 + (color shr 8 and 0xFF) * 587 + (color and 0xFF) * 114) / 1000
    }

    /** The space between panels is either white or black, and most of the page's edge is a part of it. */
    private fun findBackground(brightness: IntArray, width: Int, height: Int): Int? {
        var white = 0
        var black = 0
        fun count(value: Int) {
            if (abs(value - WHITE) <= TOLERANCE) white++
            if (abs(value - BLACK) <= TOLERANCE) black++
        }
        for (x in 0..<width) {
            count(brightness[x])
            count(brightness[(height - 1) * width + x])
        }
        for (y in 0..<height) {
            count(brightness[y * width])
            count(brightness[y * width + width - 1])
        }
        val edge = 2 * (width + height)
        return when {
            max(white, black) < edge * MIN_EMPTY_EDGE -> null
            white >= black -> WHITE
            else -> BLACK
        }
    }

    private fun fillFromEdges(brightness: IntArray, width: Int, height: Int, background: Int): BooleanArray {
        val isEmpty = BooleanArray(width * height)
        val queue = IntArray(width * height)
        var end = 0
        fun add(index: Int) {
            if (!isEmpty[index] && abs(brightness[index] - background) <= TOLERANCE) {
                isEmpty[index] = true
                queue[end++] = index
            }
        }
        for (x in 0..<width) {
            add(x)
            add((height - 1) * width + x)
        }
        for (y in 0..<height) {
            add(y * width)
            add(y * width + width - 1)
        }
        var start = 0
        while (start < end) {
            val index = queue[start++]
            val x = index % width
            if (x > 0) add(index - 1)
            if (x < width - 1) add(index + 1)
            if (index >= width) add(index - width)
            if (index < width * (height - 1)) add(index + width)
        }
        return isEmpty
    }

    /** The boxes around everything that's connected, also diagonally. */
    private fun findBoxes(isEmpty: BooleanArray, width: Int, height: Int): List<Box> {
        val isDone = isEmpty.copyOf()
        val queue = IntArray(width * height)
        val boxes = mutableListOf<Box>()
        for (first in isDone.indices) {
            if (isDone[first]) continue
            var left = width
            var top = height
            var right = 0
            var bottom = 0
            var start = 0
            var end = 0
            isDone[first] = true
            queue[end++] = first
            while (start < end) {
                val index = queue[start++]
                val x = index % width
                val y = index / width
                left = min(left, x)
                top = min(top, y)
                right = max(right, x + 1)
                bottom = max(bottom, y + 1)
                for (nextY in max(y - 1, 0)..min(y + 1, height - 1)) {
                    for (nextX in max(x - 1, 0)..min(x + 1, width - 1)) {
                        val next = nextY * width + nextX
                        if (!isDone[next]) {
                            isDone[next] = true
                            queue[end++] = next
                        }
                    }
                }
            }
            boxes += Box(left, top, right, bottom)
        }
        return boxes
    }

    /** A panel without a border can fall apart, and what sticks out of a panel is a part of it. */
    private fun mergeOverlapping(boxes: List<Box>): List<Box> {
        val merged = boxes.toMutableList()
        var index = 0
        while (index < merged.size) {
            val box = merged[index]
            val other = merged.indices.firstOrNull {
                it != index && box.overlap(merged[it]) > min(box.area, merged[it].area) * MAX_OVERLAP
            }
            if (other == null) {
                index++
            } else {
                merged[min(index, other)] = box + merged[other]
                merged.removeAt(max(index, other))
                index = 0
            }
        }
        return merged
    }

    /** Text between the panels belongs to the panel that it's next to. */
    private fun addDetails(panels: List<Box>, details: List<Box>, maxDistance: Float): List<Box> {
        val result = panels.toMutableList()
        details.forEach { detail ->
            val nearest = panels.indices.minByOrNull { panels[it].distance(detail) } ?: return@forEach
            if (panels[nearest].distance(detail) <= maxDistance) result[nearest] += detail
        }
        return result
    }

    private fun splitPages(panels: List<Box>, middle: Int, isRightToLeft: Boolean): List<List<Box>> {
        val tolerance = middle * CUT_TOLERANCE
        if (panels.any { it.left < middle - tolerance && it.right > middle + tolerance }) return listOf(panels)
        val (left, right) = panels.partition { it.left + it.right < middle * 2 }
        return if (isRightToLeft) listOf(right, left) else listOf(left, right)
    }

    /** From top to bottom where a line fits between the panels, otherwise from side to side. */
    private fun sort(panels: List<Box>, isRightToLeft: Boolean): List<Box> {
        if (panels.size < 2) return panels
        val rows = cut(panels, { it.top }, { it.bottom })
        if (rows.size > 1) return rows.flatMap { sort(it, isRightToLeft) }

        val columns = cut(panels, { it.left }, { it.right })
        if (columns.size > 1) {
            return (if (isRightToLeft) columns.asReversed() else columns).flatMap { sort(it, isRightToLeft) }
        }
        return panels.sortedWith(compareBy({ it.top }, { if (isRightToLeft) -it.right else it.left }))
    }

    private fun cut(panels: List<Box>, start: (Box) -> Int, end: (Box) -> Int): List<List<Box>> {
        val groups = mutableListOf<MutableList<Box>>()
        var groupEnd = 0
        panels.sortedBy { start(it) }.forEach { panel ->
            // Slanted panels go a bit into each other
            val tolerance = (end(panel) - start(panel)) * CUT_TOLERANCE
            if (groups.isEmpty() || start(panel) < groupEnd - tolerance) {
                if (groups.isEmpty()) groups += mutableListOf<Box>()
                groupEnd = max(groupEnd, end(panel))
            } else {
                groups += mutableListOf<Box>()
                groupEnd = end(panel)
            }
            groups.last() += panel
        }
        return groups
    }

    private data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val area: Int get() = (right - left) * (bottom - top)

        operator fun plus(other: Box) = Box(
            min(left, other.left),
            min(top, other.top),
            max(right, other.right),
            max(bottom, other.bottom),
        )

        fun overlap(other: Box): Int {
            val width = min(right, other.right) - max(left, other.left)
            val height = min(bottom, other.bottom) - max(top, other.top)
            return if (width <= 0 || height <= 0) 0 else width * height
        }

        fun distance(other: Box): Int = max(
            max(left - other.right, other.left - right),
            max(top - other.bottom, other.top - bottom),
        ).coerceAtLeast(0)
    }

    private const val MIN_SIZE = 50
    private const val WHITE = 255
    private const val BLACK = 0

    /** Scans aren't perfectly white, and JPEG images have noise around lines. */
    private const val TOLERANCE = 32

    // Parts of the page
    private const val MIN_EMPTY_EDGE = 0.4f
    private const val MIN_PANEL_AREA = 0.015f
    private const val MIN_DETAIL_AREA = 0.002f
    private const val MIN_COVERED_AREA = 0.4f
    private const val MAX_DETAIL_DISTANCE = 0.04f

    private const val MAX_OVERLAP = 0.35f
    private const val CUT_TOLERANCE = 0.15f
    private const val MAX_PANELS = 14
}
