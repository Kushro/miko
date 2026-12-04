package eu.kanade.presentation.reader.settings

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

/**
 * MIKO — a test store backed by one map, so a value written through one `Preference` is read back
 * through the next `getX(key)` (the shared `InMemoryPreferenceStore` hands out a fresh, unset
 * preference on every call and has no string sets). Every value type is supported.
 */
class MapPreferenceStore : PreferenceStore {

    private val values = MutableStateFlow<Map<String, Any?>>(emptyMap())

    private fun <T> preference(key: String, defaultValue: T): Preference<T> = object : Preference<T> {
        override fun key(): String = key

        @Suppress("UNCHECKED_CAST")
        override fun get(): T = if (key in values.value) values.value[key] as T else defaultValue

        override fun set(value: T) {
            values.value = values.value + (key to value)
        }

        override fun isSet(): Boolean = key in values.value

        override fun delete() {
            values.value = values.value - key
        }

        override fun defaultValue(): T = defaultValue

        override fun changes(): Flow<T> = values.map { get() }

        override fun stateIn(scope: CoroutineScope): StateFlow<T> = MutableStateFlow(get())
    }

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
    ): Preference<T> = preference(key, defaultValue)

    override fun <T> getObjectFromInt(
        key: String,
        defaultValue: T,
        serializer: (T) -> Int,
        deserializer: (Int) -> T,
    ): Preference<T> = preference(key, defaultValue)

    override fun getAll(): Map<String, *> = values.value
}
