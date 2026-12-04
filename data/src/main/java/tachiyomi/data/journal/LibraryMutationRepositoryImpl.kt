package tachiyomi.data.journal

import kotlinx.coroutines.flow.Flow
import tachiyomi.data.Database
import tachiyomi.data.DatabaseHandler
import tachiyomi.domain.journal.ActionJournalConfig
import tachiyomi.domain.journal.model.ActionItem
import tachiyomi.domain.journal.model.ActionKind
import tachiyomi.domain.journal.model.ActionOrigin
import tachiyomi.domain.journal.model.ActionRecord
import tachiyomi.domain.journal.model.ActionState
import tachiyomi.domain.journal.model.CategoryRef
import tachiyomi.domain.journal.model.ChapterLibraryState
import tachiyomi.domain.journal.model.ChapterSnapshot
import tachiyomi.domain.journal.model.JournalCodec
import tachiyomi.domain.journal.model.MangaLibraryState
import tachiyomi.domain.journal.model.NewAction
import tachiyomi.domain.journal.model.NewActionItem
import tachiyomi.domain.journal.model.NewChapterItem
import tachiyomi.domain.journal.model.SYSTEM_CATEGORY_ID
import tachiyomi.domain.journal.repository.LibraryMutationRepository
import tachiyomi.domain.journal.repository.LibraryMutationTransaction

/**
 * MIKO — SQLDelight implementation of [LibraryMutationRepository] (`action_journal.sq`).
 *
 * [inTransaction] is a single `handler.await(inTransaction = true)`: the generated queries run
 * directly on the transaction's connection, so an exception thrown anywhere in the block rolls
 * back the library writes and the journal rows together.
 */
class LibraryMutationRepositoryImpl(
    private val handler: DatabaseHandler,
) : LibraryMutationRepository {

    override suspend fun <T> inTransaction(block: suspend LibraryMutationTransaction.() -> T): T {
        return handler.await(inTransaction = true) { Transaction(this).block() }
    }

    override fun subscribeRecent(limit: Long): Flow<List<ActionRecord>> {
        return handler.subscribeToList { action_journalQueries.getRecent(limit, ::mapRecord) }
    }

    override suspend fun getAction(actionId: Long): ActionRecord? {
        return handler.awaitOneOrNull { action_journalQueries.getAction(actionId, ::mapRecord) }
    }

    override suspend fun getItems(actionId: Long): List<ActionItem> {
        return handler.awaitList { action_journalQueries.getItems(actionId, ::mapItem) }
    }

    override suspend fun invalidateBefore(timestamp: Long, reason: String) {
        handler.await { action_journalQueries.invalidateBefore(reason = reason, timestamp = timestamp) }
    }

    override suspend fun prune(minCreatedAt: Long, keep: Long) {
        handler.await(inTransaction = true) {
            action_journalQueries.deleteOlderThan(minCreatedAt)
            action_journalQueries.deleteBeyondLimit(keep)
            action_journalQueries.deleteOrphanItems()
        }
    }

    private class Transaction(private val db: Database) : LibraryMutationTransaction {

        override suspend fun readStates(mangaIds: Collection<Long>): List<MangaLibraryState> {
            if (mangaIds.isEmpty()) return emptyList()
            return mangaIds.distinct().chunked(ActionJournalConfig.IN_CHUNK).flatMap { chunk ->
                val categories = db.action_journalQueries.getCategoryRows(chunk) { mangaId, categoryId, name ->
                    mangaId to CategoryRef(categoryId, name)
                }
                    .executeAsList()
                    .groupBy({ it.first }, { it.second })
                db.action_journalQueries.getLibraryStates(chunk) { id, source, url, title, favorite, dateAdded, flags ->
                    MangaLibraryState(
                        mangaId = id,
                        source = source,
                        url = url,
                        title = title,
                        favorite = favorite,
                        dateAdded = dateAdded,
                        chapterFlags = flags,
                        categories = categories[id].orEmpty(),
                    )
                }
                    .executeAsList()
            }
        }

        override suspend fun findMangaId(source: Long, url: String): Long? {
            return db.action_journalQueries.getMangaIdByUrlAndSource(source, url).executeAsOneOrNull()
        }

        override suspend fun categoryNames(categoryIds: Collection<Long>): Map<Long, String> {
            val ids = categoryIds.filter { it != SYSTEM_CATEGORY_ID }.distinct()
            if (ids.isEmpty()) return emptyMap()
            return ids.chunked(ActionJournalConfig.IN_CHUNK).flatMap { chunk ->
                db.action_journalQueries.getCategoryNames(chunk) { id, name -> id to name }.executeAsList()
            }
                .toMap()
        }

        override suspend fun writeLibraryState(mangaId: Long, favorite: Boolean, dateAdded: Long, chapterFlags: Long) {
            db.action_journalQueries.setLibraryState(
                favorite = favorite,
                dateAdded = dateAdded,
                chapterFlags = chapterFlags,
                mangaId = mangaId,
            )
        }

        override suspend fun replaceCategories(mangaId: Long, categoryIds: Collection<Long>) {
            db.mangas_categoriesQueries.deleteMangaCategoryByMangaId(mangaId)
            categoryIds
                .filter { it != SYSTEM_CATEGORY_ID }
                .distinct()
                .forEach { categoryId -> db.mangas_categoriesQueries.insert(mangaId, categoryId) }
        }

        override suspend fun insertAction(action: NewAction): Long {
            db.action_journalQueries.insertAction(
                kind = action.kind.name,
                origin = action.origin.name,
                createdAt = action.createdAt,
                itemCount = action.itemCount.toLong(),
                labelArg = action.labelArg,
                state = action.state.dbValue,
                stateReason = action.stateReason,
            )
            return db.action_journalQueries.selectLastInsertedRowId().executeAsOne()
        }

        override suspend fun insertItems(actionId: Long, items: List<NewActionItem>) {
            items.forEach { item ->
                db.action_journalQueries.insertItem(
                    actionId = actionId,
                    mangaId = item.mangaId,
                    source = item.source,
                    url = item.url,
                    title = item.title,
                    beforeJson = JournalCodec.encode(item.before),
                    afterJson = JournalCodec.encode(item.after),
                )
            }
        }

        override suspend fun getAction(actionId: Long): ActionRecord? {
            return db.action_journalQueries.getAction(actionId, ::mapRecord).executeAsOneOrNull()
        }

        override suspend fun getItems(actionId: Long): List<ActionItem> {
            return db.action_journalQueries.getItems(actionId, ::mapItem).executeAsList()
        }

        override suspend fun setActionState(actionId: Long, state: ActionState, reason: String?, revertedBy: Long?) {
            db.action_journalQueries.setState(
                state = state.dbValue,
                stateReason = reason,
                revertedBy = revertedBy,
                actionId = actionId,
            )
        }

        override suspend fun readChapterStates(chapterIds: Collection<Long>): List<ChapterLibraryState> {
            if (chapterIds.isEmpty()) return emptyList()
            return chapterIds.distinct().chunked(ActionJournalConfig.IN_CHUNK).flatMap { chunk ->
                db.action_journalQueries.getChapterStates(chunk, ::mapChapterState).executeAsList()
            }
        }

        override suspend fun findChapterId(source: Long, mangaUrl: String, chapterUrl: String): Long? {
            return db.action_journalQueries.getChapterIdByUrls(source, mangaUrl, chapterUrl).executeAsOneOrNull()
        }

        override suspend fun writeChapterState(chapterId: Long, read: Boolean, bookmark: Boolean, lastPageRead: Long) {
            db.action_journalQueries.setChapterState(
                read = read,
                bookmark = bookmark,
                lastPageRead = lastPageRead,
                chapterId = chapterId,
            )
        }

        override suspend fun insertChapterItems(actionId: Long, items: List<NewChapterItem>) {
            items.forEach { item ->
                db.action_journalQueries.insertItem(
                    actionId = actionId,
                    mangaId = item.mangaId,
                    source = item.source,
                    url = item.url,
                    title = item.title,
                    beforeJson = JournalCodec.encodeChapter(item.before),
                    afterJson = JournalCodec.encodeChapter(item.after),
                )
            }
        }
    }
}

