package tachiyomi.domain.journal.interactor

import tachiyomi.core.common.util.lang.withNonCancellableContext
import tachiyomi.domain.journal.ActionJournalImpl
import tachiyomi.domain.journal.model.ActionEffect
import tachiyomi.domain.journal.model.ActionKind
import tachiyomi.domain.journal.model.ActionOrigin
import tachiyomi.domain.journal.model.ActionReceipt
import tachiyomi.domain.journal.model.ActionState
import tachiyomi.domain.journal.model.CategoryAssignment
import tachiyomi.domain.journal.model.CategoryRef
import tachiyomi.domain.journal.model.JournalCodec
import tachiyomi.domain.journal.model.MangaLibraryState
import tachiyomi.domain.journal.model.MangaSnapshot
import tachiyomi.domain.journal.model.NewAction
import tachiyomi.domain.journal.model.NewActionItem
import tachiyomi.domain.journal.model.SYSTEM_CATEGORY_ID
import tachiyomi.domain.journal.model.normalizedCategories
import tachiyomi.domain.journal.repository.LibraryMutationRepository
import tachiyomi.domain.journal.repository.LibraryMutationTransaction

/**
 * MIKO — batch library writes (R1.1), each recorded in the action journal (R1.2).
 *
 * Every method runs **one** transaction that, in this order, reads the "before" state of all
 * titles with `IN (…)` queries, applies the change and inserts the journal header and its items.
 * Only after the commit is the [ActionReceipt] published (for the "Undo" snackbar) and the journal
 * pruned in a transaction of its own. Tracker binding and remote metadata are not done here: they
 * are network work and run after the commit (`LibraryActions` in the app module).
 */
