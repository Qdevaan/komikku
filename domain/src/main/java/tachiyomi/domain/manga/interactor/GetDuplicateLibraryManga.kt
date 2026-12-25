package tachiyomi.domain.manga.interactor

import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaWithChapterCount
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.privatelibrary.service.PrivateLibrary

class GetDuplicateLibraryManga(
    private val mangaRepository: MangaRepository,
    // KMK -->
    private val privateLibrary: PrivateLibrary,
    // KMK <--
) {

    suspend operator fun invoke(manga: Manga): List<MangaWithChapterCount> {
        // KMK -->
        val hiddenIds = privateLibrary.awaitHiddenIds()
        // KMK <--
        return mangaRepository.getDuplicateLibraryManga(manga.id, manga.title.lowercase())
            // KMK -->
            .filterNot { it.manga.id in hiddenIds }
        // KMK <--
    }
}
