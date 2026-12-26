package tachiyomi.domain.history.interactor

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapLatest
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.repository.HistoryRepository
import tachiyomi.domain.manga.interactor.GetCustomMangaInfo
import tachiyomi.domain.manga.model.MangaCover
import tachiyomi.domain.privatelibrary.service.PrivateLibrary

/** Finds what the user was reading, with the chapter to go on with. Never includes private entries. */
class GetContinueReading(
    private val repository: HistoryRepository,
    private val getNextChapters: GetNextChapters,
    private val getCustomMangaInfo: GetCustomMangaInfo,
    private val privateLibrary: PrivateLibrary,
) {

    @OptIn(ExperimentalCoroutinesApi::class)
    fun subscribe(limit: Int): Flow<List<Item>> {
        return privateLibrary.subscribeIds()
            .flatMapLatest { privateIds ->
                // The private ones are left out afterwards, so get that many more
                repository.subscribeRecentlyRead(limit.toLong() + privateIds.size)
                    .distinctUntilChanged()
                    .mapLatest { entries ->
                        entries.filter { it.mangaId !in privateIds }
                            .take(limit)
                            .mapNotNull { entry ->
                                val chapters = getNextChapters.await(entry.mangaId, entry.chapterId, onlyUnread = false)
                                Item(
                                    mangaId = entry.mangaId,
                                    title = getCustomMangaInfo.get(entry.mangaId)?.title ?: entry.title,
                                    coverData = entry.coverData,
                                    chapter = chapters.firstOrNull() ?: return@mapNotNull null,
                                    chaptersLeft = chapters.size,
                                )
                            }
                    }
            }
            .distinctUntilChanged()
    }

    /**
     * @property chapter The last one that was read if it isn't finished, or else the next one.
     * @property chaptersLeft Includes [chapter].
     */
    data class Item(
        val mangaId: Long,
        val title: String,
        val coverData: MangaCover,
        val chapter: Chapter,
        val chaptersLeft: Int,
    )
}
