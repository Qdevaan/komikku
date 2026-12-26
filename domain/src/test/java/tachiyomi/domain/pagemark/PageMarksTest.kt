package tachiyomi.domain.pagemark

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.interactor.GetChapterByUrlAndMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.pagemark.model.PageMark
import tachiyomi.domain.pagemark.service.PageMarks
import tachiyomi.domain.privatelibrary.FakePreferenceStore
import tachiyomi.domain.privatelibrary.service.PrivateLibrary

class PageMarksTest {

    private val hiddenIds = MutableStateFlow(emptySet<Long>())
    private val getManga = mockk<GetManga> {
        coEvery { await(any<String>(), any<Long>()) } answers {
            val id = firstArg<String>().toLong()
            Manga.create().copy(id = id, source = secondArg(), url = firstArg()).takeIf { id < 10 }
        }
    }
    private val getChapter = mockk<GetChapterByUrlAndMangaId> {
        coEvery { await(any(), any()) } answers {
            val number = firstArg<String>().toLong()
            Chapter.create().copy(id = number, mangaId = secondArg(), chapterNumber = number.toDouble())
                .takeIf { number < 100 }
        }
    }
    private val marks = PageMarks(
        preferenceStore = FakePreferenceStore(),
        getManga = getManga,
        getChapter = getChapter,
        privateLibrary = mockk<PrivateLibrary> { every { subscribeHiddenIds() } returns hiddenIds },
    )

    @Test
    fun `a page has one mark, and the last note counts`() = runTest {
        marks.set(mark(manga = 1, chapter = 2, page = 3, note = "first"))
        marks.set(mark(manga = 1, chapter = 2, page = 3, note = "second"))
        marks.set(mark(manga = 1, chapter = 2, page = 4))

        marks.find(mark(manga = 1, chapter = 2, page = 3))?.note shouldBe "second"
        marks.find(mark(manga = 1, chapter = 2, page = 5)) shouldBe null
        marks.subscribe().first().single().items.map { it.mark.page } shouldContainExactly listOf(3, 4)
    }

    @Test
    fun `the title with the newest mark is first, and its marks follow the story`() = runTest {
        marks.set(mark(manga = 1, chapter = 1, page = 1, createdAt = 1))
        marks.set(mark(manga = 2, chapter = 5, page = 1, createdAt = 2))
        marks.set(mark(manga = 2, chapter = 4, page = 9, createdAt = 4))
        marks.set(mark(manga = 2, chapter = 4, page = 2, createdAt = 3))

        val groups = marks.subscribe().first()

        groups.map { it.manga.id } shouldContainExactly listOf(2, 1)
        groups.first().items.map { it.chapter.id to it.mark.page } shouldContainExactly listOf(4L to 2, 4L to 9, 5L to 1)
    }

    @Test
    fun `hides private titles while they're locked, and keeps their marks`() = runTest {
        marks.set(mark(manga = 1, chapter = 1, page = 1))

        hiddenIds.value = setOf(1L)
        marks.subscribe().first().shouldBeEmpty()
        hiddenIds.value = emptySet()
        marks.subscribe().first().map { it.manga.id } shouldContainExactly listOf(1)
    }

    @Test
    fun `leaves out what isn't on this phone, and keeps the marks`() = runTest {
        val missingTitle = mark(manga = 10, chapter = 1, page = 1)
        val missingChapter = mark(manga = 1, chapter = 100, page = 1)
        marks.set(missingTitle)
        marks.set(missingChapter)

        marks.subscribe().first().shouldBeEmpty()
        marks.find(missingTitle) shouldBe missingTitle
        marks.find(missingChapter) shouldBe missingChapter
    }

    @Test
    fun `finds chapters of a merged title in the title that they came from`() = runTest {
        val merged = mark(manga = 1, chapter = 1, page = 1)
        marks.set(merged.copy(chapter = merged.chapter.copy(owner = PageMark.Title(1, "2"))))

        val group = marks.subscribe().first().single()

        group.manga.id shouldBe 1
        group.items.single().chapter.mangaId shouldBe 2
    }

    @Test
    fun `can be removed`() = runTest {
        val mark = mark(manga = 1, chapter = 1, page = 1)
        marks.set(mark)
        marks.remove(mark.copy(note = "other"))

        marks.find(mark) shouldBe null
    }

    @Test
    fun `is the same after saving it`() {
        val mark = mark(manga = 1, chapter = 1, page = 1, note = "\"Hello\"\nworld")

        Json.decodeFromString<PageMark>(Json.encodeToString(mark)) shouldBe mark
    }

    private fun mark(manga: Long, chapter: Long, page: Int, note: String = "", createdAt: Long = 0): PageMark {
        val title = PageMark.Title(source = 1, url = "$manga")
        return PageMark(title, PageMark.Chapter("$chapter", owner = title), page, note, createdAt)
    }
}
