package eu.kanade.presentation.reader

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.LocalTime

class NightOverlayTest {

    @Test
    fun `a night over midnight`() {
        listOf("21:59" to false, "22:00" to true, "00:00" to true, "06:59" to true, "07:00" to false).forEach {
            isNight(LocalTime.parse(it.first), startHour = 22, endHour = 7) shouldBe it.second
        }
    }

    @Test
    fun `a night after midnight`() {
        listOf("00:59" to false, "01:00" to true, "05:59" to true, "06:00" to false).forEach {
            isNight(LocalTime.parse(it.first), startHour = 1, endHour = 6) shouldBe it.second
        }
    }

    @Test
    fun `a night that ends at midnight`() {
        isNight(LocalTime.parse("23:59"), startHour = 20, endHour = 0) shouldBe true
        isNight(LocalTime.parse("00:00"), startHour = 20, endHour = 0) shouldBe false
    }
}
