package eu.kanade.tachiyomi.ui.reader

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class BreakTimerTest {

    private val timer = BreakTimer()
    private var now = 1000.minutes

    @Test
    fun `counts while reading`() {
        read(20.minutes) shouldBe 20.minutes
    }

    @Test
    fun `a short pause neither counts nor starts over`() {
        read(20.minutes)
        now += 2.minutes
        read(10.minutes) shouldBe 30.minutes
    }

    @Test
    fun `a long pause is a break`() {
        read(20.minutes)
        now += 6.minutes
        read(10.minutes) shouldBe 10.minutes
    }

    @Test
    fun `starts over after a reminder`() {
        read(20.minutes)
        timer.restart()
        now += 15.seconds
        timer.onReading(now) shouldBe 15.seconds
    }

    private fun read(time: Duration): Duration {
        timer.onReading(now)
        repeat((time / BreakTimer.INTERVAL).toInt()) {
            now += BreakTimer.INTERVAL
            timer.onReading(now)
        }
        return timer.onReading(now)
    }
}
