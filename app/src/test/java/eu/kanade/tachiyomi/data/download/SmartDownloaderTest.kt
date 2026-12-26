package eu.kanade.tachiyomi.data.download

import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.online.HttpSource
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.chapter.interactor.GetChapter
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.history.model.History
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.rating.service.TitleRatings
import tachiyomi.domain.source.service.SourceManager
import java.util.Date
import kotlin.time.Duration.Companion.days

/** Titles have the chapters id * 10 + 1 to id * 10 + 9. */
class SmartDownloaderTest {

    private val now = 1000.days.inWholeMilliseconds

    private var amount = 2
    private var tracked = emptySet<String>()
    private var privateIds = emptySet<Long>()
    private var droppedIds = emptySet<Long>()
    private var source: Source = mockk<HttpSource>()
    private val library = mutableListOf<LibraryManga>()
    private val readIds = mutableSetOf<Long>()
    private val downloaded = mutableSetOf<Long>()
    private val queued = MutableStateFlow(emptyList<Download>())
    private val started = mutableListOf<Long>()
    private val removed = mutableListOf<Long>()

    private val trackedPreference = mockk<Preference<Set<String>>> {
        every { get() } answers { tracked }
        every { set(any()) } answers { tracked = firstArg() }
    }

    private val downloadManager = mockk<DownloadManager> {
        every { queueState } returns queued
        every { isChapterDownloaded(any(), any(), any(), any(), any(), any()) } answers {
            thirdArg<String>().toLong() in downloaded
        }
        every { downloadChapters(any(), any(), any()) } answers {
            started += secondArg<List<Chapter>>().map { it.id }
        }
        every { deleteChapters(any(), any(), any(), any()) } answers {
            removed += firstArg<List<Chapter>>().map { it.id }
            Job().apply { complete() }
        }
    }

    private val downloader = SmartDownloader(
        preferences = mockk<DownloadPreferences> {
            every { smartDownloads.get() } answers { amount }
            every { smartDownloadedChapters } returns trackedPreference
        },
        downloadManager = downloadManager,
        downloadCache = mockk { every { isInitializing } returns MutableStateFlow(false) },
        getLibraryManga = mockk<GetLibraryManga> { coEvery { await() } answers { library } },
        getManga = mockk<GetManga> { coEvery { await(any<Long>()) } answers { manga(firstArg()) } },
        getChapter = mockk<GetChapter> {
            coEvery { await(any<Long>()) } answers { chapter(firstArg()).takeIf { it.id < 1000 } }
        },
        getHistory = mockk<GetHistory> {
            coEvery { await(any()) } answers {
                val lastRead = readIds.filter { it / 10 == firstArg<Long>() }.maxOrNull()
                listOfNotNull(lastRead?.let { History.create().copy(chapterId = it, readAt = Date(it)) })
            }
        },
        getNextChapters = mockk<GetNextChapters> {
            coEvery { await(any(), any<Boolean>()) } answers { unread(firstArg()) }
            coEvery { await(any(), any(), any()) } answers { unread(firstArg()).filter { it.id >= secondArg<Long>() } }
        },
        privateLibrary = mockk<PrivateLibrary> { coEvery { awaitIds() } answers { privateIds } },
        titleRatings = mockk<TitleRatings> { coEvery { awaitDroppedIds() } answers { droppedIds } },
        sourceManager = mockk<SourceManager> {
            every { isInitialized } returns MutableStateFlow(true)
            every { this@mockk.get(any()) } answers { source }
            every { getOrStub(any()) } returns mockk()
        },
        now = { now },
    )

    @Test
    fun `does nothing while it's off`() = runTest {
        amount = 0
        tracked = setOf("11|11")
        addTitle(1, read = 2)

        downloader.update(removeRead = true)

        started.shouldBeEmpty()
        removed.shouldBeEmpty()
    }

    @Test
    fun `gets the next chapters after the last one that was read`() = runTest {
        addTitle(1, read = 3)

        downloader.update(removeRead = true)

        started shouldContainExactly listOf(14, 15)
        tracked shouldContainExactlyInAnyOrder setOf("14|14", "15|15")
    }

    @Test
    fun `leaves out private and dropped titles, and those that weren't read lately`() = runTest {
        addTitle(1, read = 1)
        addTitle(2, read = 1, daysSinceRead = 20)
        addTitle(3, read = 1)
        droppedIds = setOf(3)
        privateIds = setOf(1)

        downloader.update(removeRead = true)

        started.shouldBeEmpty()
    }

    @Test
    fun `doesn't claim downloads that the user made`() = runTest {
        addTitle(1, read = 3)
        downloaded += 14L

        downloader.update(removeRead = true)

        started shouldContainExactly listOf(15)
        tracked shouldContainExactly setOf("15|15")
    }

    @Test
    fun `only downloads from sources on the internet`() = runTest {
        addTitle(1, read = 3)
        source = mockk()

        downloader.update(removeRead = true)

        started.shouldBeEmpty()
        tracked.shouldBeEmpty()
    }

    @Test
    fun `removes its own chapters once they're read, except the last one`() = runTest {
        addTitle(1, read = 3)
        downloaded += listOf(11L, 12L, 13L, 14L, 15L)
        tracked = setOf("12|12", "13|13", "14|14")

        downloader.update(removeRead = true)

        // The user made the download of 11
        removed shouldContainExactly listOf(12)
        tracked shouldContainExactlyInAnyOrder setOf("13|13", "14|14")
    }

    @Test
    fun `removes nothing while somebody may be reading`() = runTest {
        addTitle(1, read = 3)
        downloaded += listOf(12L, 14L, 15L)
        tracked = setOf("12|12")

        downloader.update(removeRead = false)

        removed.shouldBeEmpty()
        tracked shouldContainExactly setOf("12|12")
    }

    @Test
    fun `forgets chapters that aren't there or are another one now`() = runTest {
        addTitle(1, read = 3)
        downloaded += listOf(11L, 14L, 15L)
        tracked = setOf("1001|1001", "11|other")

        downloader.update(removeRead = true)

        removed.shouldBeEmpty()
        tracked.shouldBeEmpty()
    }

    private fun addTitle(id: Long, read: Int, daysSinceRead: Int = 1) {
        readIds += (1..read).map { id * 10 + it }
        library += LibraryManga(
            manga = manga(id),
            categories = emptyList(),
            totalChapters = 9,
            readCount = read.toLong(),
            bookmarkCount = 0,
            bookmarkReadCount = 0,
            chapterFlags = 0,
            latestUpload = 0,
            chapterFetchedAt = 0,
            lastRead = now - daysSinceRead.days.inWholeMilliseconds,
        )
    }

    private fun manga(id: Long) = Manga.create().copy(id = id, source = 1)

    private fun chapter(id: Long) = Chapter.create().copy(id = id, mangaId = id / 10, url = "$id", read = id in readIds)

    private fun unread(mangaId: Long) = (1..9).map { chapter(mangaId * 10 + it) }.filterNot { it.read }
}
