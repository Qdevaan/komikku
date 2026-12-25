package tachiyomi.domain.privatelibrary

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

/** [tachiyomi.core.common.preference.InMemoryPreferenceStore] has no string sets and doesn't keep values. */
class FakePreferenceStore : PreferenceStore {
    private val values = MutableStateFlow<Map<String, Any?>>(emptyMap())

    override fun getString(key: String, defaultValue: String) = preference(key, defaultValue)
    override fun getLong(key: String, defaultValue: Long) = preference(key, defaultValue)
    override fun getInt(key: String, defaultValue: Int) = preference(key, defaultValue)
    override fun getFloat(key: String, defaultValue: Float) = preference(key, defaultValue)
    override fun getBoolean(key: String, defaultValue: Boolean) = preference(key, defaultValue)
    override fun getStringSet(key: String, defaultValue: Set<String>) = preference(key, defaultValue)

    override fun <T> getObjectFromString(
        key: String,
        defaultValue: T,
        serializer: (T) -> String,
        deserializer: (String) -> T,
    ) = preference(key, defaultValue)

    override fun <T> getObjectFromInt(
        key: String,
        defaultValue: T,
        serializer: (T) -> Int,
        deserializer: (Int) -> T,
    ) = preference(key, defaultValue)

    override fun getAll(): Map<String, *> = values.value

    private fun <T> preference(key: String, default: T): Preference<T> = object : Preference<T> {
        override fun key() = key

        @Suppress("UNCHECKED_CAST")
        override fun get(): T = if (isSet()) values.value[key] as T else default

        override fun set(value: T) {
            values.value += key to value
        }

        override fun isSet() = key in values.value

        override fun delete() {
            values.value -= key
        }

        override fun defaultValue() = default

        override fun changes(): Flow<T> = values.map { get() }.distinctUntilChanged()

        override fun stateIn(scope: CoroutineScope): StateFlow<T> {
            return changes().stateIn(scope, SharingStarted.Eagerly, get())
        }
    }
}
