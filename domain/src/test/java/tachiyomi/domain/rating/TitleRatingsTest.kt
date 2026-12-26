package tachiyomi.domain.rating

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.privatelibrary.FakePreferenceStore
import tachiyomi.domain.rating.model.TitleRating
import tachiyomi.domain.rating.service.TitleRatings

class TitleRatingsTest {

    private val getManga = mockk<GetManga> {
        coEvery { await(any<String>(), any<Long>()) } answers { manga(firstArg<String>().toLong()) }
        // Not on this phone
        coEvery { await("3", any<Long>()) } returns null
    }
    private val ratings = TitleRatings(FakePreferenceStore(), getManga)

    @Test
    fun `keeps the rating of each title`() = runTest {
        ratings.set(manga(1), TitleRating(stars = 4))

        ratings.get(manga(1)) shouldBe TitleRating(stars = 4)
        ratings.subscribe(manga(1)).first() shouldBe TitleRating(stars = 4)
        ratings.get(manga(2)) shouldBe TitleRating.NONE

        ratings.set(manga(1), TitleRating.NONE)
        ratings.get(manga(1)) shouldBe TitleRating.NONE
    }

    @Test
    fun `knows what was dropped`() = runTest {
        ratings.set(manga(1), TitleRating(stars = 4))
        ratings.set(manga(2), TitleRating(isDropped = true))
        ratings.set(manga(3), TitleRating(isDropped = true))

        ratings.awaitDroppedIds() shouldContainExactly setOf(2L)
    }

    @Test
    fun `is the same after saving it`() {
        val saved = mapOf("1|/a" to TitleRating(3, true), "2|/b" to TitleRating(5))

        Json.decodeFromString<Map<String, TitleRating>>(Json.encodeToString(saved)) shouldBe saved
    }

    private fun manga(id: Long) = Manga.create().copy(id = id, source = 1, url = "$id")
}
