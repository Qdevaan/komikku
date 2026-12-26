package eu.kanade.tachiyomi.data.suggestion

import eu.kanade.domain.manga.model.toSManga
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.source.online.HttpSource
import exh.source.MERGED_SOURCE_ID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import logcat.LogPriority
import mihon.domain.manga.model.toDomainManga
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.rating.service.TitleRatings
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.suggestion.interactor.GetSuggestions
import kotlin.time.Duration.Companion.days

/**
 * New titles that are like one that the user loved, a different one each day. They come from the website of that title,
 * which is only asked for what its own page shows. Private titles are never a reason, and never suggested.
 */
class RelatedSuggestions(
    preferenceStore: PreferenceStore,
    private val getSuggestions: GetSuggestions,
    private val getManga: GetManga,
    private val networkToLocalManga: NetworkToLocalManga,
    private val privateLibrary: PrivateLibrary,
    private val titleRatings: TitleRatings,
    private val sourceManager: SourceManager,
    private val sourcePreferences: SourcePreferences,
) {

    /** The ids are only valid on this phone, so it isn't in backups. */
    private val cache: Preference<Cache> = preferenceStore.getObjectFromString(
        key = Preference.appStateKey("related_suggestions"),
        defaultValue = Cache(),
        serializer = { Json.encodeToString(it) },
        deserializer = { Json.decodeFromString(it) },
    )

    suspend fun await(now: Long = System.currentTimeMillis()): Result? {
        if (!sourcePreferences.relatedMangas.get()) return null
        val day = now / 1.days.inWholeMilliseconds
        if (cache.get().day != day) load(day)?.let(cache::set)
        return cache.get().toResult()
    }

    private suspend fun Cache.toResult(): Result? {
        val hiddenIds = privateLibrary.awaitIds() + titleRatings.awaitDroppedIds()
        val likedTitle = getManga.await(likedId.takeIf { it !in hiddenIds } ?: return null) ?: return null
        val mangas = ids.filter { it !in hiddenIds && it != likedId }
            .mapNotNull { getManga.await(it) }
            .filterNot { it.favorite }
        return if (mangas.isEmpty()) null else Result(likedTitle, mangas)
    }

    /** Null if it should be tried again soon. */
    private suspend fun load(day: Long): Cache? {
        sourceManager.isInitialized.first { it }
        val favorites = getSuggestions.awaitFavorites()
            .filter { it.source != MERGED_SOURCE_ID && sourceManager.get(it.source) is HttpSource }
            .sortedBy { it.id }
        if (favorites.isEmpty()) return null

        // Another one if the website of the first has nothing
        val candidates = List(minOf(MAX_TRIES, favorites.size)) { favorites[((day + it) % favorites.size).toInt()] }
        var hasFailed = false
        for (likedTitle in candidates) {
            try {
                val ids = getRelated(likedTitle)
                if (ids.isNotEmpty()) return Cache(day, likedTitle.id, ids)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Extensions throw errors as well as exceptions
                logcat(LogPriority.ERROR, e) { "Couldn't get titles like one in the library" }
                hasFailed = true
            }
        }
        return if (hasFailed) null else Cache(day)
    }

    private suspend fun getRelated(manga: Manga): List<Long> {
        val source = sourceManager.get(manga.source) ?: return emptyList()
        if (source.disableRelatedMangas || !source.supportsRelatedMangas) return emptyList()
        val related = source.fetchRelatedMangaList(manga.toSManga())
            .map { it.toDomainManga(source.id) }
            .filter { it.url != manga.url }
            .distinctBy { it.url }
            .take(MAX_TITLES)
        return networkToLocalManga(related, updateInfo = false).map { it.id }
    }

    @Serializable
    private data class Cache(val day: Long = -1, val likedId: Long = -1, val ids: List<Long> = emptyList())

    data class Result(val likedTitle: Manga, val mangas: List<Manga>)

    private companion object {
        const val MAX_TITLES = 20
        const val MAX_TRIES = 3
    }
}
