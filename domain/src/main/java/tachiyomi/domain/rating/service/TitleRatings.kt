package tachiyomi.domain.rating.service

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.serialization.json.Json
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.privatelibrary.model.PrivateEntry
import tachiyomi.domain.privatelibrary.model.toPrivateEntry
import tachiyomi.domain.rating.model.TitleRating

/** The user's own ratings. Identifies titles by source and url, so they survive a restored backup. */
class TitleRatings(
    preferenceStore: PreferenceStore,
    private val getManga: GetManga,
) {

    private val preference: Preference<Map<String, TitleRating>> = preferenceStore.getObjectFromString(
        key = "title_ratings",
        defaultValue = emptyMap(),
        serializer = { json.encodeToString(it) },
        deserializer = { json.decodeFromString(it) },
    )

    fun changes(): Flow<*> = preference.changes()

    fun get(manga: Manga): TitleRating = preference.get()[manga.toValue()] ?: TitleRating.NONE

    fun subscribe(manga: Manga): Flow<TitleRating> {
        val value = manga.toValue()
        return preference.changes().map { it[value] ?: TitleRating.NONE }.distinctUntilChanged()
    }

    @Synchronized
    fun set(manga: Manga, rating: TitleRating) {
        val ratings = preference.get()
        val value = manga.toValue()
        preference.set(if (rating == TitleRating.NONE) ratings - value else ratings + (value to rating))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun subscribeDroppedIds(): Flow<Set<Long>> {
        return preference.changes()
            .map { ratings -> ratings.filterValues { it.isDropped }.keys }
            .distinctUntilChanged()
            .mapLatest { values ->
                values.mapNotNullTo(HashSet()) { value ->
                    PrivateEntry.parse(value)?.let { getManga.await(it.url, it.source)?.id }
                }
            }
    }

    suspend fun awaitDroppedIds(): Set<Long> = subscribeDroppedIds().first()

    private fun Manga.toValue(): String = toPrivateEntry().serialize()

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
