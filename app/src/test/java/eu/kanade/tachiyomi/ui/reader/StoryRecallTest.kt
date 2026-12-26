package eu.kanade.tachiyomi.ui.reader

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.history.model.History
import java.util.Date
import kotlin.time.Duration.Companion.days

class StoryRecallTest {

    private val now = 1000.days.inWholeMilliseconds

    @Test
    fun `reminds of the story after two weeks`() {
        val history = listOf(read(1, daysAgo = 40), read(2, daysAgo = 20))

        StoryRecall.getLastRead(history, setOf(2, 1), now) shouldBe now - 20.days.inWholeMilliseconds
        StoryRecall.getLastRead(history, setOf(3, 2), now) shouldBe now - 20.days.inWholeMilliseconds
    }

    @Test
    fun `doesn't if it was read lately, never, or if the user goes on somewhere else`() {
        StoryRecall.getLastRead(listOf(read(1, daysAgo = 40), read(2, daysAgo = 3)), setOf(2, 1), now) shouldBe null
        StoryRecall.getLastRead(emptyList(), setOf(2, 1), now) shouldBe null
        StoryRecall.getLastRead(listOf(read(9, daysAgo = 40)), setOf(2, 1), now) shouldBe null
    }

    @Test
    fun `shows the pages right before`() {
        StoryRecall.getPages(previous = emptyList(), current = (1..20).toList(), page = 10) shouldContainExactly
            listOf(6, 7, 8, 9, 10)
        StoryRecall.getPages(previous = listOf(91, 92, 93, 94), current = listOf(1, 2, 3), page = 2) shouldContainExactly
            listOf(92, 93, 94, 1, 2)
        StoryRecall.getPages(previous = emptyList(), current = listOf(1, 2, 3), page = 0).shouldBeEmpty()
    }

    private fun read(chapterId: Long, daysAgo: Int) =
        History.create().copy(chapterId = chapterId, readAt = Date(now - daysAgo.days.inWholeMilliseconds))
}
