package eu.kanade.tachiyomi.data.download

import eu.kanade.tachiyomi.source.online.HttpSource
import kotlinx.coroutines.flow.first
import tachiyomi.domain.chapter.interactor.GetChapter
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.rating.service.TitleRatings
import tachiyomi.domain.source.service.SourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.time.Duration.Companion.days

/**
 * Keeps the next chapters of what the user is reading on the phone, and removes them again once they're read. Only
 * touches the downloads that it made itself.
 */
class SmartDownloader(
    private val preferences: DownloadPreferences = Injekt.get(),
    private val downloadManager: DownloadManager = Injekt.get(),
    private val downloadCache: DownloadCache = Injekt.get(),
    private val getLibraryManga: GetLibraryManga = Injekt.get(),
    private val getManga: GetManga = Injekt.get(),
    private val getChapter: GetChapter = Injekt.get(),
    private val getHistory: GetHistory = Injekt.get(),
    private val getNextChapters: GetNextChapters = Injekt.get(),
    private val privateLibrary: PrivateLibrary = Injekt.get(),
    private val titleRatings: TitleRatings = Injekt.get(),
    private val sourceManager: SourceManager = Injekt.get(),
    private val now: () -> Long = System::currentTimeMillis,
) {

    /** @param removeRead Whether nothing is being read right now, so that chapters can be removed. */
    suspend fun update(removeRead: Boolean) {
        val amount = preferences.smartDownloads.get()
        if (amount <= 0) return
        sourceManager.isInitialized.first { it }
        downloadCache.isInitializing.first { !it }
        if (removeRead) removeRead()
        getTitlesInProgress().forEach { downloadNext(it, amount) }
    }

    private suspend fun removeRead() {
        val finished = mutableSetOf<String>()
        val readChapters = mutableListOf<Chapter>()
        preferences.smartDownloadedChapters.get().forEach { value ->
            val chapter = value.substringBefore(SEPARATOR).toLongOrNull()
                ?.let { getChapter.await(it) }
                // After the database was cleared, the id may belong to another one
                ?.takeIf { it.toValue() == value }
            when {
                chapter == null -> finished += value
                chapter.read -> readChapters += chapter
            }
        }
        readChapters.groupBy { it.mangaId }.forEach { (mangaId, chapters) ->
            // The user may go back to the last one
            val lastReadId = getLastReadChapterId(mangaId)
            val chaptersToRemove = chapters.filter { it.id != lastReadId }
            val manga = getManga.await(mangaId)
            if (manga != null) {
                val downloads = chaptersToRemove.filter { it.isDownloaded(manga) }
                if (downloads.isNotEmpty()) {
                    downloadManager.deleteChapters(downloads, manga, sourceManager.getOrStub(manga.source)).join()
                }
            }
            finished += chaptersToRemove.map { it.toValue() }
        }
        if (finished.isNotEmpty()) {
            preferences.smartDownloadedChapters.set(preferences.smartDownloadedChapters.get() - finished)
        }
    }

    private suspend fun getTitlesInProgress(): List<Manga> {
        val excludedIds = privateLibrary.awaitIds() + titleRatings.awaitDroppedIds()
        return getLibraryManga.await()
            .filter { it.lastRead > now() - IN_PROGRESS && it.unreadCount > 0 && it.manga.id !in excludedIds }
            .sortedByDescending { it.lastRead }
            .map { it.manga }
            .distinctBy { it.id }
            .take(MAX_TITLES)
    }

    private suspend fun downloadNext(title: Manga, amount: Int) {
        val lastReadId = getLastReadChapterId(title.id)
        val nextChapters = if (lastReadId == null) {
            getNextChapters.await(title.id)
        } else {
            getNextChapters.await(title.id, lastReadId)
        }
        // Chapters of merged titles belong to other titles
        nextChapters.take(amount).groupBy { it.mangaId }.forEach { (mangaId, chapters) ->
            val manga = if (mangaId == title.id) title else getManga.await(mangaId) ?: return@forEach
            if (sourceManager.get(manga.source) !is HttpSource) return@forEach
            val queuedIds = downloadManager.queueState.value.map { it.chapter.id }.toSet()
            val missingChapters = chapters.filter { it.id !in queuedIds && !it.isDownloaded(manga) }
            if (missingChapters.isEmpty()) return@forEach
            preferences.smartDownloadedChapters.set(
                preferences.smartDownloadedChapters.get() + missingChapters.map { it.toValue() },
            )
            downloadManager.downloadChapters(manga, missingChapters)
        }
    }

    private suspend fun getLastReadChapterId(mangaId: Long): Long? {
        return getHistory.await(mangaId).filter { it.readAt != null }.maxByOrNull { it.readAt!! }?.chapterId
    }

    private fun Chapter.isDownloaded(manga: Manga): Boolean {
        return downloadManager.isChapterDownloaded(name, scanlator, url, manga.ogTitle, manga.source)
    }

    private fun Chapter.toValue(): String = "$id$SEPARATOR$url"

    private companion object {
        const val SEPARATOR = '|'
        const val MAX_TITLES = 20
        val IN_PROGRESS = 14.days.inWholeMilliseconds
    }
}
