package eu.kanade.tachiyomi.data.download

import android.os.Environment
import eu.kanade.tachiyomi.util.storage.DiskUtil
import kotlinx.coroutines.flow.first
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.source.local.isLocal
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.time.Duration.Companion.days

/**
 * Removes downloads of read chapters while there is too little free space, as far as the user allows it. Titles that
 * weren't opened for the longest time go first.
 *
 * @param getFreeSpace In bytes, or negative if it isn't known.
 */
class LowStorageCleaner(
    private val preferences: DownloadPreferences = Injekt.get(),
    private val downloadManager: DownloadManager = Injekt.get(),
    private val downloadCache: DownloadCache = Injekt.get(),
    private val getLibraryManga: GetLibraryManga = Injekt.get(),
    private val getChaptersByMangaId: GetChaptersByMangaId = Injekt.get(),
    private val sourceManager: SourceManager = Injekt.get(),
    private val getFreeSpace: () -> Long = { getFreeSpaceOfDownloads(Injekt.get()) },
    private val now: () -> Long = System::currentTimeMillis,
) {

    /** @return What was removed, or null if there was nothing to do. */
    suspend fun clean(): Result? {
        val neededSpace = preferences.lowStorageCleanup.get() * GIGABYTE
        val freeSpace = getFreeSpace()
        if (neededSpace <= 0 || freeSpace < 0 || freeSpace >= neededSpace) return null

        downloadCache.isInitializing.first { !it }
        val excludedCategories = preferences.removeExcludeCategories.get().mapNotNull(String::toLongOrNull).toSet()
        val queuedIds = downloadManager.queueState.value.map { it.manga.id }.toSet()
        val mangas = getLibraryManga.await()
            .filter { item ->
                item.hasStarted &&
                    // Someone may still be reading it
                    item.lastRead < now() - RECENT &&
                    item.manga.id !in queuedIds &&
                    // Those without a category are in the default one
                    item.categories.ifEmpty { listOf(0L) }.none { it in excludedCategories }
            }
            .sortedBy { it.lastRead }
            .map { it.manga }
            .distinctBy { it.id }

        var removedCount = 0
        for (manga in mangas) {
            if (manga.isLocal() || downloadManager.getDownloadCount(manga) == 0) continue
            val chapters = getReadDownloads(manga)
            if (chapters.isEmpty()) continue
            downloadManager.deleteChapters(chapters, manga, sourceManager.getOrStub(manga.source)).join()
            removedCount += chapters.size
            if (getFreeSpace() >= neededSpace) break
        }
        if (removedCount == 0) return null
        return Result(chapters = removedCount, freedSpace = (getFreeSpace() - freeSpace).coerceAtLeast(0))
    }

    private suspend fun getReadDownloads(manga: Manga): List<Chapter> {
        return getChaptersByMangaId.await(manga.id).filter {
            it.read && !it.bookmark &&
                downloadManager.isChapterDownloaded(it.name, it.scanlator, it.url, manga.ogTitle, manga.source)
        }
    }

    /** @property freedSpace In bytes. */
    data class Result(val chapters: Int, val freedSpace: Long)

    companion object {
        private const val GIGABYTE = 1L shl 30
        private val RECENT = 1.days.inWholeMilliseconds

        private fun getFreeSpaceOfDownloads(storageManager: StorageManager): Long {
            val directory = storageManager.getDownloadsDirectory() ?: return -1
            val freeSpace = DiskUtil.getAvailableStorageSpace(directory)
            if (freeSpace >= 0) return freeSpace
            // A folder that was picked has no path. Only the ones on the phone itself can be told from the address.
            val isOnPhone = directory.uri.path.orEmpty().contains("primary:")
            return if (isOnPhone) DiskUtil.getAvailableStorageSpace(Environment.getExternalStorageDirectory()) else -1
        }
    }
}
