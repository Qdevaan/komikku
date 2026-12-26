package tachiyomi.domain.pagemark.service

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest
import kotlinx.serialization.json.Json
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.chapter.interactor.GetChapterByUrlAndMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.pagemark.model.PageMark
import tachiyomi.domain.privatelibrary.service.PrivateLibrary

/** The pages that the user marked while reading, with their notes. */
class PageMarks(
    preferenceStore: PreferenceStore,
    private val getManga: GetManga,
    private val getChapter: GetChapterByUrlAndMangaId,
    private val privateLibrary: PrivateLibrary,
) {

    private val preference: Preference<List<PageMark>> = preferenceStore.getObjectFromString(
        key = "page_marks",
        defaultValue = emptyList(),
        serializer = { json.encodeToString(it) },
        deserializer = { json.decodeFromString(it) },
    )

    /**
     * The marks sorted by title, the one with the newest mark first, and then by page. Leaves out private titles while
     * they're locked, and what a restore hasn't reached yet.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun subscribe(): Flow<List<Group>> {
        return combine(preference.changes(), privateLibrary.subscribeHiddenIds(), ::Pair)
            .mapLatest { (marks, hiddenIds) ->
                marks.groupBy { it.title }
                    .mapNotNull { (title, marksOfTitle) ->
                        val manga = getManga.await(title.url, title.source)?.takeIf { it.id !in hiddenIds }
                            ?: return@mapNotNull null
                        val items = getItems(manga, marksOfTitle)
                        if (items.isEmpty()) null else Group(manga, items)
                    }
                    .sortedByDescending { group -> group.items.maxOf { it.mark.createdAt } }
            }
            .distinctUntilChanged()
    }

    private suspend fun getItems(manga: Manga, marks: List<PageMark>): List<Item> {
        return marks.groupBy { it.chapter }
            .flatMap { (place, marksOfChapter) ->
                val owner = if (place.owner == marks.first().title) {
                    manga
                } else {
                    getManga.await(place.owner.url, place.owner.source)
                }
                val chapter = owner?.let { getChapter.await(place.url, it.id) } ?: return@flatMap emptyList()
                marksOfChapter.map { Item(it, chapter) }
            }
            .sortedWith(compareBy({ it.chapter.chapterNumber }, { it.chapter.id }, { it.mark.page }))
    }

    /** The mark at the same place as [mark], if there is one. */
    fun find(mark: PageMark): PageMark? = preference.get().find { it.isSamePlace(mark) }

    /** Takes the place of the mark that is there already. */
    @Synchronized
    fun set(mark: PageMark) = preference.set(preference.get().filterNot { it.isSamePlace(mark) } + mark)

    @Synchronized
    fun remove(mark: PageMark) = preference.set(preference.get().filterNot { it.isSamePlace(mark) })

    data class Group(val manga: Manga, val items: List<Item>)

    data class Item(val mark: PageMark, val chapter: Chapter)

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
