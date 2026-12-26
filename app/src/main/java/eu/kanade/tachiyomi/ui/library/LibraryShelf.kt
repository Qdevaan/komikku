package eu.kanade.tachiyomi.ui.library

import dev.icerock.moko.resources.StringResource
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.i18n.kmk.KMR
import kotlin.time.Duration.Companion.days

/** Titles of the library that belong together because of how far they were read. */
enum class LibraryShelf(val titleRes: StringResource) {
    ALMOST_FINISHED(KMR.strings.shelf_almost_finished),
    NOT_STARTED(KMR.strings.shelf_not_started),
    FORGOTTEN(KMR.strings.shelf_forgotten),
    ;

    /** @param now In milliseconds. */
    fun includes(item: LibraryManga, now: Long): Boolean = when (this) {
        ALMOST_FINISHED ->
            item.hasStarted && item.unreadCount in 1..maxOf(MIN_CHAPTERS_LEFT, item.totalChapters / 10)
        // The first chapter can be open without being finished yet
        NOT_STARTED -> !item.hasStarted && item.lastRead == 0L
        FORGOTTEN -> item.lastRead > 0 && item.unreadCount > 0 && now - item.lastRead > FORGOTTEN_AFTER
    }

    private companion object {
        const val MIN_CHAPTERS_LEFT = 3L
        val FORGOTTEN_AFTER = 30.days.inWholeMilliseconds
    }
}

/** The shelves that have any of these titles. */
internal fun List<LibraryManga>.findShelves(now: Long): List<LibraryShelf> {
    return LibraryShelf.entries.filter { shelf -> any { shelf.includes(it, now) } }
}
