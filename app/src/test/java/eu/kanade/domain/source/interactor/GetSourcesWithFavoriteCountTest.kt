package eu.kanade.domain.source.interactor

import eu.kanade.domain.source.service.SourcePreferences
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.source.model.Source
import tachiyomi.domain.source.repository.SourceRepository

class GetSourcesWithFavoriteCountTest {

    private val hiddenIds = MutableStateFlow(emptySet<Long>())
    private val sources = listOf(source(1L, "A") to 2L, source(2L, "B") to 1L)
    private val interactor = GetSourcesWithFavoriteCount(
        repository = mockk<SourceRepository> { every { getSourcesWithFavoriteCount() } returns flowOf(sources) },
        preferences = mockk<SourcePreferences> {
            every { migrationSortingDirection.changes() } returns flowOf(SetMigrateSorting.Direction.ASCENDING)
            every { migrationSortingMode.changes() } returns flowOf(SetMigrateSorting.Mode.ALPHABETICAL)
        },
        mangaRepository = mockk<MangaRepository> {
            coEvery { getFavorites() } returns listOf(manga(10, 1L), manga(11, 1L), manga(12, 2L))
        },
        privateLibrary = mockk<PrivateLibrary> { every { subscribeHiddenIds() } returns hiddenIds },
    )

    private fun source(id: Long, name: String) = Source(id, "en", name, supportsLatest = false, isStub = false)

    // Not marked as a favorite: that makes Manga read its custom info through Injekt, and only the ids matter here
    private fun manga(id: Long, source: Long) = Manga.create().copy(id = id, source = source)

    private suspend fun getCounts() = interactor.subscribe().first().map { (source, count) -> source.name to count }

    @Test
    fun `counts everything when nothing is hidden`() = runTest {
        getCounts() shouldBe listOf("A" to 2L, "B" to 1L)
    }

    @Test
    fun `leaves out hidden entries, and sources that only have those`() = runTest {
        hiddenIds.value = setOf(10, 12)

        getCounts() shouldBe listOf("A" to 1L)
    }
}
