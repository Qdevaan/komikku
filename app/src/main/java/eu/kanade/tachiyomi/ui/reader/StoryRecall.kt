package eu.kanade.tachiyomi.ui.reader

import tachiyomi.domain.history.model.History
import kotlin.time.Duration.Companion.days

/** Decides whether and how to remind the user of the story when they come back to a title after a long time. */
object StoryRecall {

    const val MAX_PAGES = 5

    /** With fewer pages than this from the opened chapter, the end of the one before says more. */
    private const val MIN_PAGES = 3
    private val LONG_AGO = 14.days.inWholeMilliseconds

    /**
     * @param chapterIds the opened chapter and the one before it
     * @return when the user last read the title, or null if it isn't long ago, or they go on somewhere else
     */
    fun getLastRead(history: List<History>, chapterIds: Set<Long>, now: Long): Long? {
        val last = history.maxByOrNull { it.readAt?.time ?: 0 } ?: return null
        val lastRead = last.readAt?.time ?: return null
        return lastRead.takeIf { last.chapterId in chapterIds && it > 0 && now - it >= LONG_AGO }
    }

    fun needsPreviousChapter(page: Int): Boolean = page < MIN_PAGES

    /** The pages right before [page], where the user goes on. */
    fun <T> getPages(previous: List<T>, current: List<T>, page: Int): List<T> {
        return (previous + current.take(page)).takeLast(MAX_PAGES)
    }
}
