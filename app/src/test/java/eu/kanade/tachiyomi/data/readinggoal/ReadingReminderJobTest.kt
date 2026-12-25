package eu.kanade.tachiyomi.data.readinggoal

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDateTime

class ReadingReminderJobTest {

    @Test
    fun `The next reminder is today, or tomorrow if the time is over`() {
        val now = LocalDateTime.of(2026, 12, 31, 19, 30)

        ReadingReminderJob.getDelay(now, 20) shouldBe Duration.ofMinutes(30)
        ReadingReminderJob.getDelay(now, 19) shouldBe Duration.ofMinutes(23 * 60 + 30)
        ReadingReminderJob.getDelay(now.withHour(20).withMinute(0), 20) shouldBe Duration.ofDays(1)
    }
}
