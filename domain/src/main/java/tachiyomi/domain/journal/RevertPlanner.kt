package tachiyomi.domain.journal

import tachiyomi.domain.journal.model.ActionItem
import tachiyomi.domain.journal.model.ChapterLibraryState
import tachiyomi.domain.journal.model.ChapterSnapshot
import tachiyomi.domain.journal.model.MangaLibraryState
import tachiyomi.domain.journal.model.MangaSnapshot

/**
 * MIKO — decides, title by title, what undoing a journal entry may restore. Pure, so the conflict
 * rules are unit-tested without a database.
 *
 * A title is restored only when its current state still equals the entry's `after` snapshot
 * (categories compared by id **and** name, without the system category 0) and every category of
 * its `before` snapshot still exists with the same id and name. Anything else is a conflict and
 * the title is left alone: undo never overwrites a later manual edit, and never writes into a
 * category or title that reused an old id.
 */
object RevertPlanner {

    enum class ConflictReason { UNREADABLE, MISSING_TITLE, CHANGED_SINCE, MISSING_CATEGORY }

    data class Restore(val item: ActionItem, val current: MangaLibraryState, val target: MangaSnapshot)

    data class Conflict(val item: ActionItem, val reason: ConflictReason)

    data class Plan(val restores: List<Restore>, val conflicts: List<Conflict>)

    /**
     * @param current the title each item resolves to now, keyed by item id; null when neither
     *   its `manga_id` (with the same source and url) nor its (source, url) exists any more.
     * @param existingCategories current categories, id to name.
     */
    fun plan(
        items: List<ActionItem>,
        current: Map<Long, MangaLibraryState?>,
        existingCategories: Map<Long, String>,
    ): Plan {
        val restores = mutableListOf<Restore>()
        val conflicts = mutableListOf<Conflict>()
        items.forEach { item ->
            val before = item.before?.normalized()
            val after = item.after?.normalized()
            val state = current[item.id]
            when {
                before == null || after == null -> conflicts += Conflict(item, ConflictReason.UNREADABLE)
                state == null -> conflicts += Conflict(item, ConflictReason.MISSING_TITLE)
                state.snapshot() != after -> conflicts += Conflict(item, ConflictReason.CHANGED_SINCE)
                before.categories.any { existingCategories[it.id] != it.name } ->
                    conflicts += Conflict(item, ConflictReason.MISSING_CATEGORY)
                else -> restores += Restore(item, state, before)
            }
        }
        return Plan(restores, conflicts)
    }

    data class ChapterRestore(val item: ActionItem, val current: ChapterLibraryState, val target: ChapterSnapshot)

    data class ChapterPlan(val restores: List<ChapterRestore>, val conflicts: List<Conflict>)

    /**
     * The chapter version of [plan]: a chapter is restored only when its read, bookmark and
     * last-page state still equals the entry's `after`; one read or bookmarked since is left alone.
     *
     * @param current the chapter each item resolves to now (by its id hint with the same title and
     *   chapter url, else by (source, url, chapter url)), keyed by item id; null when gone.
     */
    fun planChapters(items: List<ActionItem>, current: Map<Long, ChapterLibraryState?>): ChapterPlan {
        val restores = mutableListOf<ChapterRestore>()
        val conflicts = mutableListOf<Conflict>()
        items.forEach { item ->
            val before = item.chapterBefore
            val after = item.chapterAfter
            val state = current[item.id]
            when {
                before == null || after == null -> conflicts += Conflict(item, ConflictReason.UNREADABLE)
                state == null -> conflicts += Conflict(item, ConflictReason.MISSING_TITLE)
                !state.chapter.sameState(after) -> conflicts += Conflict(item, ConflictReason.CHANGED_SINCE)
                else -> restores += ChapterRestore(item, state, before)
            }
        }
        return ChapterPlan(restores, conflicts)
    }
}
