package tachiyomi.domain.readnext.service

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.privatelibrary.model.PrivateEntry
import tachiyomi.domain.privatelibrary.model.toPrivateEntry
import tachiyomi.domain.privatelibrary.service.PrivateLibrary

/**
 * What the user wants to read after this, in order. Identifies titles by source and url, so the list survives a restored
 * backup. Private ones are taken off the list, as it's shown on Home and saved in backups.
 */
class ReadNextList(
    preferenceStore: PreferenceStore,
    private val getManga: GetManga,
    private val privateLibrary: PrivateLibrary,
) {

    private val preference: Preference<List<String>> = preferenceStore.getObjectFromString(
        key = "read_next_titles",
        defaultValue = emptyList(),
        serializer = { it.joinToString("\n") },
        deserializer = { it.split("\n").filter(String::isNotEmpty) },
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    fun subscribe(): Flow<List<Manga>> {
        return combine(preference.changes(), privateLibrary.subscribeIds(), ::Pair)
            .mapLatest { (values, privateIds) ->
                val mangas = values.mapNotNull { value ->
                    PrivateEntry.parse(value)?.let { getManga.await(it.url, it.source) }
                }
                val (privateMangas, otherMangas) = mangas.partition { it.id in privateIds }
                privateMangas.forEach(::remove)
                otherMangas
            }
            .distinctUntilChanged()
    }

    fun subscribeContains(manga: Manga): Flow<Boolean> {
        val value = manga.toValue()
        return preference.changes().map { value in it }.distinctUntilChanged()
    }

    @Synchronized
    fun add(manga: Manga) {
        if (!privateLibrary.isPrivateOrUnknown(manga.id)) preference.set((preference.get() + manga.toValue()).distinct())
    }

    @Synchronized
    fun remove(manga: Manga) = preference.set(preference.get() - manga.toValue())

    /** Titles that aren't in [mangas] stay at the end, such as those that a restore hasn't reached yet. */
    @Synchronized
    fun setOrder(mangas: List<Manga>) {
        val current = preference.get()
        val sorted = mangas.map { it.toValue() }.filter { it in current }
        preference.set(sorted + (current - sorted.toSet()))
    }

    private fun Manga.toValue(): String = toPrivateEntry().serialize()
}
