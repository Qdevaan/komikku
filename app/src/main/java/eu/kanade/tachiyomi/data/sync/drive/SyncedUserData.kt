package eu.kanade.tachiyomi.data.sync.drive

import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.StringSetPreferenceValue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.privatelibrary.service.PrivateLibraryPreferences

/**
 * What the user made themselves and the app keeps in preferences, like ratings and marked pages. The rest of the sync
 * takes over a preference as a whole or not at all, which would lose the changes of one of the phones.
 */
class SyncedUserData(private val preferenceStore: PreferenceStore) {

    /**
     * Takes over the changes of the other phones on this one.
     *
     * @param remote All preferences that the other phones have synced.
     * @param onlyPrivate Takes care of the private entries only, which every phone has to know.
     * @return the preferences for the other phones to take over. Call [saveBase] with it once they can get it.
     */
    fun merge(remote: List<BackupPreference>, onlyPrivate: Boolean = false): List<BackupPreference> {
        val remoteValues = remote.associateBy { it.key }
        val items = if (onlyPrivate) emptyList() else Item.entries
        val merged = items.map { item ->
            val base = item.parse(getBase(item).get())
            val local = item.read()
            // A phone that doesn't sync settings has none, which doesn't mean that they were removed
            val other = remoteValues[item.key]?.let { item.parse(it) } ?: base
            val result = ThreeWayMerge.merge(base, local, other)
            if (result != local || result.keys.toList() != local.keys.toList()) item.write(result)
            item.toPreference(result)
        }
        return merged + mergePrivateEntries(remoteValues[PrivateLibraryPreferences.ENTRIES_PREF_KEY])
    }

    /** From now on these are what the phones have in common. */
    fun saveBase(preferences: List<BackupPreference>) {
        val values = preferences.associateBy { it.key }
        Item.entries.forEach { item ->
            values[item.key]?.let { item.parse(it) }?.let { getBase(item).set(item.format(it)) }
        }
    }

    /** They're never removed by a sync, since that could show something private in the main library. */
    private fun mergePrivateEntries(remote: BackupPreference?): BackupPreference {
        val key = PrivateLibraryPreferences.ENTRIES_PREF_KEY
        val preference = preferenceStore.getStringSet(key, emptySet())
        val local = preference.get()
        val merged = local + (remote?.value as? StringSetPreferenceValue)?.value.orEmpty()
        if (merged != local) preference.set(merged)
        return BackupPreference(key, StringSetPreferenceValue(merged))
    }

    private fun getBase(item: Item): Preference<String> {
        return preferenceStore.getString(Preference.appStateKey("sync_base_${item.key}"), "")
    }

    private fun Item.read(): Map<String, String> = when (kind) {
        Kind.SET -> preferenceStore.getStringSet(key, emptySet()).get().associateWith { "" }
        else -> parse(preferenceStore.getString(key, "").get())
    }

    private fun Item.write(values: Map<String, String>) {
        when (kind) {
            Kind.SET -> preferenceStore.getStringSet(key, emptySet()).set(values.keys)
            else -> preferenceStore.getString(key, "").set(format(values))
        }
    }

    private fun Item.parse(preference: BackupPreference): Map<String, String>? {
        return when (val value = preference.value) {
            is StringPreferenceValue -> parse(value.value)
            is StringSetPreferenceValue -> value.value.associateWith { "" }
            else -> null
        }
    }

    private fun Item.toPreference(values: Map<String, String>) = BackupPreference(
        key = key,
        value = if (kind == Kind.SET) StringSetPreferenceValue(values.keys) else StringPreferenceValue(format(values)),
    )

    private fun Item.parse(text: String): Map<String, String> = when {
        text.isEmpty() -> emptyMap()
        kind == Kind.JSON_OBJECT -> Json.parseToJsonElement(text).jsonObject.mapValues { it.value.toString() }
        kind == Kind.JSON_LIST -> Json.parseToJsonElement(text).jsonArray.associate { it.toString() to "" }
        else -> text.split("\n").filter { it.isNotEmpty() }.associateWith { "" }
    }

    private fun Item.format(values: Map<String, String>): String = when (kind) {
        Kind.JSON_OBJECT -> JsonObject(values.mapValues { Json.parseToJsonElement(it.value) }).toString()
        Kind.JSON_LIST -> JsonArray(values.keys.map { Json.parseToJsonElement(it) }).toString()
        Kind.LINES, Kind.SET -> values.keys.joinToString("\n")
    }

    private enum class Kind { JSON_OBJECT, JSON_LIST, LINES, SET }

    private enum class Item(val key: String, val kind: Kind) {
        RATINGS("title_ratings", Kind.JSON_OBJECT),
        PAGE_MARKS("page_marks", Kind.JSON_LIST),
        READ_NEXT("read_next_titles", Kind.LINES),
        ALERTS("new_chapters_alert_titles", Kind.SET),
    }
}
