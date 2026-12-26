package tachiyomi.domain.recap.model

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.history.model.ReadChapter
import java.time.LocalDateTime
import java.time.Year
import java.time.YearMonth
import java.time.ZoneId
import kotlin.time.Duration.Companion.minutes

class ReadingRecapTest {

    private val zone = ZoneId.of("Asia/Karachi")
    private val march = RecapPeriod.Month(YearMonth.of(2026, 3))

    @Test
    fun `an empty month`() {
        val recap = ReadingRecap.of(march, emptyList(), zone)

        recap.chapters shouldBe 0
        recap.bestStreak shouldBe 0
        recap.parts shouldBe List(31) { 0 }
    }

    @Test
    fun `counts the days in the time zone of the phone`() {
        val recap = ReadingRecap.of(
            march,
            listOf(
                read(1, "2026-02-28T23:59"),
                read(1, "2026-03-01T00:01"),
                read(1, "2026-03-31T23:59"),
                read(1, "2026-04-01T00:00"),
            ),
            zone,
        )

        recap.chapters shouldBe 2
        recap.parts.first() shouldBe 1
        recap.parts.last() shouldBe 1
    }

    @Test
    fun `finds the longest run of days`() {
        val days = listOf("01", "02", "05", "06", "07", "07", "20")
        val recap = ReadingRecap.of(march, days.map { read(1, "2026-03-${it}T20:00") }, zone)

        recap.activeDays shouldBe 6
        recap.bestStreak shouldBe 3
    }

    @Test
    fun `sorts titles by chapters and then by time`() {
        val recap = ReadingRecap.of(
            march,
            listOf(
                read(1, "2026-03-01T20:00", minutes = 5),
                read(2, "2026-03-01T20:00", minutes = 9),
                read(3, "2026-03-01T20:00", minutes = 1),
                read(3, "2026-03-02T20:00", minutes = 1),
            ),
            zone,
        )

        recap.titles.map { it.mangaId } shouldContainExactly listOf(3L, 2L, 1L)
        recap.duration shouldBe 16.minutes
    }

    @Test
    fun `a year is split into months`() {
        val recap = ReadingRecap.of(
            RecapPeriod.WholeYear(Year.of(2026)),
            listOf(read(1, "2026-01-05T20:00"), read(1, "2026-12-31T20:00"), read(1, "2025-12-31T20:00")),
            zone,
        )

        recap.parts shouldContainExactly listOf(1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1)
    }

    @Test
    fun `the same genre in other letters is one genre`() {
        findTopGenres(
            listOf(
                listOf("Action", "Drama") to 3,
                listOf("action ", "ACTION", "") to 2,
                listOf("Comedy") to 1,
            ),
            count = 2,
        ) shouldContainExactly listOf("Action" to 5, "Drama" to 3)
    }

    private fun read(mangaId: Long, time: String, minutes: Int = 1): ReadChapter {
        return ReadChapter(mangaId, LocalDateTime.parse(time).atZone(zone).toInstant(), minutes.minutes)
    }
}
