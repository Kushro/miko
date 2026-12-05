// MIKO --> Link improvements: a short-lived cache of first search pages.
package eu.kanade.tachiyomi.link.backend

import tachiyomi.domain.manga.model.Manga
import java.util.concurrent.ConcurrentHashMap

/**
 * The network part of a search page, before the hits are stored: repeating a query, or coming back
 * to Explore, answers from memory instead of asking the source again. Entries live [ttlMs]; the
 * oldest go first past [maxEntries]. Only successful pages are kept.
 */
class LinkSearchCache(
    private val ttlMs: Long = DEFAULT_TTL_MS,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    /** The source's page as it came from the network (domain manga not stored yet). */
    data class Page(val manga: List<Manga>, val hasNextPage: Boolean)

    private data class Key(val sourceId: Long, val query: String, val page: Int)

    private class Entry(val page: Page, val storedAt: Long)

    private val entries = LinkedHashMap<Key, Entry>()

    @Synchronized
    fun get(sourceId: Long, query: String, page: Int): Page? {
        val key = Key(sourceId, normalize(query), page)
        val entry = entries[key] ?: return null
        if (clock() - entry.storedAt >= ttlMs) {
            entries.remove(key)
            return null
        }
        return entry.page
    }

    @Synchronized
    fun put(sourceId: Long, query: String, page: Int, value: Page) {
        val key = Key(sourceId, normalize(query), page)
        entries.remove(key)
        entries[key] = Entry(value, clock())
        val now = clock()
        entries.entries.removeAll { now - it.value.storedAt >= ttlMs }
        while (entries.size > maxEntries) entries.remove(entries.keys.first())
    }

    @Synchronized
    fun clear() = entries.clear()

    private fun normalize(query: String) = query.trim().lowercase()

    companion object {
        const val DEFAULT_TTL_MS = 2 * 60 * 1000L
        const val DEFAULT_MAX_ENTRIES = 400
    }
}
// MIKO <--

// MIKO --> Link improvements
/** Remembers one computed value per key for [ttlMs] (e.g. a duplicate scan shared by check and add). */
class TtlMemo<K : Any, V>(
    private val ttlMs: Long,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val entries = ConcurrentHashMap<K, Pair<Long, V>>()

    suspend fun getOrCompute(key: K, compute: suspend () -> V): V {
        val now = clock()
        entries[key]?.let { (storedAt, value) -> if (now - storedAt < ttlMs) return value }
        entries.entries.removeAll { now - it.value.first >= ttlMs }
        return compute().also { entries[key] = now to it }
    }

    fun remove(key: K) {
        entries.remove(key)
    }
}
// MIKO <--
