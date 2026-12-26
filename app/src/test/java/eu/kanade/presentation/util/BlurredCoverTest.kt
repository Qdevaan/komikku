package eu.kanade.presentation.util

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class BlurredCoverTest {

    @Test
    fun `keeps a picture of one color`() {
        val color = 0xFF336699.toInt()
        boxBlur(IntArray(12) { color }, width = 4, height = 3, radius = 2).toList() shouldBe List(12) { color }
    }

    @Test
    fun `spreads a pixel over the ones around it`() {
        val black = 0xFF000000.toInt()
        val pixels = IntArray(25) { black }
        pixels[12] = 0xFFFFFFFF.toInt()

        val blurred = boxBlur(pixels, width = 5, height = 5, radius = 1)

        blurred[0] shouldBe black
        blurred[4] shouldBe black
        // A third of a third
        val grey = 0xFF1C1C1C.toInt()
        listOf(6, 7, 8, 11, 12, 13, 16, 17, 18).map { blurred[it] } shouldBe List(9) { grey }
    }
}
