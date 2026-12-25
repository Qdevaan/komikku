package tachiyomi.domain.readinggoal.service

import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

class ReadingGoalPreferences(
    preferenceStore: PreferenceStore,
) {

    /** Chapters to read each day, or 0 if there is no goal. */
    val dailyGoal: Preference<Int> = preferenceStore.getInt("reading_goal_chapters", 0)

    val remind: Preference<Boolean> = preferenceStore.getBoolean("reading_goal_reminder", false)

    /** Hour of the day, 0 to 23. */
    val reminderHour: Preference<Int> = preferenceStore.getInt("reading_goal_reminder_hour", 20)

    /** How much was read each day, see [ReadingGoal]. */
    val log: Preference<Set<String>> = preferenceStore.getStringSet("reading_goal_log", emptySet())

    /** Like [log] for private entries. It's app state, so it isn't written to backups. */
    val privateLog: Preference<Set<String>> = preferenceStore.getStringSet(
        Preference.appStateKey("reading_goal_private_log"),
        emptySet(),
    )
}
