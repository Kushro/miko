package tachiyomi.domain.journal

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import tachiyomi.domain.journal.model.ActionItem
import tachiyomi.domain.journal.model.ActionRecord
import tachiyomi.domain.journal.model.ActionState
import tachiyomi.domain.journal.model.CategoryRef
import tachiyomi.domain.journal.model.ChapterLibraryState
import tachiyomi.domain.journal.model.ChapterSnapshot
import tachiyomi.domain.journal.model.MangaLibraryState
import tachiyomi.domain.journal.model.NewAction
import tachiyomi.domain.journal.model.NewActionItem
import tachiyomi.domain.journal.model.NewChapterItem
import tachiyomi.domain.journal.repository.LibraryMutationRepository
import tachiyomi.domain.journal.repository.LibraryMutationTransaction

/**
 * MIKO — in-memory stand-in for `action_journal.sq` + `mangas` + `mangas_categories` with real
 * transaction semantics: every [inTransaction] works on the live state and restores a deep copy
 * when the block throws, the way SQLite rolls back. [log] records BEGIN/COMMIT/ROLLBACK and every
 * operation, so tests can check that the "before" is read inside the transaction.
 */
class FakeLibraryMutationRepository : LibraryMutationRepository {

    data class Row(
        val source: Long,
        val url: String,
        val title: String,
        var favorite: Boolean,
        var dateAdded: Long,
        var chapterFlags: Long,
    )

    val mangas = mutableMapOf<Long, Row>()

    data class ChapterRow(
        val mangaId: Long,
        val url: String,
        val name: String,
        val number: Double,
        var read: Boolean = false,
        var bookmark: Boolean = false,
        var lastPageRead: Long = 0L,
    )

    /** `chapters` rows, by chapter id. */
    val chapters = mutableMapOf<Long, ChapterRow>()

    /** manga id to category ids, as `mangas_categories` rows (may hold 0 only if a test puts it there). */
    val mangaCategories = mutableMapOf<Long, MutableList<Long>>()

    /** Every category, including the system category 0 (name ""), like `categories.sq`. */
    val categories = mutableMapOf(0L to "")

    val actions = linkedMapOf<Long, ActionRecord>()
    val items = mutableListOf<ActionItem>()

    /** Every id list `replaceCategories` was asked to insert, before any filtering. */
    val categoryWrites = mutableListOf<List<Long>>()

    val log = mutableListOf<String>()

    /** When set, the n-th `writeLibraryState` (1-based, counted per transaction) throws. */
    var failOnWrite: Int? = null

    val pruneCalls = mutableListOf<Pair<Long, Long>>()

    private var nextActionId = 1L
    private var nextItemId = 1L
    private var inTransaction = false

    fun addManga(
        id: Long,
        title: String,
        favorite: Boolean = false,
        dateAdded: Long = 0L,
        chapterFlags: Long = 0L,
        categoryIds: List<Long> = emptyList(),
        source: Long = 1L,
        url: String = "/$title",
    ) {
        mangas[id] = Row(source, url, title, favorite, dateAdded, chapterFlags)
        mangaCategories[id] = categoryIds.toMutableList()
    }

    fun categoriesOf(mangaId: Long): List<Long> = mangaCategories[mangaId].orEmpty().sorted()

    fun addChapter(id: Long, mangaId: Long, number: Double, read: Boolean = false, lastPageRead: Long = 0L) {
        chapters[id] = ChapterRow(mangaId, "/c$number", "Chapter $number", number, read, false, lastPageRead)
    }

    override suspend fun <T> inTransaction(block: suspend LibraryMutationTransaction.() -> T): T {
        check(!inTransaction) { "nested transaction" }
        val backup = State.capture(this)
        inTransaction = true
        log += "BEGIN"
        return try {
            val result = Tx().block()
            log += "COMMIT"
            result
        } catch (e: Throwable) {
            backup.restore(this)
            log += "ROLLBACK"
            throw e
        } finally {
            inTransaction = false
        }
    }

    override fun subscribeRecent(limit: Long): Flow<List<ActionRecord>> =
        MutableStateFlow(actions.values.reversed().take(limit.toInt()))

    override suspend fun getAction(actionId: Long): ActionRecord? = actions[actionId]

