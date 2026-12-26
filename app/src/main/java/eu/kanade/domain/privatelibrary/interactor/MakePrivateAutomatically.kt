package eu.kanade.domain.privatelibrary.interactor

import eu.kanade.domain.privatelibrary.model.SourceRating
import eu.kanade.domain.privatelibrary.model.hasAny
import eu.kanade.domain.privatelibrary.model.isAdultSourceName
import eu.kanade.domain.privatelibrary.model.isUnsafeTitle
import eu.kanade.tachiyomi.extension.ExtensionManager
import exh.source.eHentaiSourceIds
import exh.source.nHentaiSourceIds
import exh.util.isLewd
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.privatelibrary.service.PrivateLibraryLock
import tachiyomi.domain.privatelibrary.service.PrivateLibraryPreferences
import kotlin.time.Duration.Companion.seconds

/**
 * Makes entries private because they are or may be 18+, because the user chose their source, or because they're added
 * or read in private mode. This works without a password too: the private library asks for a new one then.
 *
 * @param fetchDetails Gets the tags of an entry from its source and saves them.
 */
class MakePrivateAutomatically(
    private val privateLibrary: PrivateLibrary,
    private val lock: PrivateLibraryLock,
    private val preferences: PrivateLibraryPreferences,
    private val extensionManager: ExtensionManager,
    private val mangaRepository: MangaRepository,
    private val fetchDetails: suspend (Manga) -> Unit,
) {

    /**
     * Call this before [manga] is added to the library or history by the user. It stays open until the next lock.
     *
     * @param parts The entries merged into [manga]. It becomes private if one of them has to be.
     */
    fun await(manga: Manga, parts: Collection<Manga> = emptyList()) {
        // Titles that are in the main library already stay there
        if (lock.isInPrivateMode() && !manga.favorite) {
            privateLibrary.add(listOf(manga))
        } else if (isUnsafe(manga) || parts.any { isUnsafe(it) }) {
            privateLibrary.addAutomatically(manga)
        }
    }

    suspend fun await(mangaId: Long) {
        // The tags don't matter in private mode
        await(if (lock.isInPrivateMode()) mangaRepository.getMangaById(mangaId) else getMangaWithTags(mangaId))
    }

    /** Like [await], but for entries that weren't added by hand, e.g. by a sync. Private mode doesn't apply to them. */
    suspend fun awaitRules(mangaIds: Collection<Long>) {
        mangaIds.forEach { awaitRules(getMangaWithTags(it)) }
    }

    fun awaitRules(manga: Manga) {
        if (isUnsafe(manga)) privateLibrary.addAutomatically(listOf(manga))
    }

    /**
     * Applies the rules to everything in the library and history, for what was there before and tags that changed.
     *
     * @return How many entries were made private.
     */
    suspend fun awaitExisting(): Int {
        awaitExtensions()
        val existing = mangaRepository.getFavorites() + mangaRepository.getReadMangaNotInLibrary()
        return privateLibrary.addAutomatically(filterUnsafe(existing))
    }

    /** Applies the rules to the entries of a backup, before they are restored. */
    suspend fun awaitBackup(mangas: Collection<Manga>) {
        awaitExtensions()
        privateLibrary.addAutomatically(filterUnsafe(mangas))
    }

    /** The ratings of the sources aren't known before this. */
    private suspend fun awaitExtensions() {
        withTimeoutOrNull(30.seconds) { extensionManager.isInitialized.first { it } }
    }

    /** Titles that are added from a list, without opening them, don't have any tags yet. */
    private suspend fun getMangaWithTags(mangaId: Long): Manga {
        val manga = mangaRepository.getMangaById(mangaId)
        if (!preferences.autoPrivateNsfw.get() || manga.genre.orEmpty().hasAny() || isUnsafeSource(manga)) return manga
        withTimeoutOrNull(20.seconds) { fetchDetails(manga) }
        return mangaRepository.getMangaById(mangaId)
    }

    private fun filterUnsafe(mangas: Collection<Manga>): List<Manga> {
        // Getting a rating searches all the extensions, so do it only once for each source
        val ratings = HashMap<Long, SourceRating>()
        return mangas.filter { manga -> isUnsafe(manga) { ratings.getOrPut(manga.source) { getRating(manga.source) } } }
    }

    private fun isUnsafe(manga: Manga, rating: () -> SourceRating = { getRating(manga.source) }): Boolean {
        if (manga.source.toString() in preferences.autoPrivateSources.get()) return true
        if (!preferences.autoPrivateNsfw.get()) return false
        // Includes the tags of the source, in case the user removed some
        val tags = manga.genre.orEmpty() + manga.ogGenre.orEmpty()
        return manga.isLewd() || isUnsafeTitle(manga.ogTitle, tags, rating())
    }

    private fun isUnsafeSource(manga: Manga) =
        manga.source.toString() in preferences.autoPrivateSources.get() || getRating(manga.source) == SourceRating.ADULT

    private fun getRating(sourceId: Long): SourceRating {
        if (sourceId in eHentaiSourceIds || sourceId in nHentaiSourceIds) return SourceRating.ADULT
        val extension = extensionManager.installedExtensionsFlow.value
            .find { extension -> extension.sources.any { it.id == sourceId } }
        return when {
            extension == null || !extension.isNsfw -> SourceRating.SAFE
            extension.isAdultOnly || isAdultSourceName(extension.name) ||
                extension.sources.any { it.id == sourceId && isAdultSourceName(it.name) } -> SourceRating.ADULT
            else -> SourceRating.MIXED
        }
    }
}
