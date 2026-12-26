package tachiyomi.domain.library.service

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.privatelibrary.FakePreferenceStore
import kotlin.time.Duration.Companion.days

class NewChapterAlertsTest {

    private val alerts = NewChapterAlerts(FakePreferenceStore())
    private val favorite = Manga.create().copy(source = 1, url = "/favorite")
    private val other = Manga.create().copy(source = 1, url = "/other")

    @Test
    fun `everything is right away without a summary`() = runTest {
        alerts.isRightAway(other) shouldBe true
        alerts.subscribeIsChosen(other).first() shouldBe null
    }

    @Test
    fun `only the chosen titles don't wait for the summary`() = runTest {
        alerts.dailySummary.set(true)
        alerts.setRightAway(favorite, true)

        alerts.isRightAway(favorite) shouldBe true
        alerts.isRightAway(other) shouldBe false
        alerts.subscribeIsChosen(favorite).first() shouldBe true

        alerts.setRightAway(favorite, false)
        alerts.isRightAway(favorite) shouldBe false
        alerts.subscribeIsChosen(favorite).first() shouldBe false
    }

    @Test
    fun `a summary goes on where the last one ended, but not further back than a week`() {
        val now = 1000.days.inWholeMilliseconds
        val yesterday = now - 1.days.inWholeMilliseconds
        alerts.getSummaryStart(now) shouldBe yesterday

        alerts.setSummarized(now - 3.days.inWholeMilliseconds)
        alerts.getSummaryStart(now) shouldBe now - 3.days.inWholeMilliseconds

        alerts.setSummarized(now - 8.days.inWholeMilliseconds)
        alerts.getSummaryStart(now) shouldBe yesterday

        // The clock was wrong
        alerts.setSummarized(now + 1)
        alerts.getSummaryStart(now) shouldBe yesterday
    }
}
