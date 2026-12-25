package eu.kanade.tachiyomi.ui.setting.storage

import android.app.Application
import androidx.compose.runtime.Immutable
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.tachiyomi.data.download.DownloadCache
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.download.DownloadProvider
import eu.kanade.tachiyomi.data.download.DownloadSizeCalculator
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.source.local.isLocal
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.time.Duration.Companion.seconds

class TitleStorageScreenModel(
    private val mangaRepository: MangaRepository = Injekt.get(),
    private val getChaptersByMangaId: GetChaptersByMangaId = Injekt.get(),
    private val downloadManager: DownloadManager = Injekt.get(),
    private val downloadCache: DownloadCache = Injekt.get(),
    private val downloadProvider: DownloadProvider = Injekt.get(),
    private val sourceManager: SourceManager = Injekt.get(),
    private val privateLibrary: PrivateLibrary = Injekt.get(),
    private val sizeCalculator: DownloadSizeCalculator = DownloadSizeCalculator(Injekt.get<Application>()),
) : StateScreenModel<TitleStorageScreenModel.State>(State()) {

    init {
        screenModelScope.launchIO {
            combine(
                downloadCache.changes.debounce(1.seconds),
                privateLibrary.subscribeHiddenIds(),
            ) { _, hiddenIds -> hiddenIds }
                .collectLatest(::load)
        }
    }

    private suspend fun load(hiddenIds: Set<Long>) {
        // Right away, and not only once all the sizes are known
        mutableState.update { state -> state.copy(titles = state.titles.filterNot { it.manga.id in hiddenIds }) }
        downloadCache.isInitializing.first { !it }

        val mangas = mangaRepository.getAll()
            .filter { it.id !in hiddenIds && !it.isLocal() && downloadManager.getDownloadCount(it) > 0 }
        mutableState.update { it.copy(checkedCount = 0, totalCount = mangas.size) }

        val semaphore = Semaphore(PARALLEL_TITLES)
        val titles = coroutineScope {
            mangas.map { manga ->
                async {
                    semaphore.withPermit { getTitle(manga) }
                        .also { mutableState.update { it.copy(checkedCount = it.checkedCount + 1) } }
                }
            }
                .awaitAll()
        }
        mutableState.update { state ->
            state.copy(
                isLoading = false,
                titles = titles.sortedByDescending { it.size },
                selectedIds = state.selectedIds.intersect(titles.filter { it.canFreeUp }.map { it.manga.id }.toSet()),
            )
        }
    }

    private suspend fun getTitle(manga: Manga): Title {
        val source = sourceManager.getOrStub(manga.source)
        return Title(
            manga = manga,
            sourceName = source.toString(),
            size = downloadProvider.findMangaDirs(manga.ogTitle, source).sumOf { sizeCalculator.getSize(it) },
            downloadCount = downloadManager.getDownloadCount(manga),
            readCount = getReadDownloads(manga).size,
        )
    }

    /** Bookmarked chapters stay, like in the rest of the app. */
    private suspend fun getReadDownloads(manga: Manga): List<Chapter> {
        return getChaptersByMangaId.await(manga.id).filter {
            it.read && !it.bookmark &&
                downloadManager.isChapterDownloaded(it.name, it.scanlator, it.url, manga.ogTitle, manga.source)
        }
    }

    fun toggle(title: Title) {
        val id = title.manga.id
        mutableState.update {
            it.copy(selectedIds = if (id in it.selectedIds) it.selectedIds - id else it.selectedIds + id)
        }
    }

    /** The list is loaded again when the cache tells that the chapters are gone. */
    fun deleteRead() {
        val mangas = state.value.selectedTitles.map { it.manga }
        mutableState.update { it.copy(selectedIds = emptySet()) }
        screenModelScope.launchNonCancellable {
            mangas.forEach { manga ->
                downloadManager.deleteChapters(
                    chapters = getReadDownloads(manga),
                    manga = manga,
                    source = sourceManager.getOrStub(manga.source),
                    ignoreCategoryExclusion = true,
                )
            }
        }
    }

    @Immutable
    data class Title(
        val manga: Manga,
        val sourceName: String,
        val size: Long,
        val downloadCount: Int,
        val readCount: Int,
    ) {
        val canFreeUp = readCount > 0
    }

    @Immutable
    data class State(
        val isLoading: Boolean = true,
        val checkedCount: Int = 0,
        val totalCount: Int = 0,
        val titles: List<Title> = emptyList(),
        val selectedIds: Set<Long> = emptySet(),
    ) {
        val totalSize = titles.sumOf { it.size }
        val selectedTitles = titles.filter { it.manga.id in selectedIds }
        val selectedReadCount = selectedTitles.sumOf { it.readCount }
    }

    companion object {
        private const val PARALLEL_TITLES = 4
    }
}
