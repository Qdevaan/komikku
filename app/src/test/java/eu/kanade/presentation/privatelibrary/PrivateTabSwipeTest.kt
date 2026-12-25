package eu.kanade.presentation.privatelibrary

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class PrivateTabSwipeTest {

    private val swipe = PrivateTabSwipe(threshold = 100f)

    @Test
    fun `Swiping left opens Private and swiping right opens Main`() {
        repeat(3) { swipe.drag(-40f) }
        swipe.end() shouldBe true

        repeat(3) { swipe.drag(40f) }
        swipe.end() shouldBe false
    }

    @Test
    fun `Right-to-left languages have the tabs the other way around`() {
        val rtlSwipe = PrivateTabSwipe(threshold = 100f, isRtl = true)
        rtlSwipe.drag(120f)
        rtlSwipe.end() shouldBe true
        rtlSwipe.drag(-120f)
        rtlSwipe.end() shouldBe false
    }

    @Test
    fun `A short swipe or one that goes back does nothing`() {
        swipe.drag(-60f)
        swipe.end() shouldBe null

        swipe.drag(-150f)
        swipe.drag(100f)
        swipe.end() shouldBe null
    }

    @Test
    fun `Short swipes don't add up`() {
        repeat(5) {
            swipe.drag(-60f)
            swipe.end() shouldBe null
        }
    }

    @Test
    fun `Turning to another category doesn't switch the tab, but the next swipe can`() {
        swipe.drag(0f, pagesMoved = true)
        swipe.drag(-200f)
        swipe.end() shouldBe null

        swipe.drag(-200f)
        swipe.end() shouldBe true
    }
}
