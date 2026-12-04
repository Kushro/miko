package tachiyomi.domain.journal

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import logcat.LogPriority
import tachiyomi.core.common.util.lang.withNonCancellableContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.journal.model.ActionEffect
import tachiyomi.domain.journal.model.ActionItem
import tachiyomi.domain.journal.model.ActionKind
import tachiyomi.domain.journal.model.ActionOrigin
import tachiyomi.domain.journal.model.ActionReceipt
import tachiyomi.domain.journal.model.ActionRecord
import tachiyomi.domain.journal.model.ActionState
import tachiyomi.domain.journal.model.ChapterLibraryState
import tachiyomi.domain.journal.model.JournalCodec
import tachiyomi.domain.journal.model.MangaLibraryState
import tachiyomi.domain.journal.model.MigrationEntry
import tachiyomi.domain.journal.model.MigrationLabel
import tachiyomi.domain.journal.model.NewAction
import tachiyomi.domain.journal.model.NewActionItem
import tachiyomi.domain.journal.model.NewChapterItem
import tachiyomi.domain.journal.model.RevertResult
import tachiyomi.domain.journal.repository.LibraryMutationRepository
import tachiyomi.domain.journal.repository.LibraryMutationTransaction

/**
 * MIKO — the persistent, reversible record of library actions (R1.2).
 *
 * [receipts] feeds every "Undo" snackbar (`ActionSnackbarEffect`); [subscribeRecent], [items] and
 * [revert] are what the Activity screen (R1.3) lists and undoes. See docs/features/library/en.md.
 */
interface ActionJournal {

    /** One emission per committed action. Not replayed: a screen that is not visible misses it. */
    val receipts: SharedFlow<ActionReceipt>

    fun subscribeRecent(): Flow<List<ActionRecord>>

    suspend fun items(actionId: Long): List<ActionItem>

    /** Undoes [actionId] title by title, skipping titles changed since; recorded as a REVERT entry. */
    suspend fun revert(actionId: Long): RevertResult

    /** Called once after a backup restore or sync: older entries can no longer be undone. */
    suspend fun invalidateBefore(timestamp: Long, reason: String)

    /** Keeps at most [ActionJournalConfig.MAX_ENTRIES] entries and none older than 14 days. */
    suspend fun prune(now: Long)

    /**
     * F-19: records a finished migration as an entry that can't be undone (proposal §2.2.4: it
     * moves chapters, tracking and downloads between sources). Never throws: a journal failure
     * must not fail the migration.
     */
    suspend fun recordMigration(entry: MigrationEntry)
}

