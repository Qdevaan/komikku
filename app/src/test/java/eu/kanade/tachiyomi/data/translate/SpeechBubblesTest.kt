package eu.kanade.tachiyomi.data.translate

import eu.kanade.tachiyomi.data.translate.SpeechBubbles.Box
import eu.kanade.tachiyomi.data.translate.SpeechBubbles.Line
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SpeechBubblesTest {

    private fun line(text: String, left: Int, top: Int, width: Int, height: Int) =
        Line(text, Box(left, top, left + width, top + height))

    @Test
    fun `joins the lines of a bubble from top to bottom`() {
        val bubbles = SpeechBubbles.group(
            listOf(
                line("ARE YOU?", left = 120, top = 130, width = 80, height = 20),
                line("WHO", left = 140, top = 100, width = 40, height = 20),
                line("GO AWAY!", left = 500, top = 110, width = 90, height = 20),
            ),
            hasSpaces = true,
        )

        bubbles.map { it.text } shouldContainExactlyInAnyOrder listOf("WHO ARE YOU?", "GO AWAY!")
        bubbles.first { it.text.startsWith("WHO") }.box shouldBe Box(120, 100, 200, 150)
    }

    @Test
    fun `joins vertical lines from right to left without spaces`() {
        val bubbles = SpeechBubbles.group(
            listOf(
                line("ですか", left = 100, top = 100, width = 24, height = 70),
                line("あなたは", left = 160, top = 100, width = 24, height = 95),
                line("だれ", left = 130, top = 100, width = 24, height = 50),
            ),
            hasSpaces = false,
        )

        bubbles.map { it.text } shouldBe listOf("あなたはだれですか")
    }

    @Test
    fun `text of another size is something else`() {
        val bubbles = SpeechBubbles.group(
            listOf(
                line("HELP", left = 100, top = 100, width = 60, height = 20),
                line("BOOM", left = 90, top = 125, width = 200, height = 90),
            ),
            hasSpaces = true,
        )

        bubbles.size shouldBe 2
    }

    @Test
    fun `puts split words together`() {
        val lines = listOf(
            line("under-", left = 100, top = 100, width = 60, height = 20),
            line("stand", left = 100, top = 122, width = 60, height = 20),
        )

        SpeechBubbles.group(lines, hasSpaces = true).single().text shouldBe "understand"
    }

    @Test
    fun `leaves out what isn't text`() {
        SpeechBubbles.group(listOf(line("…!?", 0, 0, 20, 20)), hasSpaces = true).shouldBeEmpty()
    }

    @Test
    fun `a page stays whole, and every place on a long strip belongs to one part`() {
        PageTiles.split(1000, 1500) shouldBe listOf(PageTiles.Tile(0, 1500, 0, 1500))

        val tiles = PageTiles.split(800, 12_345)
        listOf(0, 1599, 1600, 1601, 5000, 12_344).forEach { y -> tiles.count { it.owns(y) } shouldBe 1 }
        tiles.first().top shouldBe 0
        tiles.last().bottom shouldBe 12_345
        tiles.zipWithNext().all { (first, second) -> first.bottom > second.top } shouldBe true
    }
}
