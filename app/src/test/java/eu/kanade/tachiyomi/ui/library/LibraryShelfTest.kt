package eu.kanade.tachiyomi.ui.library

import io.kotest.matchers.collections.shouldContainExactly
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import tachiyomi.domain.library.model.LibraryManga
import kotlin.time.Duration.Companion.days

class LibraryShelfTest {

    private val now = 1000.days.inWholeMilliseconds

    @Test
    fun `a new title is only on the shelf of those not started`() {
        shelvesOf(total = 2, read = 0) shouldContainExactly listOf(LibraryShelf.NOT_STARTED)
    }

    @Test
    fun `a title with an open first chapter has been started`() {
        shelvesOf(total = 50, read = 0, daysSinceRead = 1) shouldContainExactly emptyList()
    }

    @Test
    fun `a few chapters left is almost finished`() {
        shelvesOf(total = 10, read = 7, daysSinceRead = 1) shouldContainExactly listOf(LibraryShelf.ALMOST_FINISHED)
        shelvesOf(total = 200, read = 180, daysSinceRead = 1) shouldContainExactly listOf(LibraryShelf.ALMOST_FINISHED)
        shelvesOf(total = 200, read = 179, daysSinceRead = 1) shouldContainExactly emptyList()
    }

    @Test
    fun `a finished title is on no shelf`() {
        shelvesOf(total = 10, read = 10, daysSinceRead = 300) shouldContainExactly emptyList()
    }

    @Test
    fun `an unfinished title is forgotten after a month`() {
        shelvesOf(total = 100, read = 5, daysSinceRead = 29) shouldContainExactly emptyList()
        shelvesOf(total = 100, read = 5, daysSinceRead = 31) shouldContainExactly listOf(LibraryShelf.FORGOTTEN)
    }

    private fun shelvesOf(total: Long, read: Long, daysSinceRead: Int? = null): List<LibraryShelf> {
        val item = LibraryManga(
            manga = mockk { every { id } returns 1 },
            categories = emptyList(),
            totalChapters = total,
            readCount = read,
            bookmarkCount = 0,
            bookmarkReadCount = 0,
            chapterFlags = 0,
            latestUpload = 0,
            chapterFetchedAt = 0,
            lastRead = daysSinceRead?.let { now - it.days.inWholeMilliseconds } ?: 0,
        )
        return listOf(item).findShelves(now)
    }
}
