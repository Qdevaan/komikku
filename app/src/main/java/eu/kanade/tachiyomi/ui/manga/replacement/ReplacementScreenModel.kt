package eu.kanade.tachiyomi.ui.manga.replacement

import androidx.compose.runtime.Immutable
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.isLocalOrStub
import exh.source.MERGED_SOURCE_ID
import kotlinx.coroutines.flow.update
import mihon.domain.manga.model.toDomainManga
import mihon.domain.source.interactor.UpdateMangaFromRemote
import tachiyomi.core.common.util.QuerySanitizer.sanitize
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.manga.interactor.GetFavorites
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

internal class ReplacementScreenModel(
    private val mangaId: Long,
    private val getManga: GetManga = Injekt.get(),
    private val getFavorites: GetFavorites = Injekt.get(),
    private val getChapters: GetChaptersByMangaId = Injekt.get(),
    private val networkToLocalManga: NetworkToLocalManga = Injekt.get(),
    private val updateMangaFromRemote: UpdateMangaFromRemote = Injekt.get(),
    private val sourceManager: SourceManager = Injekt.get(),
    private val sourcePreferences: SourcePreferences = Injekt.get(),
) : StateScreenModel<ReplacementScreenModel.State>(State()) {

    private val finder = ReplacementFinder<Source, Manga>(
        titleOf = { it.title },
        search = { source, query ->
            val mangas = source.getSearchManga(1, query.sanitize(), source.getFilterList()).mangas
                .map { it.toDomainManga(source.id) }
                .distinctBy { it.url }
            networkToLocalManga(mangas)
        },
        countChapters = { manga ->
            updateMangaFromRemote(manga, fetchChapters = true).getOrThrow()
            val chapters = getChapters.await(manga.id)
            ReplacementFinder.Chapters(
                count = chapters.size,
                latest = chapters.maxOfOrNull { it.chapterNumber }?.takeIf { it >= 0 },
            )
        },
    )

    init {
        screenModelScope.launchIO {
            val manga = getManga.await(mangaId) ?: return@launchIO
            val lastRead = getChapters.await(mangaId)
                .filter { it.read && it.isRecognizedNumber }
                .maxOfOrNull { it.chapterNumber }
            val sources = getSources(manga)
            mutableState.update { it.copy(manga = manga, lastRead = lastRead, total = sources.size) }
            finder.find(listOf(manga.title, manga.ogTitle).distinct(), sources) { replacement ->
                mutableState.update {
                    it.copy(
                        searched = it.searched + 1,
                        replacements = (it.replacements + listOfNotNull(replacement)).sortedForReader(lastRead),
                    )
                }
            }
            mutableState.update { it.copy(isFinished = true) }
        }
    }

    /** Pinned ones and those with the most titles of the library first. */
    private suspend fun getSources(manga: Manga): List<Source> {
        val enabledLanguages = sourcePreferences.enabledLanguages.get()
        val disabledIds = sourcePreferences.disabledSources.get()
        val pinnedIds = sourcePreferences.pinnedSources.get()
        val libraryCounts = getFavorites.await().groupingBy { it.source }.eachCount()
        val currentLanguage = sourceManager.getOrStub(manga.source).lang
        return sourceManager.getVisibleSources()
            .filter { it.id != manga.source && it.id != MERGED_SOURCE_ID && !it.isLocalOrStub() }
            .filter { it.lang in enabledLanguages && "${it.id}" !in disabledIds }
            // Chapters in another language wouldn't be a replacement
            .filter { currentLanguage.isEmpty() || it.lang == currentLanguage || it.lang == ALL_LANGUAGES }
            .sortedWith(compareBy({ "${it.id}" !in pinnedIds }, { -(libraryCounts[it.id] ?: 0) }, { it.name }))
            .take(MAX_SOURCES)
    }

    fun select(replacement: Replacement<Source, Manga>?) {
        mutableState.update { it.copy(selected = replacement) }
    }

    @Immutable
    data class State(
        val manga: Manga? = null,
        /** The number of the last chapter that was read. */
        val lastRead: Double? = null,
        val replacements: List<Replacement<Source, Manga>> = emptyList(),
        val searched: Int = 0,
        val total: Int = 0,
        val isFinished: Boolean = false,
        val selected: Replacement<Source, Manga>? = null,
    )

    private companion object {
        const val MAX_SOURCES = 60
        const val ALL_LANGUAGES = "all"
    }
}
