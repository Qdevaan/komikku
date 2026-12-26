package eu.kanade.tachiyomi.ui.browse.source.globalsearch

import eu.kanade.tachiyomi.source.Source
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga

class SearchGroupsTest {

    private val first = source(1)
    private val second = source(2)

    @Test
    fun `the same title of several sources becomes one result`() {
        val groups = groupSearchResults(
            "one piece",
            mapOf(
                first to success(manga("One Piece")),
                second to success(manga("ONE-PIECE (Official)"), manga("One Piece Party")),
            ),
        )

        groups.map { it.first.title } shouldContainExactly listOf("One Piece", "One Piece Party")
        groups.map { it.sourceCount } shouldContainExactly listOf(2, 1)
    }

    @Test
    fun `better matches come first and other titles last`() {
        val groups = groupSearchResults(
            "slime",
            mapOf(
                first to success(manga("Tensura"), manga("Reincarnated as a Slime"), manga("Slime Life"), manga("Slime")),
            ),
        )

        groups.map { it.first.title } shouldContainExactly
            listOf("Slime", "Slime Life", "Reincarnated as a Slime", "Tensura")
    }

    @Test
    fun `a title of the library is the first of its group`() {
        val groups = groupSearchResults(
            "slime",
            mapOf(first to success(manga("Slime")), second to success(manga("Slime", isFavorite = true))),
        )

        groups.single().results.map { it.source } shouldContainExactly listOf(second, first)
    }

    @Test
    fun `sources without results are left out`() {
        groupSearchResults(
            "slime",
            mapOf(first to SearchItemResult.Loading, second to SearchItemResult.Error(Exception())),
        )
            .shouldBeEmpty()
    }

    @Test
    fun `the library is searched by title, words in any order and author`() {
        val library = LibrarySearch(
            listOf(
                manga("Pokémon Adventures"),
                manga("The Beginning After the End"),
                manga("Uzumaki", author = "Junji Ito"),
            ),
        )

        library.find("pokemon", 10).map { it.title } shouldContainExactly listOf("Pokémon Adventures")
        library.find("end beginning", 10).map { it.title } shouldContainExactly listOf("The Beginning After the End")
        library.find("junji", 10).map { it.title } shouldContainExactly listOf("Uzumaki")
        library.find("naruto", 10).shouldBeEmpty()
        library.find("?", 10).shouldBeEmpty()
    }

    @Test
    fun `the library search keeps to its limit`() {
        LibrarySearch(List(5) { manga("Slime $it") }).find("slime", 3).size shouldBe 3
    }

    private fun success(vararg mangas: Manga) = SearchItemResult.Success(mangas.toList())

    private fun source(id: Long): Source = mockk { every { this@mockk.id } returns id }

    private fun manga(title: String, author: String? = null, isFavorite: Boolean = false): Manga = mockk {
        every { this@mockk.title } returns title
        every { ogTitle } returns title
        every { this@mockk.author } returns author
        every { artist } returns null
        every { favorite } returns isFavorite
    }
}
