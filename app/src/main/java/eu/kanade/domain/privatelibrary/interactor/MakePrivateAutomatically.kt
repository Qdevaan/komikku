package eu.kanade.domain.privatelibrary.interactor

import eu.kanade.tachiyomi.extension.ExtensionManager
import exh.source.eHentaiSourceIds
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.privatelibrary.service.PrivateLibraryLock
import tachiyomi.domain.privatelibrary.service.PrivateLibraryPreferences

/**
 * Makes entries private because of their source: 18+ ones or the ones chosen by the user.
 */
class MakePrivateAutomatically(
    private val privateLibrary: PrivateLibrary,
    private val lock: PrivateLibraryLock,
    private val preferences: PrivateLibraryPreferences,
    private val extensionManager: ExtensionManager,
    private val mangaRepository: MangaRepository,
) {

    /**
     * Call this before [manga] is added to the library or history.
     *
     * @param parts The entries merged into [manga]. It becomes private if one of them has to be.
     */
    fun await(manga: Manga, parts: Collection<Manga> = emptyList()) {
        val privateSourceIds = getPrivateSourceIds()
        if (manga.source in privateSourceIds || parts.any { it.source in privateSourceIds }) {
            privateLibrary.addAutomatically(manga)
        }
    }

    suspend fun await(mangaIds: Collection<Long>) {
        if (getPrivateSourceIds().isEmpty()) return
        mangaIds.forEach { await(mangaRepository.getMangaById(it)) }
    }

    /**
     * Applies the rules to what was added or read before they were turned on.
     *
     * @return How many entries were made private.
     */
    suspend fun awaitExisting(): Int {
        val privateSourceIds = getPrivateSourceIds()
        if (privateSourceIds.isEmpty()) return 0
        val existing = mangaRepository.getFavorites() + mangaRepository.getReadMangaNotInLibrary()
        return privateLibrary.addAutomatically(existing.filter { it.source in privateSourceIds })
    }

    private fun getPrivateSourceIds(): Set<Long> {
        // Without a password, anyone could open the private library
        if (!lock.hasPassword()) return emptySet()
        val chosenIds = preferences.autoPrivateSources.get().mapNotNull(String::toLongOrNull)
        val nsfwIds = if (preferences.autoPrivateNsfw.get()) {
            eHentaiSourceIds + extensionManager.installedExtensionsFlow.value
                .filter { it.isNsfw }
                .flatMap { extension -> extension.sources.map { it.id } }
        } else {
            emptySet()
        }
        return nsfwIds + chosenIds
    }
}
