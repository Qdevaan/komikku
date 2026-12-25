package eu.kanade.domain.privatelibrary.model

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class UnsafeTitleTest {

    private fun isUnsafe(vararg tags: String, title: String = "Title", rating: SourceRating = SourceRating.MIXED) =
        isUnsafeTitle(title, tags.toList(), rating)

    @Test
    fun `Tags for 18+ content are unsafe on every source`() {
        val tags = listOf(
            "Adult", "Mature", "Smut", "Hentai", "Ecchi", "Erotica", "Pornographic", "R18", "R-18", "18+", "+18",
            "NSFW", "Sexual Violence", "Content rating: Suggestive", "adult themes",
            "big breasts", "Oral", "NTR",
        )
        tags.filterNot { isUnsafe("Action", it, rating = SourceRating.SAFE) } shouldBe emptyList()
    }

    @Test
    fun `Ordinary tags stay in main`() {
        val tags = listOf(
            "Action", "Martial Arts", "Murim", "Regression", "Fantasy", "Romance", "Premature Death", "Asexual",
            "Homosexual", "Non-Hentai", "2018", "Essex", "Analysis",
        )
        tags.filter { isUnsafe(it) } shouldBe emptyList()
    }

    @Test
    fun `Everything from an adult source is unsafe`() {
        isUnsafe("Action", rating = SourceRating.ADULT) shouldBe true
        isUnsafe(rating = SourceRating.ADULT) shouldBe true
    }

    @Test
    fun `Without tags, only sources that have no 18+ titles are trusted`() {
        isUnsafe(rating = SourceRating.MIXED) shouldBe true
        isUnsafe("", " ", rating = SourceRating.MIXED) shouldBe true
        isUnsafe(rating = SourceRating.SAFE) shouldBe false
    }

    @Test
    fun `Adult sites are told apart by name`() {
        listOf("HentaiFox", "Manhwa18", "NineHentai", "ToonXXX", "Ero Comics").filterNot(::isAdultSourceName) shouldBe
            emptyList()
        listOf("MangaDex", "Asura Scans", "Bato.to", "Comick", "Hero Scans", "Zero Scans", "Weeb Central", "Webtoons")
            .filter(::isAdultSourceName) shouldBe emptyList()
    }

    @Test
    fun `The title can give it away too`() {
        isUnsafe("Action", title = "Some Story [R18]") shouldBe true
        isUnsafe("Action", title = "Some Story (Uncensored)") shouldBe true
        isUnsafe("Action", title = "Level 180 Swordsman") shouldBe false
    }
}
