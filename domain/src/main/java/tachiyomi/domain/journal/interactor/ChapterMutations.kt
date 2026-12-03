package tachiyomi.domain.journal.interactor

import tachiyomi.core.common.util.lang.withNonCancellableContext
import tachiyomi.domain.journal.ActionJournalImpl
import tachiyomi.domain.journal.model.ActionEffect
import tachiyomi.domain.journal.model.ActionKind
import tachiyomi.domain.journal.model.ActionOrigin
import tachiyomi.domain.journal.model.ActionReceipt
import tachiyomi.domain.journal.model.ActionState
import tachiyomi.domain.journal.model.NewAction
import tachiyomi.domain.journal.model.NewChapterItem
import tachiyomi.domain.journal.repository.LibraryMutationRepository

/**
 * MIKO — chapter read / unread / bookmark actions recorded in the action journal (proposal 2.2.8,
 * criterion 3).
 *
 * [record] has three steps and only the last is a transaction: (1) read the chapters' state,
 * (2) run [write] (the inherited interactor, unchanged: `SetReadStatus`, or the chapter repository
 * for bookmarks) **outside** any transaction, so download deletion and other IO never hold the
 * database, (3) in one transaction read the state again and insert the entry. When [write] throws
 * (an interactor error) nothing is journaled. Because the "before" is read outside the transaction,
 * the re-read in (3) decides what changed: only chapters whose state differs become items. The
 * receipt is published only after the commit.
 */
class ChapterMutations(
    private val repository: LibraryMutationRepository,
    private val journal: ActionJournalImpl,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    /**
     * @param kind [ActionKind.SET_READ] or [ActionKind.SET_BOOKMARK].
     * @param label one of [tachiyomi.domain.journal.model.ChapterActionLabel].
     * @param effects what [write] also does that undo cannot bring back, e.g.
     *   [ActionEffect.DOWNLOADS] when marking read deletes the downloads.
     */
    suspend fun record(
        chapterIds: List<Long>,
        kind: ActionKind,
        label: String,
        origin: ActionOrigin,
        effects: Set<String> = emptySet(),
        write: suspend () -> Unit,
    ): ActionReceipt = withNonCancellableContext {
        require(kind == ActionKind.SET_READ || kind == ActionKind.SET_BOOKMARK) { "Not a chapter action: $kind" }
        val ids = chapterIds.distinct()
        // (1) The state before, in a read of its own.
        val before = repository.inTransaction { readChapterStates(ids) }
        // (2) The interactor, outside any transaction; an exception here journals nothing.
        write()
        // (3) Re-read and journal in one transaction.
        val receipt = repository.inTransaction {
            val now = clock()
            val after = readChapterStates(ids).associateBy { it.chapterId }
            val items = before.mapNotNull { state ->
                val changed = after[state.chapterId]?.chapter ?: return@mapNotNull null
                if (changed.sameState(state.chapter)) return@mapNotNull null
                NewChapterItem(
                    mangaId = state.mangaId,
                    source = state.source,
                    url = state.mangaUrl,
                    title = state.mangaTitle,
                    before = state.chapter,
                    after = changed,
                )
            }
            if (items.isEmpty()) return@inTransaction emptyChapterReceipt(kind, label, ids.size)
            val actionId = insertAction(
                NewAction(
                    kind = kind,
                    origin = origin,
                    createdAt = now,
                    itemCount = items.size,
                    labelArg = label,
                    state = ActionState.APPLIED,
                    stateReason = ActionEffect.encode(effects),
                ),
            )
            insertChapterItems(actionId, items)
            ActionReceipt(
                actionId = actionId,
                kind = kind,
                applied = items.size,
                skipped = ids.size - items.size,
                labelArg = label,
                reversible = true,
                notUndoable = effects,
            )
        }
        if (receipt.applied > 0) journal.afterCommit(receipt)
        receipt
    }
}

private fun emptyChapterReceipt(kind: ActionKind, label: String, skipped: Int) = ActionReceipt(
    actionId = 0L,
    kind = kind,
    applied = 0,
    skipped = skipped,
    labelArg = label,
    reversible = false,
    notUndoable = emptySet(),
)
