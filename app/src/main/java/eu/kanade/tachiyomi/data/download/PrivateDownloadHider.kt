package eu.kanade.tachiyomi.data.download

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import logcat.LogPriority
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.privatelibrary.service.PrivateLibraryPreferences
import kotlin.time.Duration.Companion.seconds

/**
 * Keeps the names of the download folders in line with what is private. It only renames them while nothing private is
 * open, because the reader couldn't load the next pages of a folder that has moved.
 */
class PrivateDownloadHider(
    private val privateLibrary: PrivateLibrary,
    private val preferences: PrivateLibraryPreferences,
    private val downloadManager: DownloadManager,
    private val downloadCache: DownloadCache,
    private val mangaRepository: MangaRepository,
) {

    fun start(scope: CoroutineScope) {
        combine(
            preferences.hideDownloads.changes(),
            privateLibrary.subscribeIds(),
            privateLibrary.subscribeIsAnythingOpen(),
            downloadCache.changes,
        ) { hideDownloads, privateIds, isAnythingOpen, _ ->
            (if (hideDownloads) privateIds else emptySet()).takeIf { !isAnythingOpen }
        }
            .debounce(3.seconds)
            .filterNotNull()
            .onEach { idsToHide ->
                try {
                    withIOContext { update(idsToHide) }
                } catch (e: Exception) {
                    logcat(LogPriority.ERROR, e) { "Failed to rename download folders" }
                }
            }
            .launchIn(scope)
    }

    private suspend fun update(idsToHide: Set<Long>) {
        if (idsToHide.isEmpty() && !downloadCache.hasHiddenMangaDirs()) return
        mangaRepository.getAll().forEach { manga ->
            val isHidden = manga.id in idsToHide
            if (downloadCache.hasMangaDir(manga, isHidden = !isHidden)) {
                downloadManager.setFolderHidden(manga, isHidden)
            }
        }
    }
}
