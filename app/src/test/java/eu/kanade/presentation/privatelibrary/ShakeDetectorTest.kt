package eu.kanade.presentation.privatelibrary

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ShakeDetectorTest {

    private val detector = ShakeDetector()

    /** Strong jolts at [times], with the phone at rest in between, measured every 20 ms. */
    private fun countShakes(vararg times: Long): Int {
        return (0L..times.max() step 20).count { now ->
            detector.onAcceleration(if (now in times) 25f else 0f, 0f, 9.8f, now)
        }
    }

    @Test
    fun `Three quick jolts are a shake`() {
        countShakes(1000, 1200, 1400) shouldBe 1
    }

    @Test
    fun `One bump isn't a shake, even if it's measured several times`() {
        countShakes(1000, 1020, 1040, 1060) shouldBe 0
    }

    @Test
    fun `Steps and slow movements aren't a shake`() {
        countShakes(1000, 1600, 2200, 2800, 3400) shouldBe 0
    }

    @Test
    fun `A long shake counts again only after three more jolts`() {
        countShakes(1000, 1200, 1400, 1600, 1800) shouldBe 1
        detector.onAcceleration(25f, 0f, 9.8f, 2000) shouldBe true
    }
}
