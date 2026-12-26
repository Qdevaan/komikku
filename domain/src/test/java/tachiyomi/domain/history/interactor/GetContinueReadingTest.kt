package tachiyomi.domain.history.interactor

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.model.RecentlyRead
import tachiyomi.domain.history.repository.HistoryRepository
import tachiyomi.domain.manga.interactor.GetCustomMangaInfo
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.rating.service.TitleRatings

class GetContinueReadingTest {
    private val privateIds = MutableStateFlow(emptySet<Long>())
    private val droppedIds = MutableStateFlow(emptySet<Long>())
    private val repository = mockk<HistoryRepository> {
        every { subscribeRecentlyRead(any()) } answers {
            flowOf((1L..5L).map(::entry).take(firstArg<Long>().toInt()))
        }
    }
    private val getNextChapters = mockk<GetNextChapters> {
        coEvery { await(any(), any(), onlyUnread = false) } answers {
            listOf(chapter(firstArg<Long>() * 10), chapter(firstArg<Long>() * 10 + 1))
        }
    }
    private val getCustomMangaInfo = mockk<GetCustomMangaInfo>().also { info ->
        every { info.get(any()) } returns null
    }
    private val getContinueReading = GetContinueReading(
        repository = repository,
        getNextChapters = getNextChapters,
        getCustomMangaInfo = getCustomMangaInfo,
        privateLibrary = mockk<PrivateLibrary> { every { subscribeIds() } returns privateIds },
        titleRatings = mockk<TitleRatings> { every { subscribeDroppedIds() } returns droppedIds },
    )

    @Test
    fun `has the next chapter of what was read last`() = runTest {
        val items = getContinueReading.subscribe(limit = 3).first()

        items.map { it.mangaId } shouldContainExactly listOf(1L, 2L, 3L)
        items.first().chapter.id shouldBe 10L
        items.first().chaptersLeft shouldBe 2
    }

    @Test
    fun `never has private entries, and others take their place`() = runTest {
        privateIds.value = setOf(1L, 3L)

        getContinueReading.subscribe(limit = 3).first().map { it.mangaId } shouldContainExactly listOf(2L, 4L, 5L)
    }

    @Test
    fun `leaves out what was dropped`() = runTest {
        privateIds.value = setOf(1L)
        droppedIds.value = setOf(2L)

        getContinueReading.subscribe(limit = 2).first().map { it.mangaId } shouldContainExactly listOf(3L, 4L)
    }

    @Test
    fun `leaves out what has no next chapter`() = runTest {
        coEvery { getNextChapters.await(2L, any(), onlyUnread = false) } returns emptyList()

        getContinueReading.subscribe(limit = 3).first().map { it.mangaId } shouldContainExactly listOf(1L, 3L)
    }

    private fun entry(id: Long) = RecentlyRead(mangaId = id, title = "Title $id", coverData = mockk(), chapterId = id)

    private fun chapter(id: Long) = Chapter.create().copy(id = id)
}