@Suppress("LongParameterList")
private fun mapRecord(
    id: Long,
    kind: String,
    origin: String,
    createdAt: Long,
    itemCount: Long,
    labelArg: String?,
    state: Long,
    stateReason: String?,
    revertedBy: Long?,
): ActionRecord {
    val parsedKind = ActionKind.fromName(kind)
    return ActionRecord(
        id = id,
        // An unknown kind (written by a newer version) is shown but never undone.
        kind = parsedKind ?: ActionKind.MIGRATE,
        origin = ActionOrigin.fromName(origin) ?: ActionOrigin.ACTIVITY,
        createdAt = createdAt,
        itemCount = itemCount.toInt(),
        labelArg = labelArg,
        state = if (parsedKind == null) ActionState.NOT_REVERSIBLE else ActionState.fromDb(state),
        stateReason = stateReason,
        revertedBy = revertedBy,
    )
}

@Suppress("LongParameterList")
private fun mapItem(
    id: Long,
    actionId: Long,
    mangaId: Long,
    source: Long,
    url: String,
    title: String,
    beforeJson: String,
    afterJson: String,
): ActionItem = ActionItem(
    id = id,
    actionId = actionId,
    mangaId = mangaId,
    source = source,
    url = url,
    title = title,
    before = JournalCodec.decode(beforeJson),
    after = JournalCodec.decode(afterJson),
    chapterBefore = JournalCodec.decodeChapter(beforeJson),
    chapterAfter = JournalCodec.decodeChapter(afterJson),
)

@Suppress("LongParameterList")
private fun mapChapterState(
    chapterId: Long,
    mangaId: Long,
    source: Long,
    mangaUrl: String,
    title: String,
    url: String,
    name: String,
    chapterNumber: Double,
    read: Boolean,
    bookmark: Boolean,
    lastPageRead: Long,
): ChapterLibraryState = ChapterLibraryState(
    mangaId = mangaId,
    source = source,
    mangaUrl = mangaUrl,
    mangaTitle = title,
    chapter = ChapterSnapshot(
        chapterId = chapterId,
        chapterUrl = url,
        name = name,
        chapterNumber = chapterNumber,
        read = read,
        bookmark = bookmark,
        lastPageRead = lastPageRead,
    ),
)
