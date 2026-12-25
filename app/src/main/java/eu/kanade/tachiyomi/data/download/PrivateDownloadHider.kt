package eu.kanade.tachiyomi.data.download

import eu.kanade.tachiyomi.core.security.SecurityPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.privatelibrary.service.PrivateLibraryPreferences
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Keeps the names and passwords of downloads in line with what is private. It only changes them while nothing private is
 * open, because the reader couldn't load the next pages of a chapter that has moved.
 */
class PrivateDownloadHider(
    private val privateLibrary: PrivateLibrary,
    private val preferences: PrivateLibraryPreferences,
    private val securityPreferences: SecurityPreferences,
    private val downloadManager: DownloadManager,
    private val downloadCache: DownloadCache,
    private val mangaRepository: MangaRepository,
) {
    private class Work(val idsToHide: Set<Long>, val idsToLock: Set<Long>)

    fun start(scope: CoroutineScope) {
        val canLock = combine(
            preferences.lockDownloads.changes(),
            securityPreferences.cbzPassword.changes(),
        ) { lockDownloads, password -> lockDownloads && password.isNotEmpty() }

        val work = combine(
            preferences.hideDownloads.changes(),
            canLock,
            privateLibrary.subscribeIds(),
            privateLibrary.subscribeIsAnythingOpen(),
            downloadCache.changes,
        ) { hideDownloads, lockDownloads, privateIds, isAnythingOpen, _ ->
            Work(
                idsToHide = if (hideDownloads) privateIds else emptySet(),
                idsToLock = if (lockDownloads) privateIds else emptySet(),
            )
                .takeIf { !isAnythingOpen }
        }

        scope.launch {
            // Null stops what is still running
            work.debounce { if (it == null) Duration.ZERO else 3.seconds }
                .collectLatest {
                    try {
                        if (it != null) withIOContext { update(it) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e) { "Failed to hide or lock downloads" }
                    }
                }
        }
    }

    private suspend fun update(work: Work) {
        if (work.idsToHide.isEmpty() && work.idsToLock.isEmpty() && !downloadCache.hasHiddenMangaDirs()) return
        val mangas = mangaRepository.getAll()
        mangas.forEach { manga ->
            val isHidden = manga.id in work.idsToHide
            if (downloadCache.hasMangaDir(manga, isHidden = !isHidden)) {
                downloadManager.setFolderHidden(manga, isHidden)
            }
        }
        mangas.filter { it.id in work.idsToLock }.forEach { downloadManager.lockChapters(it) }
    }
}
