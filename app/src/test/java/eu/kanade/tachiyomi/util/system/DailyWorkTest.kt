package eu.kanade.tachiyomi.util.system

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDateTime

class DailyWorkTest {

    @Test
    fun `runs today, or tomorrow if the time is over`() {
        val now = LocalDateTime.of(2026, 12, 31, 19, 30)

        getDelayUntil(20, now) shouldBe Duration.ofMinutes(30)
        getDelayUntil(19, now) shouldBe Duration.ofMinutes(23 * 60 + 30)
        getDelayUntil(20, now.withHour(20).withMinute(0)) shouldBe Duration.ofDays(1)
    }
}
