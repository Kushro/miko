package tachiyomi.domain.journal.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.journal.model.ActionItem
import tachiyomi.domain.journal.model.ActionRecord
import tachiyomi.domain.journal.model.ActionState
import tachiyomi.domain.journal.model.ChapterLibraryState
import tachiyomi.domain.journal.model.MangaLibraryState
import tachiyomi.domain.journal.model.NewAction
import tachiyomi.domain.journal.model.NewActionItem
import tachiyomi.domain.journal.model.NewChapterItem

/**
 * MIKO — batch library writes plus the action journal, one database transaction per action.
 *
 * Callers ([tachiyomi.domain.journal.interactor.LibraryMutations],
 * [tachiyomi.domain.journal.ActionJournalImpl]) read the "before" state, write and record the
 * entry inside a single [inTransaction] block, so an exception anywhere rolls back the whole batch
 * and the `mangas` listeners wake once instead of N times. The transaction issues the generated
 * queries directly: it never goes through the inherited interactors, which swallow exceptions and
 * would let half a batch commit.
 */
interface LibraryMutationRepository {

    /** Runs [block] in one transaction; any exception rolls everything back and is rethrown. */
    suspend fun <T> inTransaction(block: suspend LibraryMutationTransaction.() -> T): T

    /** Newest first, for the Activity screen (R1.3). */
    fun subscribeRecent(limit: Long): Flow<List<ActionRecord>>

    suspend fun getAction(actionId: Long): ActionRecord?

    suspend fun getItems(actionId: Long): List<ActionItem>

    /** Marks every [ActionState.APPLIED] entry created at or before [timestamp] as not reversible. */
    suspend fun invalidateBefore(timestamp: Long, reason: String)

    /** Deletes entries older than [minCreatedAt], then all but the newest [keep]; one transaction. */
    suspend fun prune(minCreatedAt: Long, keep: Long)
}

/** MIKO — the operations available inside [LibraryMutationRepository.inTransaction]. */
interface LibraryMutationTransaction {

    /** One `IN (…)` query on `mangas` and one on `mangas_categories`; unknown ids are absent. */
    suspend fun readStates(mangaIds: Collection<Long>): List<MangaLibraryState>

    suspend fun findMangaId(source: Long, url: String): Long?

    /** Existing categories among [categoryIds], id to current name. */
    suspend fun categoryNames(categoryIds: Collection<Long>): Map<Long, String>

    suspend fun writeLibraryState(mangaId: Long, favorite: Boolean, dateAdded: Long, chapterFlags: Long)

    /** Deletes the title's `mangas_categories` rows and inserts [categoryIds] (category 0 is dropped). */
    suspend fun replaceCategories(mangaId: Long, categoryIds: Collection<Long>)

    /** Returns the new entry id. */
    suspend fun insertAction(action: NewAction): Long

    suspend fun insertItems(actionId: Long, items: List<NewActionItem>)

    suspend fun getAction(actionId: Long): ActionRecord?

    suspend fun getItems(actionId: Long): List<ActionItem>

    suspend fun setActionState(actionId: Long, state: ActionState, reason: String?, revertedBy: Long?)

    // Chapter read state (SET_READ / SET_BOOKMARK entries) ------------------------------------

    /** One `IN (…)` query on `chapters` joined to `mangas`; unknown ids are absent. */
    suspend fun readChapterStates(chapterIds: Collection<Long>): List<ChapterLibraryState>

    /** The chapter ([chapterUrl]) of the title ([source], [mangaUrl]), whatever its id is now. */
    suspend fun findChapterId(source: Long, mangaUrl: String, chapterUrl: String): Long?

    /** Undo only: the interactors write the forward change. */
    suspend fun writeChapterState(chapterId: Long, read: Boolean, bookmark: Boolean, lastPageRead: Long)

    suspend fun insertChapterItems(actionId: Long, items: List<NewChapterItem>)
}
