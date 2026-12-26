package tachiyomi.domain.suggestion

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.privatelibrary.FakePreferenceStore
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.rating.model.TitleRating
import tachiyomi.domain.rating.service.TitleRatings
import tachiyomi.domain.suggestion.interactor.GetSuggestions
import kotlin.time.Duration.Companion.days

class GetSuggestionsTest {

    private val now = 1000.days.inWholeMilliseconds
    private val library = mutableListOf<LibraryManga>()
    private var privateIds = emptySet<Long>()
    private val ratings = TitleRatings(FakePreferenceStore(), mockk())
    private val getSuggestions = GetSuggestions(
        getLibraryManga = mockk<GetLibraryManga> { coEvery { await() } answers { library } },
        titleRatings = ratings,
        privateLibrary = mockk<PrivateLibrary> { coEvery { awaitIds() } answers { privateIds } },
        now = { now },
    )

    @Test
    fun `suggests what's like the titles that were read to the end`() = runTest {
        add(1, "Action", "Drama", read = 20, total = 20)
        add(2, "Action", read = 30, total = 30)
        // Left after two chapters
        add(3, "Romance", read = 2, total = 50)
        add(10, "Romance")
        add(11, "action ", "School")
        add(12, "Drama", "Action")

        val suggestions = getSuggestions.await(limit = 10)

        suggestions.map { it.manga.id } shouldContainExactly listOf(12, 11)
        suggestions.first().reasons shouldContainExactly listOf("Action", "Drama")
    }

    @Test
    fun `stars and dropping count more than what was read`() = runTest {
        add(1, "Action", read = 20, total = 20)
        add(2, "Romance", read = 1, total = 50)
        add(3, "Comedy", read = 20, total = 20)
        ratings.set(manga(1), TitleRating(stars = 1))
        ratings.set(manga(2), TitleRating(stars = 5))
        ratings.set(manga(3), TitleRating(stars = 5, isDropped = true))
        add(10, "Action")
        add(11, "Romance")
        add(12, "Comedy")

        getSuggestions.await(limit = 10).map { it.manga.id } shouldContainExactly listOf(11)
    }

    @Test
    fun `private titles are neither suggested nor a reason`() = runTest {
        add(1, "Action", read = 20, total = 20)
        add(2, "Action", read = 20, total = 20)
        add(3, "Drama", read = 20, total = 20)
        add(4, "Secret", read = 20, total = 20)
        add(10, "Secret", "School")
        add(11, "Action")
        add(12, "Drama")
        privateIds = setOf(4, 12)

        getSuggestions.await(limit = 10).map { it.manga.id } shouldContainExactly listOf(11)
        getSuggestions.awaitFavorites().map { it.id } shouldContainExactly listOf(1, 2, 3)
    }

    @Test
    fun `says nothing without enough to go by`() = runTest {
        add(1, "Action", read = 20, total = 20)
        add(2, "Action", read = 20, total = 20)
        add(10, "Action")

        getSuggestions.await(limit = 10).shouldBeEmpty()
    }

    @Test
    fun `doesn't suggest what was dropped before starting it`() = runTest {
        add(1, "Action", read = 20, total = 20)
        add(2, "Action", read = 20, total = 20)
        add(3, "Action", read = 20, total = 20)
        add(10, "Action")
        ratings.set(manga(10), TitleRating(isDropped = true))

        getSuggestions.await(limit = 10).shouldBeEmpty()
    }

    private fun manga(id: Long, genres: List<String> = emptyList()) =
        Manga.create().copy(id = id, source = 1, url = "$id", ogGenre = genres)

    private fun add(id: Long, vararg genres: String, read: Long = 0, total: Long = 10) {
        library += LibraryManga(
            manga = manga(id, genres.toList()),
            categories = emptyList(),
            totalChapters = total,
            readCount = read,
            bookmarkCount = 0,
            bookmarkReadCount = 0,
            chapterFlags = 0,
            latestUpload = 0,
            chapterFetchedAt = 0,
            lastRead = if (read > 0) now - 100.days.inWholeMilliseconds else 0,
        )
    }
}
