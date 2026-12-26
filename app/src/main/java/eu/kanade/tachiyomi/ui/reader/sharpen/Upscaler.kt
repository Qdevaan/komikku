package eu.kanade.tachiyomi.ui.reader.sharpen

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Makes images larger without blurring lines. It follows the direction of the edges like the first version of AMD's
 * FidelityFX Super Resolution, and then sharpens where that doesn't add noise. It doesn't invent details.
 *
 * Works on rows, so several threads can share an image. Colors are ARGB, and the alpha is always opaque.
 */
class Upscaler(
    private val source: IntArray,
    private val width: Int,
    private val height: Int,
    val targetWidth: Int,
    val targetHeight: Int,
) {
    init {
        require(source.size >= width * height) { "The image has too few pixels" }
        require(targetWidth >= width && targetHeight >= height) { "The image would get smaller" }
    }

    private val brightness = FloatArray(width * height) { index ->
        val color = source[index]
        ((color shr 16 and 0xFF) * 0.5f + (color shr 8 and 0xFF) + (color and 0xFF) * 0.5f) / 510f
    }

    /** The first step for the rows from [start] until [end]. */
    fun enlarge(target: IntArray, start: Int, end: Int) {
        val scaleX = width.toFloat() / targetWidth
        val scaleY = height.toFloat() / targetHeight
        val row = Row()
        for (y in start..<end) {
            val sourceY = (y + 0.5f) * scaleY - 0.5f
            val top = floor(sourceY).toInt()
            row.move(top)
            for (x in 0..<targetWidth) {
                val sourceX = (x + 0.5f) * scaleX - 0.5f
                val left = floor(sourceX).toInt()
                target[y * targetWidth + x] = row.getColor(left, sourceX - left, sourceY - top)
            }
        }
    }

    /**
     * Looks at 12 pixels around a place:
     * ```
     *   b c
     * e f g h
     * i j k l
     *   n o
     * ```
     */
    private inner class Row {
        private var row0 = 0
        private var row1 = 0
        private var row2 = 0
        private var row3 = 0

        private var directionX = 0f
        private var directionY = 0f
        private var edge = 0f

        // The sum of what the pixels add
        private var red = 0f
        private var green = 0f
        private var blue = 0f
        private var weight = 0f

        // How the area around the place is turned and stretched
        private var turnX = 0f
        private var turnY = 0f
        private var stretchX = 0f
        private var stretchY = 0f
        private var lobe = 0f
        private var clip = 0f

        fun move(top: Int) {
            row0 = (top - 1).coerceIn(0, height - 1) * width
            row1 = top.coerceIn(0, height - 1) * width
            row2 = (top + 1).coerceIn(0, height - 1) * width
            row3 = (top + 2).coerceIn(0, height - 1) * width
        }

        fun getColor(left: Int, partX: Float, partY: Float): Int {
            val x0 = (left - 1).coerceIn(0, width - 1)
            val x1 = left.coerceIn(0, width - 1)
            val x2 = (left + 1).coerceIn(0, width - 1)
            val x3 = (left + 2).coerceIn(0, width - 1)

            val b = brightness[row0 + x1]
            val c = brightness[row0 + x2]
            val e = brightness[row1 + x0]
            val f = brightness[row1 + x1]
            val g = brightness[row1 + x2]
            val h = brightness[row1 + x3]
            val i = brightness[row2 + x0]
            val j = brightness[row2 + x1]
            val k = brightness[row2 + x2]
            val l = brightness[row2 + x3]
            val n = brightness[row3 + x1]
            val o = brightness[row3 + x2]

            // Same color all around, which is most of a page
            if (f == g && f == j && f == k && b == f && c == f && e == f && h == f && i == f && l == f && n == f && o == f) {
                return source[row1 + x1] or OPAQUE
            }

            directionX = 0f
            directionY = 0f
            edge = 0f
            addDirection((1 - partX) * (1 - partY), b, e, f, g, j)
            addDirection(partX * (1 - partY), c, f, g, h, k)
            addDirection((1 - partX) * partY, f, i, j, k, n)
            addDirection(partX * partY, g, j, k, l, o)

            val length = directionX * directionX + directionY * directionY
            if (length < 1f / 32768) {
                turnX = 1f
                turnY = 0f
            } else {
                val inverse = 1 / sqrt(length)
                turnX = directionX * inverse
                turnY = directionY * inverse
            }
            val strength = (edge / 2).let { it * it }
            val stretch = 1 / max(abs(turnX), abs(turnY))
            stretchX = 1 + (stretch - 1) * strength
            stretchY = 1 - 0.5f * strength
            lobe = 0.5f + (0.25f - 0.04f - 0.5f) * strength
            clip = 1 / lobe

            red = 0f
            green = 0f
            blue = 0f
            weight = 0f
            addPixel(row0 + x1, -partX, -1 - partY)
            addPixel(row0 + x2, 1 - partX, -1 - partY)
            addPixel(row1 + x0, -1 - partX, -partY)
            addPixel(row1 + x1, -partX, -partY)
            addPixel(row1 + x2, 1 - partX, -partY)
            addPixel(row1 + x3, 2 - partX, -partY)
            addPixel(row2 + x0, -1 - partX, 1 - partY)
            addPixel(row2 + x1, -partX, 1 - partY)
            addPixel(row2 + x2, 1 - partX, 1 - partY)
            addPixel(row2 + x3, 2 - partX, 1 - partY)
            addPixel(row3 + x1, -partX, 2 - partY)
            addPixel(row3 + x2, 1 - partX, 2 - partY)

            // The four pixels in the middle are the limit, or there would be bright and dark lines next to edges
            val colorF = source[row1 + x1]
            val colorG = source[row1 + x2]
            val colorJ = source[row2 + x1]
            val colorK = source[row2 + x2]
            return OPAQUE or
                (limit(red / weight, colorF, colorG, colorJ, colorK, 16) shl 16) or
                (limit(green / weight, colorF, colorG, colorJ, colorK, 8) shl 8) or
                limit(blue / weight, colorF, colorG, colorJ, colorK, 0)
        }

        /** Finds out in which direction the picture changes around one of the four pixels in the middle. */
        private fun addDirection(part: Float, above: Float, left: Float, middle: Float, right: Float, below: Float) {
            val changeX = right - left
            directionX += changeX * part
            edge += part * getEdge(changeX, right - middle, middle - left)
            val changeY = below - above
            directionY += changeY * part
            edge += part * getEdge(changeY, below - middle, middle - above)
        }

        /** From 0 for something thin, which turns back at the other side, to 1 for an edge. */
        private fun getEdge(change: Float, first: Float, second: Float): Float {
            val largest = max(abs(first), abs(second))
            if (largest == 0f) return 0f
            val edge = min(abs(change) / largest, 1f)
            return edge * edge
        }

        private fun addPixel(index: Int, offsetX: Float, offsetY: Float) {
            val x = (offsetX * turnX + offsetY * turnY) * stretchX
            val y = (offsetY * turnX - offsetX * turnY) * stretchY
            val distance = min(x * x + y * y, clip)
            // Close to a Lanczos window, without the slow functions
            val base = 0.4f * distance - 1
            val window = lobe * distance - 1
            val pixelWeight = (25f / 16 * base * base - 9f / 16) * window * window
            val color = source[index]
            red += (color shr 16 and 0xFF) * pixelWeight
            green += (color shr 8 and 0xFF) * pixelWeight
            blue += (color and 0xFF) * pixelWeight
            weight += pixelWeight
        }

        private fun limit(value: Float, f: Int, g: Int, j: Int, k: Int, shift: Int): Int {
            val valueF = f shr shift and 0xFF
            val valueG = g shr shift and 0xFF
            val valueJ = j shr shift and 0xFF
            val valueK = k shr shift and 0xFF
            val lowest = min(min(valueF, valueG), min(valueJ, valueK))
            val highest = max(max(valueF, valueG), max(valueJ, valueK))
            return (value + 0.5f).toInt().coerceIn(lowest, highest)
        }
    }

    /** The second step. It needs all of the first one in [enlarged]. */
    fun sharpen(enlarged: IntArray, target: IntArray, start: Int, end: Int) {
        for (y in start..<end) {
            val row = y * targetWidth
            val above = if (y > 0) row - targetWidth else row
            val below = if (y < targetHeight - 1) row + targetWidth else row
            for (x in 0..<targetWidth) {
                val color = enlarged[row + x]
                val top = enlarged[above + x]
                val bottom = enlarged[below + x]
                val left = enlarged[row + max(x - 1, 0)]
                val right = enlarged[row + min(x + 1, targetWidth - 1)]
                target[row + x] = if (color == top && color == bottom && color == left && color == right) {
                    color
                } else {
                    val amount = max(
                        max(getAmount(top, bottom, left, right, 16), getAmount(top, bottom, left, right, 8)),
                        getAmount(top, bottom, left, right, 0),
                    ).coerceIn(-MAX_SHARPNESS, 0f) * SHARPNESS
                    OPAQUE or
                        (sharpen(color, top, bottom, left, right, amount, 16) shl 16) or
                        (sharpen(color, top, bottom, left, right, amount, 8) shl 8) or
                        sharpen(color, top, bottom, left, right, amount, 0)
                }
            }
        }
    }

    /** As much as possible without going over white or below black. */
    private fun getAmount(top: Int, bottom: Int, left: Int, right: Int, shift: Int): Float {
        val a = top shr shift and 0xFF
        val b = bottom shr shift and 0xFF
        val c = left shr shift and 0xFF
        val d = right shr shift and 0xFF
        val lowest = min(min(a, b), min(c, d)) / 255f
        val highest = max(max(a, b), max(c, d)) / 255f
        val untilBlack = if (highest == 0f) 0f else lowest / (4 * highest)
        val untilWhite = if (lowest == 1f) 0f else (1 - highest) / (4 * lowest - 4)
        return max(-untilBlack, untilWhite)
    }

    private fun sharpen(color: Int, top: Int, bottom: Int, left: Int, right: Int, amount: Float, shift: Int): Int {
        val around = (top shr shift and 0xFF) + (bottom shr shift and 0xFF) +
            (left shr shift and 0xFF) + (right shr shift and 0xFF)
        val value = (around * amount + (color shr shift and 0xFF)) / (4 * amount + 1)
        return (value + 0.5f).toInt().coerceIn(0, 255)
    }

    private companion object {
        const val OPAQUE = 0xFF shl 24
        const val MAX_SHARPNESS = 0.25f - 1f / 16
        const val SHARPNESS = 0.87f
    }
}
