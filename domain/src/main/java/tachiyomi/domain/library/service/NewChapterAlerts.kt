package tachiyomi.domain.library.service

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.privatelibrary.model.toPrivateEntry

/** Knows which new chapters the user wants to hear about right away, and which can wait for the daily summary. */
class NewChapterAlerts(
    preferenceStore: PreferenceStore,
) {

    val dailySummary: Preference<Boolean> = preferenceStore.getBoolean("new_chapters_daily_summary", false)

    /** Hour of the day, 0 to 23. */
    val summaryHour: Preference<Int> = preferenceStore.getInt("new_chapters_summary_hour", 19)

    /** Source and url of the titles that don't wait for the summary. */
    private val titlesRightAway: Preference<Set<String>> = preferenceStore.getStringSet(
        "new_chapters_alert_titles",
        emptySet(),
    )

    private val lastSummary: Preference<Long> = preferenceStore.getLong(
        Preference.appStateKey("new_chapters_last_summary"),
        0,
    )

    fun isRightAway(manga: Manga): Boolean = !dailySummary.get() || manga.toValue() in titlesRightAway.get()

    /** Null while every title alerts right away, because there's nothing to choose then. */
    fun subscribeIsChosen(manga: Manga): Flow<Boolean?> {
        val value = manga.toValue()
        return combine(dailySummary.changes(), titlesRightAway.changes()) { isOn, titles ->
            if (isOn) value in titles else null
        }
            .distinctUntilChanged()
    }

    @Synchronized
    fun setRightAway(manga: Manga, isRightAway: Boolean) {
        val titles = titlesRightAway.get()
        titlesRightAway.set(if (isRightAway) titles + manga.toValue() else titles - manga.toValue())
    }

    /** Since when chapters belong in a summary at [now]. Not the ones from long ago if there was none for a while. */
    fun getSummaryStart(now: Long): Long {
        val last = lastSummary.get()
        return if (last in now - LONGEST..now) last else now - DAY
    }

    fun setSummarized(now: Long) = lastSummary.set(now)

    private fun Manga.toValue(): String = toPrivateEntry().serialize()

    private companion object {
        const val DAY = 24 * 60 * 60 * 1000L
        const val LONGEST = 7 * DAY
    }
}