class LibraryMutations(
    private val repository: LibraryMutationRepository,
    private val journal: ActionJournalImpl,
    private val chapterFlagsDefaults: ChapterFlagsDefaults,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    /**
     * Adds the titles that are not in the library yet: favorite, `dateAdded = now`, the default
     * chapter flags and [assignment] resolved against the rows read in the transaction (orphan
     * rows left by an earlier removal are replaced, not merged, by a [CategoryAssignment.Replace]).
     * Titles already in the library are counted in [ActionReceipt.skipped] and left untouched.
     */
    suspend fun addToLibrary(
        mangaIds: List<Long>,
        assignment: CategoryAssignment,
        origin: ActionOrigin,
    ): ActionReceipt = mutate(publishEmpty = true) {
        val now = clock()
        val ids = mangaIds.distinct()
        val states = readStates(ids)
        val toAdd = states.filterNot { it.favorite }
        val skipped = ids.size - toAdd.size
        if (toAdd.isEmpty()) return@mutate emptyReceipt(ActionKind.ADD_TO_LIBRARY, skipped)

        val targets = toAdd.associate { it.mangaId to assignment.resolve(it.categories.map(CategoryRef::id)) }
        val names = categoryNamesFor(targets.values.flatten())
        val items = toAdd.map { state ->
            val after = MangaSnapshot(
                favorite = true,
                dateAdded = now,
                categories = targets.getValue(state.mangaId).toRefs(names),
                chapterFlags = chapterFlagsDefaults.applyTo(state.chapterFlags),
            ).normalized()
            writeLibraryState(state.mangaId, after.favorite, after.dateAdded, after.chapterFlags)
            replaceCategoriesIfChanged(state, after)
            state.toItem(after)
        }
        // MIKO: annex Request 1, several shared categories are named too ("added to X and Y")
        record(ActionKind.ADD_TO_LIBRARY, origin, now, items, sharedDestinations(items), skipped, emptySet())
    }

    /**
     * Removes the titles that are in the library: `favorite = false`, `dateAdded = 0`. Category
     * rows are kept, as the inherited removal does. [effects] lists what the caller also did and
     * undo cannot bring back ([ActionEffect.COVERS], [ActionEffect.DOWNLOADS]).
     */
    suspend fun removeFromLibrary(
        mangaIds: List<Long>,
        origin: ActionOrigin,
        effects: Set<String> = emptySet(),
    ): ActionReceipt = mutate(publishEmpty = false) {
        val now = clock()
        val ids = mangaIds.distinct()
        val toRemove = readStates(ids).filter { it.favorite }
        if (toRemove.isEmpty()) return@mutate emptyReceipt(ActionKind.REMOVE_FROM_LIBRARY, ids.size)

        val items = toRemove.map { state ->
            val after = state.snapshot().copy(favorite = false, dateAdded = 0L)
            writeLibraryState(state.mangaId, after.favorite, after.dateAdded, after.chapterFlags)
            state.toItem(after)
        }
        record(ActionKind.REMOVE_FROM_LIBRARY, origin, now, items, null, ids.size - items.size, effects)
    }

    /**
     * Sets the categories of the titles. Titles whose categories do not change are skipped and
     * not journaled. Never touches `favorite`, `dateAdded` or the chapter flags.
     */
    suspend fun setCategories(
        mangaIds: List<Long>,
        assignment: CategoryAssignment,
        origin: ActionOrigin,
    ): ActionReceipt = mutate(publishEmpty = false) {
        applyCategories(mangaIds, assignment, origin, ActionKind.SET_CATEGORIES) { items, _ ->
            singleDestination(items)
        }
    }

    /**
     * "Move to…": [setCategories] journaled as [ActionKind.MOVE_CATEGORIES] with the **target**
     * as `label_arg`, whatever set each title ends in ("1 moved to Action" even when the title
     * keeps another category). [targetCategoryId] is [SYSTEM_CATEGORY_ID] for "Default"; the label
     * is then null and the UI names the default category in the current language.
     */
    suspend fun moveToCategory(
        mangaIds: List<Long>,
        assignment: CategoryAssignment,
        targetCategoryId: Long,
        origin: ActionOrigin,
    ): ActionReceipt = mutate(publishEmpty = false) {
        applyCategories(mangaIds, assignment, origin, ActionKind.MOVE_CATEGORIES) { _, names ->
            if (targetCategoryId == SYSTEM_CATEGORY_ID) null else names[targetCategoryId]
        }
    }

    private suspend fun LibraryMutationTransaction.applyCategories(
        mangaIds: List<Long>,
        assignment: CategoryAssignment,
        origin: ActionOrigin,
        kind: ActionKind,
        label: (List<NewActionItem>, Map<Long, String>) -> String?,
    ): ActionReceipt {
        val now = clock()
        val ids = mangaIds.distinct()
        val states = readStates(ids)
        val targets = states.associate { it.mangaId to assignment.resolve(it.categories.map(CategoryRef::id)) }
        val names = categoryNamesFor(targets.values.flatten())
        val items = states.mapNotNull { state ->
            val before = state.snapshot()
            val after = before.copy(categories = targets.getValue(state.mangaId).toRefs(names)).normalized()
            if (after == before) return@mapNotNull null
            replaceCategoriesIfChanged(state, after)
            state.toItem(after)
        }
        if (items.isEmpty()) return emptyReceipt(kind, ids.size)
        return record(
            kind = kind,
            origin = origin,
            now = now,
            items = items,
            label = label(items, names),
            skipped = ids.size - items.size,
            effects = emptySet(),
        )
    }

    private suspend fun mutate(
        publishEmpty: Boolean,
        block: suspend LibraryMutationTransaction.() -> ActionReceipt,
    ): ActionReceipt = withNonCancellableContext {
        val receipt = repository.inTransaction(block)
        if (receipt.applied > 0 || (publishEmpty && receipt.skipped > 0)) {
            journal.afterCommit(receipt)
        }
        receipt
    }

    private suspend fun LibraryMutationTransaction.record(
        kind: ActionKind,
        origin: ActionOrigin,
        now: Long,
        items: List<NewActionItem>,
        label: String?,
        skipped: Int,
        effects: Set<String>,
    ): ActionReceipt {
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
        insertItems(actionId, items)
        return ActionReceipt(
            actionId = actionId,
            kind = kind,
            applied = items.size,
            skipped = skipped,
            labelArg = label,
            reversible = true,
            notUndoable = effects,
        )
    }

    private suspend fun LibraryMutationTransaction.categoryNamesFor(ids: List<Long>): Map<Long, String> {
        val distinct = ids.toSet()
        return if (distinct.isEmpty()) emptyMap() else categoryNames(distinct)
    }

    private suspend fun LibraryMutationTransaction.replaceCategoriesIfChanged(
        state: MangaLibraryState,
        after: MangaSnapshot,
    ) {
        val before = state.categories.normalizedCategories().map(CategoryRef::id)
        val target = after.categories.map(CategoryRef::id)
        if (before != target) replaceCategories(state.mangaId, target)
    }
}

/** Ids that no longer exist are dropped: inserting them would fail the foreign key and the batch. */
private fun List<Long>.toRefs(names: Map<Long, String>): List<CategoryRef> =
    mapNotNull { id -> names[id]?.let { CategoryRef(id, it) } }

private fun MangaLibraryState.toItem(after: MangaSnapshot) = NewActionItem(
    mangaId = mangaId,
    source = source,
    url = url,
    title = title,
    before = snapshot(),
    after = after,
)

/** The destination name when every title ended in exactly the same single category. */
private fun singleDestination(items: List<NewActionItem>): String? {
    val destinations = items.map { it.after.categories }.distinct()
    return destinations.singleOrNull()?.singleOrNull()?.name
}

// MIKO --> annex Request 1
/**
 * The add label when every title ended in exactly the same categories: the one name, or all of
 * them as a [JournalCodec.encodeCategoryList] list. Null when they differ or none was given.
 */
private fun sharedDestinations(items: List<NewActionItem>): String? {
    val shared = items.map { it.after.categories }.distinct().singleOrNull() ?: return null
    return when (shared.size) {
        0 -> null
        1 -> shared.single().name
        else -> JournalCodec.encodeCategoryList(shared.map(CategoryRef::name))
    }
}
// MIKO <--

private fun emptyReceipt(kind: ActionKind, skipped: Int) = ActionReceipt(
    actionId = 0L,
    kind = kind,
    applied = 0,
    skipped = skipped,
    labelArg = null,
    reversible = false,
    notUndoable = emptySet(),
)
