package tachiyomi.domain.mood

import eu.kanade.tachiyomi.source.model.SManga
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.mood.interactor.PickTitles
import tachiyomi.domain.mood.model.Wish
import tachiyomi.domain.privatelibrary.FakePreferenceStore
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.rating.model.TitleRating
import tachiyomi.domain.rating.service.TitleRatings

class PickTitlesTest {

    private val library = mutableListOf<LibraryManga>()
    private var privateIds = emptySet<Long>()
    private val ratings = TitleRatings(FakePreferenceStore(), mockk())
    private val pickTitles = PickTitles(
        getLibraryManga = mockk<GetLibraryManga> { coEvery { await() } answers { library } },
        titleRatings = ratings,
        privateLibrary = mockk<PrivateLibrary> { coEvery { awaitIds() } answers { privateIds } },
    )

    @Test
    fun `picks what fits all of the wishes`() = runTest {
        add(1, "Romantic Comedy", total = 10, isFinished = true)
        add(2, "Comedy", total = 10)
        add(3, "Comedy", total = 300, isFinished = true)
        add(4, "Drama", total = 10, isFinished = true)

        pick(Wish.FUNNY, Wish.SHORT, Wish.FINISHED) shouldContainExactly listOf(1)
        pick(Wish.FUNNY) shouldContainExactlyInAnyOrder listOf(1, 2, 3)
        pick() shouldContainExactlyInAnyOrder listOf(1, 2, 3, 4)
        pick(Wish.SCARY).shouldBeEmpty()
    }

    @Test
    fun `leaves out what was started if the user wants something new`() = runTest {
        add(1, "Comedy", total = 10, read = 3)
        add(2, "Comedy", total = 10)

        pick(Wish.NOT_STARTED) shouldContainExactly listOf(2)
    }

    @Test
    fun `never picks private or dropped titles, nor those without anything left to read`() = runTest {
        add(1, "Comedy", total = 10)
        add(2, "Comedy", total = 10)
        add(3, "Comedy", total = 10, read = 10)
        add(4, "Comedy", total = 10)
        privateIds = setOf(1)
        ratings.set(manga(2), TitleRating(isDropped = true))

        pick() shouldContainExactly listOf(4)
        pick(Wish.FUNNY) shouldContainExactly listOf(4)
    }

    private suspend fun pick(vararg wishes: Wish) = pickTitles.await(wishes.toSet()).map { it.manga.id }

    private fun manga(id: Long) = Manga.create().copy(id = id, source = 1, url = "/$id")

    private fun add(id: Long, genre: String, total: Long, read: Long = 0, isFinished: Boolean = false) {
        val status = if (isFinished) SManga.COMPLETED else SManga.ONGOING
        library += LibraryManga(
            manga = manga(id).copy(ogGenre = listOf(genre), ogStatus = status.toLong()),
            categories = emptyList(),
            totalChapters = total,
            readCount = read,
            bookmarkCount = 0,
            bookmarkReadCount = 0,
            chapterFlags = 0,
            latestUpload = 0,
            chapterFetchedAt = 0,
            lastRead = 0,
        )
    }
}
