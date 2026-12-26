package eu.kanade.tachiyomi.ui.reader.viewer.pager

import eu.kanade.tachiyomi.ui.reader.viewer.pager.PanelFinder.Panel
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.math.roundToInt

class PanelFinderTest {

    private val top = Box(20, 20, 380, 180)
    private val left = Box(20, 200, 190, 380)
    private val right = Box(210, 200, 380, 380)
    private val bottom = Box(20, 400, 380, 580)

    @Test
    fun `finds the panels in reading order`() {
        val page = Image(400, 600).apply { listOf(top, left, right, bottom).forEach(::panel) }

        page.find(isRightToLeft = true) shouldBe listOf(top, right, left, bottom)
        page.find(isRightToLeft = false) shouldBe listOf(top, left, right, bottom)
    }

    @Test
    fun `finds panels on a black page`() {
        val page = Image(400, 600, background = 0).apply {
            listOf(top, left, right, bottom).forEach { panel(it, border = 220, inside = 255) }
        }

        page.find() shouldBe listOf(top, right, left, bottom)
    }

    @Test
    fun `finds panels on a gray scan with noise`() {
        val page = Image(400, 600, background = 240).apply {
            listOf(top, left, right, bottom).forEach(::panel)
            for (index in pixels.indices step 7) pixels[index] = gray(if (index % 2 == 0) 230 else 250)
        }

        page.find().size shouldBe 4
    }

    @Test
    fun `reads a column of small panels next to a tall one`() {
        val tall = Box(210, 20, 380, 580)
        val first = Box(20, 20, 190, 290)
        val second = Box(20, 310, 190, 580)
        val page = Image(400, 600).apply { listOf(tall, first, second).forEach(::panel) }

        page.find(isRightToLeft = true) shouldBe listOf(tall, first, second)
        page.find(isRightToLeft = false) shouldBe listOf(first, second, tall)
    }

    @Test
    fun `reads panels with a slanted line between them in order`() {
        val page = Image(400, 600).apply {
            // The line between the first two goes down from 180 to 220
            slanted(20, 380, topLeft = 20, topRight = 20, bottomLeft = 180, bottomRight = 220)
            slanted(20, 380, topLeft = 200, topRight = 240, bottomLeft = 400, bottomRight = 400)
            panel(Box(20, 420, 380, 580))
        }

        page.find().map { it.top } shouldBe listOf(20, 200, 420)
    }

    @Test
    fun `reads one page after the other when there are two`() {
        val page = Image(800, 600).apply {
            listOf(0, 400).forEach { x ->
                panel(Box(x + 20, 20, x + 380, 290))
                panel(Box(x + 20, 310, x + 380, 580))
            }
        }

        page.find(isRightToLeft = true).map { it.left to it.top } shouldBe
            listOf(420 to 20, 420 to 310, 20 to 20, 20 to 310)
        page.find(isRightToLeft = false).map { it.left to it.top } shouldBe
            listOf(20 to 20, 20 to 310, 420 to 20, 420 to 310)
    }

    @Test
    fun `a panel includes the text next to it, but not the page number`() {
        val page = Image(400, 600).apply {
            panel(Box(20, 20, 380, 280))
            panel(Box(20, 330, 380, 560))
            fill(Box(150, 288, 250, 304), 0)
            fill(Box(195, 585, 205, 592), 0)
        }

        page.find() shouldBe listOf(Box(20, 20, 380, 304), Box(20, 330, 380, 560))
    }

    @Test
    fun `shows the whole page if there's only one picture`() {
        Image(400, 600).apply { panel(Box(20, 20, 380, 580)) }.find().shouldBeEmpty()
        Image(400, 600, background = 120).find().shouldBeEmpty()
        Image(400, 600).find().shouldBeEmpty()
    }

    @Test
    fun `shows the whole page if the panels are only a small part of it`() {
        val page = Image(400, 600).apply {
            fill(Box(100, 100, 180, 160), 0)
            fill(Box(100, 300, 180, 360), 0)
        }

        page.find().shouldBeEmpty()
    }

    @Test
    fun `ignores images that are too small`() {
        PanelFinder.find(IntArray(100), 10, 10, isRightToLeft = true).shouldHaveSize(0)
    }

    private data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int)

    private class Image(val width: Int, val height: Int, background: Int = 255) {
        val pixels = IntArray(width * height) { gray(background) }

        fun gray(value: Int) = (0xFF shl 24) or (value shl 16) or (value shl 8) or value

        fun fill(box: Box, value: Int) {
            for (y in box.top..<box.bottom) for (x in box.left..<box.right) pixels[y * width + x] = gray(value)
        }

        /** As white inside as the page, so only the border separates them. */
        fun panel(box: Box, border: Int = 0, inside: Int = 255) {
            fill(box, border)
            fill(Box(box.left + 2, box.top + 2, box.right - 2, box.bottom - 2), inside)
        }

        fun panel(box: Box) = panel(box, border = 0)

        fun slanted(left: Int, right: Int, topLeft: Int, topRight: Int, bottomLeft: Int, bottomRight: Int) {
            for (x in left..<right) {
                val part = (x - left).toFloat() / (right - left)
                val top = (topLeft + (topRight - topLeft) * part).roundToInt()
                val bottom = (bottomLeft + (bottomRight - bottomLeft) * part).roundToInt()
                fill(Box(x, top, x + 1, bottom), 60)
            }
        }

        fun find(isRightToLeft: Boolean = true): List<Box> {
            return PanelFinder.find(pixels, width, height, isRightToLeft).map { it.toBox() }
        }

        private fun Panel.toBox() = Box(
            left = (left * width).roundToInt(),
            top = (top * height).roundToInt(),
            right = (right * width).roundToInt(),
            bottom = (bottom * height).roundToInt(),
        )
    }
}
