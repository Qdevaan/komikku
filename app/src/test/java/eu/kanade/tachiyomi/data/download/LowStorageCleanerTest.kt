package eu.kanade.tachiyomi.data.download

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import kotlin.time.Duration.Companion.days

class LowStorageCleanerTest {

    private val gigabyte = 1L shl 30
    private val now = 1000.days.inWholeMilliseconds

    private var freeSpace = gigabyte
    private var threshold = 2
    private var excludedCategories = emptySet<String>()
    private val library = mutableListOf<LibraryManga>()
    private val chapters = mutableMapOf<Long, List<Chapter>>()
    private val removed = mutableListOf<Long>()

    private val downloadManager = mockk<DownloadManager> {
        every { queueState } returns MutableStateFlow(emptyList())
        every { getDownloadCount(any<Manga>()) } answers { chapters.getValue(firstArg<Manga>().id).size }
        every { isChapterDownloaded(any(), any(), any(), any(), any(), any()) } returns true
        every { deleteChapters(any(), any(), any(), any()) } answers {
            removed += firstArg<List<Chapter>>().map { it.id }
            freeSpace += gigabyte / 2
            Job().apply { complete() }
        }
    }

    private val cleaner = LowStorageCleaner(
        preferences = mockk<DownloadPreferences> {
            every { lowStorageCleanup.get() } answers { threshold }
            every { removeExcludeCategories.get() } answers { excludedCategories }
        },
        downloadManager = downloadManager,
        downloadCache = mockk { every { isInitializing } returns MutableStateFlow(false) },
        getLibraryManga = mockk<GetLibraryManga> { coEvery { await() } answers { library } },
        getChaptersByMangaId = mockk<GetChaptersByMangaId> {
            coEvery { await(any(), any()) } answers { chapters.getValue(firstArg()) }
        },
        sourceManager = mockk { every { getOrStub(any()) } returns mockk() },
        getFreeSpace = { freeSpace },
        now = { now },
    )

    @Test
    fun `does nothing while it's off`() = runTest {
        threshold = 0
        addTitle(1, daysSinceRead = 100, chapter(10))

        cleaner.clean() shouldBe null
        removed.shouldBeEmpty()
    }

    @Test
    fun `does nothing while there is enough space or it isn't known`() = runTest {
        addTitle(1, daysSinceRead = 100, chapter(10))

        freeSpace = 2 * gigabyte
        cleaner.clean() shouldBe null
        freeSpace = -1
        cleaner.clean() shouldBe null
        removed.shouldBeEmpty()
    }

    @Test
    fun `starts with what wasn't opened for the longest time and stops when there is enough space`() = runTest {
        addTitle(1, daysSinceRead = 20, chapter(10))
        addTitle(2, daysSinceRead = 300, chapter(20))
        addTitle(3, daysSinceRead = 100, chapter(30))

        cleaner.clean() shouldBe LowStorageCleaner.Result(chapters = 2, freedSpace = gigabyte)
        removed shouldContainExactly listOf(20L, 30L)
    }

    @Test
    fun `keeps unread and bookmarked chapters`() = runTest {
        addTitle(1, daysSinceRead = 100, chapter(10), chapter(11, read = false), chapter(12, bookmark = true))

        cleaner.clean()
        removed shouldContainExactly listOf(10L)
    }

    @Test
    fun `keeps titles of today and of excluded categories`() = runTest {
        excludedCategories = setOf("7")
        addTitle(1, daysSinceRead = 0, chapter(10))
        addTitle(2, daysSinceRead = 100, chapter(20), category = 7)

        cleaner.clean() shouldBe null
        removed.shouldBeEmpty()
    }

    private fun addTitle(id: Long, daysSinceRead: Int, vararg chapters: Chapter, category: Long = 0) {
        library += LibraryManga(
            manga = Manga.create().copy(id = id, source = 5),
            categories = listOf(category),
            totalChapters = 10,
            readCount = 1,
            bookmarkCount = 0,
            bookmarkReadCount = 0,
            chapterFlags = 0,
            latestUpload = 0,
            chapterFetchedAt = 0,
            lastRead = now - daysSinceRead.days.inWholeMilliseconds,
        )
        this.chapters[id] = chapters.toList()
    }

    private fun chapter(id: Long, read: Boolean = true, bookmark: Boolean = false): Chapter {
        return Chapter.create().copy(id = id, name = "Chapter $id", url = "/$id", read = read, bookmark = bookmark)
    }
}
