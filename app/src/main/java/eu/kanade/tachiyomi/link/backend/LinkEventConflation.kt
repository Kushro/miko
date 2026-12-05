// MIKO --> Link improvements: at most one change event per title per window.
package eu.kanade.tachiyomi.link.backend

import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import tachiyomi.link.api.LinkEvent

/**
 * Gathers `library.changed` and `manga.changed` for [windowMs] after the first one and then sends
 * one batch: a single `library.changed` with every id whose library row changed (or an empty list,
 * "everything", when any event asked for that or when the ids pass [maxIds]), then one
 * `manga.changed` for each title that is **not** in that list. A title therefore appears in at most
 * one event per window: the web refreshes an open title when its id is in `library.changed` (or the
 * list is empty) as well as on `manga.changed`. Every other event passes through at once.
 */
fun Flow<LinkEvent>.conflateChanges(windowMs: Long = 300L, maxIds: Int = 500): Flow<LinkEvent> = channelFlow {
    val mutex = Mutex()
    val libraryIds = LinkedHashSet<Long>()
    var libraryEverything = false
    var libraryPending = false
    val mangaIds = LinkedHashSet<Long>()
    var flushJob: Job? = null

    suspend fun flush() {
        val batch = mutex.withLock {
            val library = when {
                !libraryPending -> null
                libraryEverything || libraryIds.size > maxIds -> emptyList<Long>()
                else -> libraryIds.toList()
            }
            val manga = mangaIds.filterNot { library != null && (library.isEmpty() || it in libraryIds) }
            libraryIds.clear()
            mangaIds.clear()
            libraryEverything = false
            libraryPending = false
            flushJob = null
            library to manga
        }
        batch.first?.let { send(LinkEvent.LibraryChanged(it)) }
        batch.second.forEach { send(LinkEvent.MangaChanged(it)) }
    }

    collect { event ->
        when (event) {
            is LinkEvent.LibraryChanged, is LinkEvent.MangaChanged -> mutex.withLock {
                if (event is LinkEvent.LibraryChanged) {
                    libraryPending = true
                    if (event.mangaIds.isEmpty()) libraryEverything = true else libraryIds += event.mangaIds
                } else if (event is LinkEvent.MangaChanged) {
                    mangaIds += event.mangaId
                }
                if (flushJob == null) {
                    flushJob = launch {
                        delay(windowMs)
                        flush()
                    }
                }
                Unit
            }
            else -> send(event)
        }
    }
    // Upstream finished: send what is still gathered now; a pending timer then finds nothing left.
    flush()
}
// MIKO <--
