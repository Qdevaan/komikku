package eu.kanade.tachiyomi.ui.reader.sharpen

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class PageSharpenerTest {

    @Test
    fun `enlarges a small page to the width it's shown with`() {
        PageSharpener.getScale(width = 960, height = 1400, viewWidth = 1440) shouldBe 1.5f
        PageSharpener.getScale(width = 400, height = 600, viewWidth = 1440) shouldBe 2f
    }

    @Test
    fun `leaves large pages and long strips alone`() {
        PageSharpener.getScale(width = 1400, height = 2000, viewWidth = 1440) shouldBe null
        PageSharpener.getScale(width = 800, height = 15_000, viewWidth = 1440) shouldBe null
        PageSharpener.getScale(width = 0, height = 0, viewWidth = 1440) shouldBe null
    }
}