    override suspend fun getItems(actionId: Long): List<ActionItem> = items.filter { it.actionId == actionId }

    override suspend fun invalidateBefore(timestamp: Long, reason: String) {
        actions.replaceAll { _, record ->
            if (record.state == ActionState.APPLIED && record.createdAt <= timestamp) {
                record.copy(state = ActionState.NOT_REVERSIBLE, stateReason = reason)
            } else {
                record
            }
        }
    }

    /** Same semantics as `deleteOlderThan` + `deleteBeyondLimit` + `deleteOrphanItems`. */
    override suspend fun prune(minCreatedAt: Long, keep: Long) {
        log += "PRUNE"
        pruneCalls += minCreatedAt to keep
        actions.values.filter { it.createdAt < minCreatedAt }.forEach { actions.remove(it.id) }
        val newestFirst = compareByDescending<ActionRecord> { it.createdAt }.thenByDescending { it.id }
        val kept = actions.values.sortedWith(newestFirst)
            .take(keep.toInt())
            .map { it.id }
            .toSet()
        actions.keys.retainAll(kept)
        items.removeAll { it.actionId !in actions }
    }

    private inner class Tx : LibraryMutationTransaction {
        private var writes = 0

        private fun op(name: String) {
            check(inTransaction) { "$name outside a transaction" }
            log += name
        }

        override suspend fun readStates(mangaIds: Collection<Long>): List<MangaLibraryState> {
            op("readStates")
            return mangaIds.distinct().mapNotNull { id ->
                val row = mangas[id] ?: return@mapNotNull null
                MangaLibraryState(
                    mangaId = id,
                    source = row.source,
                    url = row.url,
                    title = row.title,
                    favorite = row.favorite,
                    dateAdded = row.dateAdded,
                    chapterFlags = row.chapterFlags,
                    // Like getCategoryRows: real rows joined to categories, without category 0.
                    categories = mangaCategories[id].orEmpty()
                        .filter { it != 0L && it in categories }
                        .map { CategoryRef(it, categories.getValue(it)) },
                )
            }
        }

        override suspend fun findMangaId(source: Long, url: String): Long? {
            op("findMangaId")
            return mangas.entries.firstOrNull { it.value.source == source && it.value.url == url }?.key
        }

        override suspend fun categoryNames(categoryIds: Collection<Long>): Map<Long, String> {
            op("categoryNames")
            return categoryIds.filter { it != 0L }.mapNotNull { id -> categories[id]?.let { id to it } }.toMap()
        }

        override suspend fun writeLibraryState(mangaId: Long, favorite: Boolean, dateAdded: Long, chapterFlags: Long) {
            op("writeLibraryState")
            writes++
            if (failOnWrite == writes) error("injected failure on write $writes")
            val row = mangas.getValue(mangaId)
            row.favorite = favorite
            row.dateAdded = dateAdded
            row.chapterFlags = chapterFlags
        }

        override suspend fun replaceCategories(mangaId: Long, categoryIds: Collection<Long>) {
            op("replaceCategories")
            categoryWrites += categoryIds.toList()
            categoryIds.forEach { require(it in categories) { "FOREIGN KEY constraint failed: category $it" } }
            mangaCategories[mangaId] = categoryIds.filter { it != 0L }.distinct().toMutableList()
        }

        override suspend fun insertAction(action: NewAction): Long {
            op("insertAction")
            val id = nextActionId++
            actions[id] = ActionRecord(
                id = id,
                kind = action.kind,
                origin = action.origin,
                createdAt = action.createdAt,
                itemCount = action.itemCount,
                labelArg = action.labelArg,
                state = action.state,
                stateReason = action.stateReason,
                revertedBy = null,
            )
            return id
        }

        override suspend fun insertItems(actionId: Long, items: List<NewActionItem>) {
            op("insertItems")
            items.forEach { item ->
                this@FakeLibraryMutationRepository.items += ActionItem(
                    id = nextItemId++,
                    actionId = actionId,
                    mangaId = item.mangaId,
                    source = item.source,
                    url = item.url,
                    title = item.title,
                    before = item.before,
                    after = item.after,
                )
            }
        }

        override suspend fun getAction(actionId: Long): ActionRecord? {
            op("getAction")
            return actions[actionId]
        }

        override suspend fun getItems(actionId: Long): List<ActionItem> {
            op("getItems")
            return this@FakeLibraryMutationRepository.items.filter { it.actionId == actionId }
        }

        override suspend fun setActionState(actionId: Long, state: ActionState, reason: String?, revertedBy: Long?) {
            op("setActionState")
            actions[actionId] = actions.getValue(actionId)
                .copy(state = state, stateReason = reason, revertedBy = revertedBy)
        }

        override suspend fun readChapterStates(chapterIds: Collection<Long>): List<ChapterLibraryState> {
            op("readChapterStates")
            return chapterIds.distinct().mapNotNull { id ->
                val chapter = chapters[id] ?: return@mapNotNull null
                val manga = mangas[chapter.mangaId] ?: return@mapNotNull null
                ChapterLibraryState(
                    mangaId = chapter.mangaId,
                    source = manga.source,
                    mangaUrl = manga.url,
                    mangaTitle = manga.title,
                    chapter = ChapterSnapshot(
                        chapterId = id,
                        chapterUrl = chapter.url,
                        name = chapter.name,
                        chapterNumber = chapter.number,
                        read = chapter.read,
                        bookmark = chapter.bookmark,
                        lastPageRead = chapter.lastPageRead,
                    ),
                )
            }
        }

        override suspend fun findChapterId(source: Long, mangaUrl: String, chapterUrl: String): Long? {
            op("findChapterId")
            return chapters.entries.firstOrNull { (_, chapter) ->
                val manga = mangas[chapter.mangaId]
                manga != null && manga.source == source && manga.url == mangaUrl && chapter.url == chapterUrl
            }?.key
        }

        override suspend fun writeChapterState(chapterId: Long, read: Boolean, bookmark: Boolean, lastPageRead: Long) {
            op("writeChapterState")
            val chapter = chapters.getValue(chapterId)
            chapter.read = read
            chapter.bookmark = bookmark
            chapter.lastPageRead = lastPageRead
        }

        override suspend fun insertChapterItems(actionId: Long, items: List<NewChapterItem>) {
            op("insertChapterItems")
            items.forEach { item ->
                this@FakeLibraryMutationRepository.items += ActionItem(
                    id = nextItemId++,
                    actionId = actionId,
                    mangaId = item.mangaId,
                    source = item.source,
                    url = item.url,
                    title = item.title,
                    before = null,
                    after = null,
                    chapterBefore = item.before,
                    chapterAfter = item.after,
                )
            }
        }
    }

