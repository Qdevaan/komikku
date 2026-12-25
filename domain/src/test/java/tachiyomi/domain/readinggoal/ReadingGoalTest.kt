package tachiyomi.domain.readinggoal

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.privatelibrary.FakePreferenceStore
import tachiyomi.domain.readinggoal.service.ReadingGoal
import tachiyomi.domain.readinggoal.service.ReadingGoalPreferences
import java.time.LocalDate

class ReadingGoalTest {

    private var today = LocalDate.of(2026, 12, 25)
    private val preferences = ReadingGoalPreferences(FakePreferenceStore())
    private val readingGoal = ReadingGoal(preferences) { today }

    private fun read(chapters: Int, isPrivate: Boolean = false) = repeat(chapters) { readingGoal.addChapter(isPrivate) }

    private fun getProgress(includePrivate: Boolean = false) = readingGoal.getProgress(includePrivate)

    @Test
    fun `Nothing is counted without a goal`() {
        read(3)

        preferences.log.get() shouldBe emptySet()
        getProgress() shouldBe ReadingGoal.Progress(goal = 0, chaptersToday = 0, streak = 0, bestStreak = 0)
        getProgress().isReached shouldBe false
    }

    @Test
    fun `The streak grows with each day, also over a new year, and ends after a missed one`() {
        preferences.dailyGoal.set(2)
        today = LocalDate.of(2026, 12, 30)
        repeat(3) {
            read(2)
            today = today.plusDays(1)
        }
        today shouldBe LocalDate.of(2027, 1, 2)
        // Today can still be reached
        getProgress().streak shouldBe 3
        read(1)
        getProgress() shouldBe ReadingGoal.Progress(goal = 2, chaptersToday = 1, streak = 3, bestStreak = 3)

        today = today.plusDays(1)
        getProgress().streak shouldBe 0
        read(2)
        getProgress() shouldBe ReadingGoal.Progress(goal = 2, chaptersToday = 2, streak = 1, bestStreak = 3)
    }

    @Test
    fun `A new goal only counts from today`() {
        preferences.dailyGoal.set(1)
        read(1)
        today = today.plusDays(1)
        read(1)
        getProgress().streak shouldBe 2

        preferences.dailyGoal.set(5)
        getProgress().isReached shouldBe false
        getProgress().streak shouldBe 1
    }

    @Test
    fun `Private chapters only show up when they're asked for`() {
        preferences.dailyGoal.set(3)
        read(1)
        read(2, isPrivate = true)

        getProgress() shouldBe ReadingGoal.Progress(goal = 3, chaptersToday = 1, streak = 0, bestStreak = 0)
        getProgress(includePrivate = true) shouldBe
            ReadingGoal.Progress(goal = 3, chaptersToday = 3, streak = 1, bestStreak = 1)
        Preference.isAppState(preferences.privateLog.key()) shouldBe true
    }

    @Test
    fun `Damaged values are ignored`() {
        preferences.dailyGoal.set(1)
        preferences.log.set(setOf("", "x:1:1", "1:2", "${today.toEpochDay()}:4:1"))

        getProgress().chaptersToday shouldBe 4
    }
}