class ActionJournalImpl(
    private val repository: LibraryMutationRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : ActionJournal {

    private val _receipts = MutableSharedFlow<ActionReceipt>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val receipts: SharedFlow<ActionReceipt> = _receipts.asSharedFlow()

    override fun subscribeRecent(): Flow<List<ActionRecord>> =
        repository.subscribeRecent(ActionJournalConfig.MAX_ENTRIES)

    override suspend fun items(actionId: Long): List<ActionItem> = repository.getItems(actionId)

    override suspend fun revert(actionId: Long): RevertResult = withNonCancellableContext {
        val (result, recorded) = repository.inTransaction { revertInTransaction(actionId) }
        if (recorded) pruneQuietly()
        result
    }

    override suspend fun invalidateBefore(timestamp: Long, reason: String) {
        repository.invalidateBefore(timestamp, reason)
    }

    override suspend fun prune(now: Long) {
        repository.prune(
            minCreatedAt = now - ActionJournalConfig.MAX_AGE_MILLIS,
            keep = ActionJournalConfig.MAX_ENTRIES,
        )
    }

    override suspend fun recordMigration(entry: MigrationEntry) {
        try {
            val recorded = withNonCancellableContext {
                repository.inTransaction {
                    val states = readStates(listOf(entry.fromMangaId, entry.toMangaId)).associateBy { it.mangaId }
                    val target = states[entry.toMangaId] ?: return@inTransaction false
                    // The old title's categories stay in place after a migration; its favorite and
                    // date are the values from before the migration ran.
                    val before = states[entry.fromMangaId]?.snapshot()
                        ?.copy(favorite = entry.wasFavorite, dateAdded = entry.dateAdded)
                        ?: target.snapshot()
                    val actionId = insertAction(
                        NewAction(
                            kind = ActionKind.MIGRATE,
                            origin = ActionOrigin.MIGRATION,
                            createdAt = clock(),
                            itemCount = 1,
                            labelArg = JournalCodec.encodeMigration(MigrationLabel(entry.toSource, entry.fromSource)),
                            state = ActionState.NOT_REVERSIBLE,
                            stateReason = null,
                        ),
                    )
                    insertItems(
                        actionId,
                        listOf(
                            NewActionItem(
                                mangaId = target.mangaId,
                                source = target.source,
                                url = target.url,
                                title = target.title,
                                before = before,
                                after = target.snapshot(),
                            ),
                        ),
                    )
                    true
                }
            }
            if (recorded) pruneQuietly()
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Could not record the migration in the action journal" }
        }
    }

    /** Called by [tachiyomi.domain.journal.interactor.LibraryMutations] after its transaction committed. */
    internal suspend fun afterCommit(receipt: ActionReceipt, publish: Boolean = true) {
        if (publish) _receipts.tryEmit(receipt)
        if (receipt.reversible) pruneQuietly()
    }

    /** Pruning runs in its own transaction, after the mutation; a failure never fails the action. */
    private suspend fun pruneQuietly() {
        try {
            prune(clock())
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Could not prune the action journal" }
        }
    }

    private suspend fun LibraryMutationTransaction.revertInTransaction(actionId: Long): Pair<RevertResult, Boolean> {
        val action = getAction(actionId) ?: return RevertResult.NothingToRevert to false
        when (action.state) {
            ActionState.NOT_REVERSIBLE -> return RevertResult.NotReversible(action.stateReason) to false
            ActionState.REVERTED, ActionState.PARTIALLY_REVERTED -> return RevertResult.NothingToRevert to false
            ActionState.APPLIED -> Unit
        }
        val items = getItems(actionId)
        if (items.isEmpty()) return RevertResult.NothingToRevert to false
        // MIKO: chapter entries (SET_READ / SET_BOOKMARK, and their own undo) restore chapters.
        if (items.any { it.isChapter }) return revertChaptersInTransaction(action, items)

        val current = resolveCurrentStates(items)
        val categoryIds = items.flatMap { item -> item.before?.categories.orEmpty().map { it.id } }.toSet()
        val existing = if (categoryIds.isEmpty()) emptyMap() else categoryNames(categoryIds)
        val plan = RevertPlanner.plan(items, current, existing)
        val conflicted = plan.conflicts.map { it.item.title }

        if (plan.restores.isEmpty()) {
            return RevertResult.Partial(reverted = 0, total = items.size, conflicted = conflicted) to false
        }

        val now = clock()
        val revertItems = plan.restores.map { restore ->
            val state = restore.current
            val target = restore.target
            if (state.favorite != target.favorite ||
                state.dateAdded != target.dateAdded ||
                state.chapterFlags != target.chapterFlags
            ) {
                writeLibraryState(state.mangaId, target.favorite, target.dateAdded, target.chapterFlags)
            }
            val targetCategoryIds = target.categories.map { it.id }
            if (state.categories.map { it.id }.sorted() != targetCategoryIds.sorted()) {
                replaceCategories(state.mangaId, targetCategoryIds)
            }
            NewActionItem(
                mangaId = state.mangaId,
                source = state.source,
                url = state.url,
                title = state.title,
                before = state.snapshot(),
                after = target,
            )
        }
        val revertId = insertAction(
            NewAction(
                kind = ActionKind.REVERT,
                origin = action.origin,
                createdAt = now,
                itemCount = revertItems.size,
                labelArg = action.labelArg,
                state = ActionState.APPLIED,
                stateReason = null,
            ),
        )
        insertItems(revertId, revertItems)

        val effects = ActionEffect.decode(action.stateReason)
        val fullyReverted = conflicted.isEmpty() && effects.isEmpty()
        setActionState(
            actionId = actionId,
            state = if (fullyReverted) ActionState.REVERTED else ActionState.PARTIALLY_REVERTED,
            reason = action.stateReason,
            revertedBy = revertId,
        )
        val result = if (conflicted.isEmpty()) {
            RevertResult.Done(revertItems.size)
        } else {
            RevertResult.Partial(reverted = revertItems.size, total = items.size, conflicted = conflicted)
        }
        return result to true
    }

    /** [revertInTransaction] for chapter items: same states, conflicts and REVERT entry. */
    private suspend fun LibraryMutationTransaction.revertChaptersInTransaction(
        action: ActionRecord,
        items: List<ActionItem>,
    ): Pair<RevertResult, Boolean> {
        val plan = RevertPlanner.planChapters(items, resolveCurrentChapters(items))
        val conflicted = plan.conflicts.map { it.item.title }
        if (plan.restores.isEmpty()) {
            return RevertResult.Partial(reverted = 0, total = items.size, conflicted = conflicted) to false
        }
        val revertItems = plan.restores.map { restore ->
            val target = restore.target
            writeChapterState(restore.current.chapterId, target.read, target.bookmark, target.lastPageRead)
            NewChapterItem(
                mangaId = restore.current.mangaId,
                source = restore.current.source,
                url = restore.current.mangaUrl,
                title = restore.current.mangaTitle,
                before = restore.current.chapter,
                after = target.copy(chapterId = restore.current.chapterId),
            )
        }
        val revertId = insertAction(
            NewAction(
                kind = ActionKind.REVERT,
                origin = action.origin,
                createdAt = clock(),
                itemCount = revertItems.size,
                labelArg = action.labelArg,
                state = ActionState.APPLIED,
                stateReason = null,
            ),
        )
        insertChapterItems(revertId, revertItems)
        val effects = ActionEffect.decode(action.stateReason)
        val fullyReverted = conflicted.isEmpty() && effects.isEmpty()
        setActionState(
            actionId = action.id,
            state = if (fullyReverted) ActionState.REVERTED else ActionState.PARTIALLY_REVERTED,
            reason = action.stateReason,
            revertedBy = revertId,
        )
        val result = if (conflicted.isEmpty()) {
            RevertResult.Done(revertItems.size)
        } else {
            RevertResult.Partial(reverted = revertItems.size, total = items.size, conflicted = conflicted)
        }
        return result to true
    }

    /**
     * A chapter item's `chapterId` is only a hint, like `manga_id`: it must still be the same
     * chapter url of the same title; otherwise the chapter is looked up by (source, url, chapter url).
     */
    private suspend fun LibraryMutationTransaction.resolveCurrentChapters(
        items: List<ActionItem>,
    ): Map<Long, ChapterLibraryState?> {
        val hints = items.mapNotNull { (it.chapterAfter ?: it.chapterBefore)?.chapterId }.distinct()
        val byId = readChapterStates(hints).associateBy { it.chapterId }
        return items.associate { item ->
            val snapshot = item.chapterAfter ?: item.chapterBefore
            val resolved = snapshot?.let { chapter ->
                byId[chapter.chapterId]
                    ?.takeIf {
                        it.source == item.source && it.mangaUrl == item.url &&
                            it.chapter.chapterUrl == chapter.chapterUrl
                    }
                    ?: findChapterId(item.source, item.url, chapter.chapterUrl)
                        ?.let { id -> readChapterStates(listOf(id)).firstOrNull() }
            }
            item.id to resolved
        }
    }

    /**
     * `manga_id` is only a hint: SQLite reuses the highest deleted id, so the row must still carry
     * the item's (source, url). Otherwise the title is looked up by (source, url).
     */
    private suspend fun LibraryMutationTransaction.resolveCurrentStates(
        items: List<ActionItem>,
    ): Map<Long, MangaLibraryState?> {
        val byId = readStates(items.map { it.mangaId }.distinct()).associateBy { it.mangaId }
        return items.associate { item ->
            val hinted = byId[item.mangaId]?.takeIf { it.source == item.source && it.url == item.url }
            val resolved = hinted ?: findMangaId(item.source, item.url)
                ?.let { id -> readStates(listOf(id)).firstOrNull() }
            item.id to resolved
        }
    }
}
