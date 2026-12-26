package eu.kanade.tachiyomi.data.sync.drive

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

/** Keeps its values in memory, saved the same way as on a phone. */
class MapPreferenceStore : PreferenceStore {
    private val values = MutableStateFlow<Map<String, Any?>>(emptyMap())

    override fun getString(key: String, defaultValue: String) = preference(key, defaultValue)
    override fun getLong(key: String, defaultValue: Long) = preference(key, defaultValue)
    override fun getInt(key: String, defaultValue: Int) = preference(key, defaultValue)
    override fun getFloat(key: String, defaultValue: Float) = preference(key, defaultValue)
    override fun getBoolean(key: String, defaultValue: Boolean) = preference(key, defaultValue)
    override fun getStringSet(key: String, defaultValue: Set<String>) = preference(key, defaultValue)

    @Suppress("UNCHECKED_CAST")
    override fun <T> getObjectFromString(
        key: String,
        defaultValue: T,
        serializer: (T) -> String,
        deserializer: (String) -> T,
    ) = preference(key, defaultValue, write = { serializer(it) }, read = { deserializer(it as String) })

    @Suppress("UNCHECKED_CAST")
    override fun <T> getObjectFromInt(
        key: String,
        defaultValue: T,
        serializer: (T) -> Int,
        deserializer: (Int) -> T,
    ) = preference(key, defaultValue, write = { serializer(it) }, read = { deserializer(it as Int) })

    override fun getAll(): Map<String, *> = values.value

    @Suppress("UNCHECKED_CAST")
    private fun <T> preference(
        key: String,
        default: T,
        write: (T) -> Any? = { it },
        read: (Any?) -> T = { it as T },
    ): Preference<T> = object : Preference<T> {
        override fun key() = key

        override fun get(): T = if (isSet()) read(values.value[key]) else default

        override fun set(value: T) {
            values.value += key to write(value)
        }

        override fun isSet() = key in values.value

        override fun delete() {
            values.value -= key
        }

        override fun defaultValue() = default

        override fun changes(): Flow<T> = values.map { get() }

        override fun stateIn(scope: CoroutineScope): StateFlow<T> {
            return changes().stateIn(scope, SharingStarted.Eagerly, get())
        }
    }
}