    private class State(
        val mangas: Map<Long, Row>,
        val chapters: Map<Long, ChapterRow>,
        val mangaCategories: Map<Long, List<Long>>,
        val categories: Map<Long, String>,
        val actions: Map<Long, ActionRecord>,
        val items: List<ActionItem>,
        val nextActionId: Long,
        val nextItemId: Long,
    ) {
        fun restore(repo: FakeLibraryMutationRepository) {
            repo.mangas.clear()
            mangas.forEach { (id, row) -> repo.mangas[id] = row.copy() }
            repo.chapters.clear()
            chapters.forEach { (id, row) -> repo.chapters[id] = row.copy() }
            repo.mangaCategories.clear()
            mangaCategories.forEach { (id, ids) -> repo.mangaCategories[id] = ids.toMutableList() }
            repo.categories.clear()
            repo.categories.putAll(categories)
            repo.actions.clear()
            repo.actions.putAll(actions)
            repo.items.clear()
            repo.items.addAll(items)
            repo.nextActionId = nextActionId
            repo.nextItemId = nextItemId
        }

        companion object {
            fun capture(repo: FakeLibraryMutationRepository) = State(
                mangas = repo.mangas.mapValues { it.value.copy() },
                chapters = repo.chapters.mapValues { it.value.copy() },
                mangaCategories = repo.mangaCategories.mapValues { it.value.toList() },
                categories = repo.categories.toMap(),
                actions = repo.actions.toMap(),
                items = repo.items.toList(),
                nextActionId = repo.nextActionId,
                nextItemId = repo.nextItemId,
            )
        }
    }
}
