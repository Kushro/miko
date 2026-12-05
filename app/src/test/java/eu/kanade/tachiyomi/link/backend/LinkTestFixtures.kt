// MIKO --> Link: builders shared by the backend tests.
package eu.kanade.tachiyomi.link.backend

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.Manga

// `favorite = false` on purpose: a favourite Manga resolves its custom info through Injekt.
internal fun testManga(id: Long, title: String = "Title $id", dateAdded: Long = 0L, lastUpdate: Long = 0L) =
    Manga.create().copy(id = id, ogTitle = title, source = 1L, dateAdded = dateAdded, lastUpdate = lastUpdate)

internal fun testLibraryManga(
    id: Long,
    categories: List<Long> = listOf(0L),
    title: String = "Title $id",
    total: Long = 10,
    read: Long = 0,
    lastRead: Long = 0,
    dateAdded: Long = 0,
) = LibraryManga(
    manga = testManga(id, title, dateAdded = dateAdded),
    categories = categories,
    totalChapters = total,
    readCount = read,
    bookmarkCount = 0,
    bookmarkReadCount = 0,
    chapterFlags = 0,
    latestUpload = 0,
    chapterFetchedAt = 0,
    lastRead = lastRead,
)

internal fun testCategory(id: Long, hidden: Boolean = false, order: Long = id) =
    Category(id = id, name = "Category $id", order = order, flags = 0, hidden = hidden)

internal fun testChapter(
    id: Long,
    mangaId: Long = 1L,
    number: Double = id.toDouble(),
    read: Boolean = false,
    lastPageRead: Long = 0,
    sourceOrder: Long = 0,
) = Chapter.create().copy(
    id = id,
    mangaId = mangaId,
    chapterNumber = number,
    read = read,
    lastPageRead = lastPageRead,
    sourceOrder = sourceOrder,
    name = "Chapter $id",
)

/** A real, observable in-memory preference (InMemoryPreferenceStore drops writes to unset keys). */
internal class FakePreference<T>(private val key: String, private val default: T) : Preference<T> {
    private val state = MutableStateFlow(default)
    private var wasSet = false

    override fun key() = key

    override fun get(): T = state.value

    override fun set(value: T) {
        wasSet = true
        state.value = value
    }

    override fun isSet() = wasSet

    override fun delete() {
        wasSet = false
        state.value = default
    }

    override fun defaultValue() = default

    override fun changes(): Flow<T> = state

    override fun stateIn(scope: CoroutineScope): StateFlow<T> = state
}
// MIKO <--
