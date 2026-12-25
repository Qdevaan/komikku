package tachiyomi.domain.readinggoal.service

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.LocalDate

/**
 * Counts the chapters that are read each day. Private entries are counted separately, so the numbers don't tell about
 * them while the private library is locked.
 */
class ReadingGoal(
    private val preferences: ReadingGoalPreferences,
    private val today: () -> LocalDate = LocalDate::now,
) {

    /** Does nothing while there is no goal. */
    fun addChapter(isPrivate: Boolean) {
        val goal = preferences.dailyGoal.get()
        if (goal <= 0) return
        val preference = if (isPrivate) preferences.privateLog else preferences.log
        synchronized(this) {
            val day = today().toEpochDay()
            val log = parse(preference.get())
            val newDay = Day(chapters = (log[day]?.chapters ?: 0) + 1, goal = goal)
            preference.set((log + (day to newDay)).mapTo(HashSet()) { (day, it) -> "$day:${it.chapters}:${it.goal}" })
        }
    }

    fun subscribe(includePrivate: Boolean): Flow<Progress> {
        return combine(
            preferences.dailyGoal.changes(),
            preferences.log.changes(),
            preferences.privateLog.changes(),
        ) { _, _, _ -> getProgress(includePrivate) }
            .distinctUntilChanged()
    }

    fun getProgress(includePrivate: Boolean): Progress {
        val goal = preferences.dailyGoal.get()
        val days = parse(preferences.log.get()).toMutableMap()
        if (includePrivate) {
            parse(preferences.privateLog.get()).forEach { (date, day) ->
                val other = days[date]
                days[date] = Day(day.chapters + (other?.chapters ?: 0), maxOf(day.goal, other?.goal ?: 0))
            }
        }

        val currentDay = today().toEpochDay()
        val chaptersToday = days[currentDay]?.chapters ?: 0
        // Past days keep the goal they had, today has the current one
        val reachedDays = days.filter { (date, day) -> date != currentDay && day.chapters >= day.goal }
            .keys.toMutableSet()
        if (goal > 0 && chaptersToday >= goal) reachedDays += currentDay

        // The streak isn't over as long as today isn't
        val lastDay = if (currentDay in reachedDays) currentDay else currentDay - 1
        return Progress(
            goal = goal,
            chaptersToday = chaptersToday,
            streak = reachedDays.getStreakUntil(lastDay),
            bestStreak = reachedDays.filter { it + 1 !in reachedDays }.maxOfOrNull { reachedDays.getStreakUntil(it) } ?: 0,
        )
    }

    private fun Set<Long>.getStreakUntil(day: Long): Int = generateSequence(day) { it - 1 }.takeWhile { it in this }.count()

    private fun parse(log: Set<String>): Map<Long, Day> {
        return log.mapNotNull { value ->
            val numbers = value.split(":").map { it.toLongOrNull() ?: return@mapNotNull null }
            if (numbers.size != 3) return@mapNotNull null
            numbers[0] to Day(numbers[1].toInt(), numbers[2].toInt())
        }
            .toMap()
    }

    private class Day(val chapters: Int, val goal: Int)

    /** @property streak how many days in a row the goal was reached. */
    data class Progress(
        val goal: Int,
        val chaptersToday: Int,
        val streak: Int,
        val bestStreak: Int,
    ) {
        val isReached: Boolean get() = goal > 0 && chaptersToday >= goal
    }
}
