package eu.kanade.tachiyomi.ui.reader.sharpen

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.math.hypot

class UpscalerTest {

    private fun gray(value: Int) = (0xFF shl 24) or (value shl 16) or (value shl 8) or value

    private fun brightness(color: Int) = color and 0xFF

    private fun enlarge(pixels: IntArray, width: Int, height: Int, targetWidth: Int, targetHeight: Int): IntArray {
        val upscaler = Upscaler(pixels, width, height, targetWidth, targetHeight)
        val enlarged = IntArray(targetWidth * targetHeight)
        // In parts, like several threads do it
        listOf(0, targetHeight / 3, targetHeight).zipWithNext { start, end -> upscaler.enlarge(enlarged, start, end) }
        val result = IntArray(targetWidth * targetHeight)
        listOf(0, targetHeight / 2, targetHeight).zipWithNext { start, end ->
            upscaler.sharpen(enlarged, result, start, end)
        }
        return result
    }

    /** A black circle, drawn as smooth as the size allows. */
    private fun circle(size: Int) = IntArray(size * size) { index ->
        val x = (index % size + 0.5) / size
        val y = (index / size + 0.5) / size
        val distance = (hypot(x - 0.5, y - 0.5) - 0.3) * size
        gray(((distance + 0.5).coerceIn(0.0, 1.0) * 255).toInt())
    }

    private fun bilinear(pixels: IntArray, size: Int, target: Int) = IntArray(target * target) { index ->
        val x = (((index % target) + 0.5) * size / target - 0.5).coerceIn(0.0, size - 1.0)
        val y = (((index / target) + 0.5) * size / target - 0.5).coerceIn(0.0, size - 1.0)
        val left = x.toInt()
        val top = y.toInt()
        val right = (left + 1).coerceAtMost(size - 1)
        val bottom = (top + 1).coerceAtMost(size - 1)
        fun value(column: Int, row: Int) = brightness(pixels[row * size + column])
        val upper = value(left, top) * (1 - (x - left)) + value(right, top) * (x - left)
        val lower = value(left, bottom) * (1 - (x - left)) + value(right, bottom) * (x - left)
        gray((upper * (1 - (y - top)) + lower * (y - top)).toInt())
    }

    private fun difference(first: IntArray, second: IntArray): Double {
        return first.indices.sumOf { abs(brightness(first[it]) - brightness(second[it])).toDouble() } / first.size
    }

    @Test
    fun `lines are closer to a page that was larger from the start`() {
        val small = circle(100)
        val large = circle(200)

        val better = difference(enlarge(small, 100, 100, 200, 200), large)
        val usual = difference(bilinear(small, 100, 200), large)

        (better < usual * 0.7) shouldBe true
    }

    @Test
    fun `leaves areas of one color alone`() {
        val color = (0xFF shl 24) or 0x3A7BC2
        val result = enlarge(IntArray(40 * 30) { color }, 40, 30, 70, 53)

        result.size shouldBe 70 * 53
        result.all { it == color } shouldBe true
    }

    @Test
    fun `white stays white and black stays black next to an edge`() {
        val pixels = IntArray(60 * 60) { if (it % 60 < 30) gray(0) else gray(255) }

        val result = enlarge(pixels, 60, 60, 120, 120)

        for (y in 0..<120) {
            brightness(result[y * 120 + 55]) shouldBe 0
            brightness(result[y * 120 + 64]) shouldBe 255
        }
    }

    @Test
    fun `keeps the size of an image that's large enough`() {
        val pixels = circle(50)
        enlarge(pixels, 50, 50, 50, 50).size shouldBe 2500
    }
}
