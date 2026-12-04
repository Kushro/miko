package eu.kanade.domain.selection

import tachiyomi.domain.journal.model.CategoryAssignment
import tachiyomi.domain.journal.model.SYSTEM_CATEGORY_ID

/*
 * MIKO — the pure part of the unified selection model (R1.4), the selection action bar (R1.5) and
 * the category sheets (R1.6). Nothing here touches Compose, Android or the database, so every rule
 * the proposal (section 2.3) states is unit-tested in `SelectionLogicTest`.
 */

// region Selection (2.3.1, 2.3.7)

/**
 * Selection after a second long-press on [targetId]: everything between the [anchorId] (the item
 * that started the selection, or the last one long-pressed) and the target, both included, in the
 * order the list shows them. Items outside the range keep their state. Without a usable anchor it
 * only adds the target.
 */
fun rangeSelection(
    orderedIds: List<Long>,
    selected: Set<Long>,
    anchorId: Long?,
    targetId: Long,
): Set<Long> {
    val from = anchorId?.let(orderedIds::indexOf) ?: -1
    val to = orderedIds.indexOf(targetId)
    if (from < 0 || to < 0) return selected + targetId
    val range = if (from <= to) from..to else to..from
    return selected + orderedIds.subList(range.first, range.last + 1)
}

/**
 * The range anchor after a tap toggled [toggledId] (B-09, report bug 7): a tap that selects makes
 * that item the anchor, so a selection started from the "Select" menu entry takes its range from
 * the last tapped title. Unselecting the anchor falls back to the last item still selected.
 */
fun anchorAfterToggle(
    currentAnchor: Long?,
    toggledId: Long,
    nowSelected: Boolean,
    remainingIds: List<Long>,
): Long? = when {
    nowSelected -> toggledId
    currentAnchor == toggledId -> remainingIds.lastOrNull()
    currentAnchor != null && currentAnchor !in remainingIds -> remainingIds.lastOrNull()
    else -> currentAnchor
}

/** "Select all" as one new set, so the screen emits one state instead of one per item. */
fun selectAllOf(visibleIds: List<Long>, selected: Set<Long>): Set<Long> = selected + visibleIds

/** "Invert selection" over the visible items; selected items that are not visible are dropped. */
fun invertSelectionOf(visibleIds: List<Long>, selected: Set<Long>): Set<Long> =
    visibleIds.filterNotTo(LinkedHashSet()) { it in selected }

// endregion

// region Category sheet (2.3.5)

/** One row of the category sheet. [MIXED] means "some of the selected titles have it". */
enum class CategoryCheck { NONE, CHECKED, MIXED }

/** The "Default" row: a title with no category rows is in it. */
const val DEFAULT_CATEGORY_ROW = SYSTEM_CATEGORY_ID

/**
 * Initial state of every row for the titles whose current categories are [perTitle]. A row is
 * [CategoryCheck.CHECKED] when every title has it, [CategoryCheck.MIXED] when only some do. The
 * "Default" row ([DEFAULT_CATEGORY_ROW]) stands for "no category". Rows absent from the map are
 * [CategoryCheck.NONE].
 */
fun categoryChecks(perTitle: List<Collection<Long>>): Map<Long, CategoryCheck> {
    if (perTitle.isEmpty()) return emptyMap()
    val sets = perTitle.map { ids ->
        ids.filterTo(HashSet()) { it != DEFAULT_CATEGORY_ROW }.ifEmpty { setOf(DEFAULT_CATEGORY_ROW) }
    }
    val counts = HashMap<Long, Int>()
    sets.forEach { set -> set.forEach { counts[it] = (counts[it] ?: 0) + 1 } }
    return counts.mapValues { (_, count) ->
        if (count == sets.size) CategoryCheck.CHECKED else CategoryCheck.MIXED
    }
}

/**
 * Next state of a row when tapped. A row that started mixed cycles through
 * mixed → checked → none → mixed, so the user can go back to "leave it as it is"; any other row
 * toggles between none and checked.
 */
fun CategoryCheck.next(initial: CategoryCheck): CategoryCheck = when (this) {
    CategoryCheck.MIXED -> CategoryCheck.CHECKED
    CategoryCheck.CHECKED -> CategoryCheck.NONE
    CategoryCheck.NONE -> if (initial == CategoryCheck.MIXED) CategoryCheck.MIXED else CategoryCheck.CHECKED
}

/**
 * Applies a tap on row [id]. "Default" excludes the real categories: checking it clears them,
 * checking a real category clears "Default", and once nothing is checked or mixed "Default" is
 * checked again (a title always ends somewhere).
 */
fun toggleCategoryRow(
    current: Map<Long, CategoryCheck>,
    initial: Map<Long, CategoryCheck>,
    id: Long,
): Map<Long, CategoryCheck> {
    val now = current[id] ?: CategoryCheck.NONE
    val next = now.next(initial[id] ?: CategoryCheck.NONE)
    val result = current.toMutableMap()
    result[id] = next
    if (next == CategoryCheck.CHECKED) {
        if (id == DEFAULT_CATEGORY_ROW) {
            result.keys.filter { it != DEFAULT_CATEGORY_ROW }.forEach { result[it] = CategoryCheck.NONE }
        } else {
            result[DEFAULT_CATEGORY_ROW] = CategoryCheck.NONE
        }
    }
    val anyReal = result.any { (key, value) -> key != DEFAULT_CATEGORY_ROW && value != CategoryCheck.NONE }
    if (!anyReal && result[DEFAULT_CATEGORY_ROW] != CategoryCheck.MIXED) {
        result[DEFAULT_CATEGORY_ROW] = CategoryCheck.CHECKED
    }
    return result
}

/**
 * What confirming the sheet writes. "Default" checked replaces every category by none; otherwise
 * checked rows are added, unchecked rows that were checked or mixed are removed, and mixed rows are
 * left as each title has them.
 */
fun sheetAssignment(
    initial: Map<Long, CategoryCheck>,
    final: Map<Long, CategoryCheck>,
): CategoryAssignment {
    if (final[DEFAULT_CATEGORY_ROW] == CategoryCheck.CHECKED) return CategoryAssignment.Replace(emptyList())
    val add = final.filter { (id, check) -> id != DEFAULT_CATEGORY_ROW && check == CategoryCheck.CHECKED }
        .keys.sorted()
    val remove = final.filter { (id, check) ->
        id != DEFAULT_CATEGORY_ROW && check == CategoryCheck.NONE &&
            (initial[id] ?: CategoryCheck.NONE) != CategoryCheck.NONE
    }.keys.sorted()
    return CategoryAssignment.Delta(add = add, remove = remove)
}

/** The category offered by "Don't ask again; always use «X»": exactly one checked, nothing mixed. */
fun alwaysUseCandidate(final: Map<Long, CategoryCheck>): Long? {
    if (final.values.any { it == CategoryCheck.MIXED }) return null
    return final.filter { it.value == CategoryCheck.CHECKED }.keys.singleOrNull()
}

/** Ids written to `miko_last_used_categories`: the checked rows, "Default" included as 0. */
fun lastUsedFrom(final: Map<Long, CategoryCheck>): Set<String> =
    final.filter { it.value == CategoryCheck.CHECKED }.keys.mapTo(LinkedHashSet()) { it.toString() }

/** Rows to preselect from `miko_last_used_categories`, dropping categories deleted since. */
fun checksFromLastUsed(lastUsed: Set<String>, existingIds: Set<Long>): Map<Long, CategoryCheck> {
    val ids = lastUsed.mapNotNull(String::toLongOrNull)
        .filter { it == DEFAULT_CATEGORY_ROW || it in existingIds }
    if (ids.isEmpty()) return emptyMap()
    return ids.associateWith { CategoryCheck.CHECKED }
}

// endregion

// region Quick add target (2.3.4)

/** Where the catalog's primary action ("Add to ‹Reading›") puts new titles. */
sealed interface QuickAddTarget {
    /** Add straight away. An empty list is "Default". */
    data class Categories(val ids: List<Long>) : QuickAddTarget

    /** No default and no memory yet: the action reads "Add…" and opens the category sheet. */
    data object Ask : QuickAddTarget
}

/**
 * `defaultCategory` first (0 = "Default", a deleted category is ignored), then the last categories
 * used in the sheet, else [QuickAddTarget.Ask]. With no user category at all there is nothing to
 * ask, as the inherited add does.
 */
fun quickAddTarget(defaultCategory: Int, lastUsed: Set<String>, userCategoryIds: Set<Long>): QuickAddTarget {
    if (userCategoryIds.isEmpty() || defaultCategory == 0) return QuickAddTarget.Categories(emptyList())
    if (defaultCategory > 0 && defaultCategory.toLong() in userCategoryIds) {
        return QuickAddTarget.Categories(listOf(defaultCategory.toLong()))
    }
    val remembered = checksFromLastUsed(lastUsed, userCategoryIds).keys
    return when {
        remembered.isEmpty() -> QuickAddTarget.Ask
        remembered == setOf(DEFAULT_CATEGORY_ROW) -> QuickAddTarget.Categories(emptyList())
        else -> QuickAddTarget.Categories(remembered.filter { it != DEFAULT_CATEGORY_ROW }.sorted())
    }
}

// endregion

// region "Move to…" (2.3.6)

/**
 * The exact "Move to…" semantics, [source] being the category of the active tab and [target] the
 * destination ([DEFAULT_CATEGORY_ROW] for "Default"):
 *
 * 1. Library shown by category: (previous − {source}) ∪ {target}.
 * 2. [source] is "Default" (titles without categories): {target}.
 * 3. [target] is "Default": previous − {source}.
 * 4. [source] is null (library grouped by something else, or a search across categories): {target}.
 *
 * The result is resolved per title inside the write transaction (`LibraryMutations.setCategories`).
 */
fun moveAssignment(source: Long?, target: Long): CategoryAssignment {
    val targetIds = if (target == DEFAULT_CATEGORY_ROW) emptyList() else listOf(target)
    return when {
        source == null -> CategoryAssignment.Replace(targetIds)
        source == DEFAULT_CATEGORY_ROW -> CategoryAssignment.Replace(targetIds)
        target == DEFAULT_CATEGORY_ROW -> CategoryAssignment.Delta(add = emptyList(), remove = listOf(source))
        else -> CategoryAssignment.Delta(add = targetIds, remove = listOf(source))
    }
}

// endregion

// region Selection action bar (2.3.4)

/** Every action a selection bar can offer; the composable maps each one to a label and an icon. */
enum class SelectionActionId {
    // Catalog surfaces
    ADD_TO_LIBRARY,
    SET_CATEGORIES,
    REMOVE_FROM_LIBRARY,

    // Library
    MOVE,
    MARK_READ,
    DOWNLOAD,
    MARK_UNREAD,
    UPDATE,
    MIGRATE,
    MERGE,
    DELETE_FROM_LIBRARY,

    /** Remove and delete the downloads: the one library removal that asks first (downloads do not come back). */
    REMOVE_AND_DELETE_DOWNLOADS,
    CLEAN_TITLES,
    COLLECT_RECOMMENDATIONS,
    ADD_TO_MANGADEX,
    RESET_INFO,

    // Chapters, Updates
    BOOKMARK,
    MARK_PREVIOUS_READ,
    BOOKMARK_TYPE,
    DELETE_DOWNLOAD,

    // History
    REMOVE_FROM_HISTORY,
}

/** The surfaces of table 2.3.4. */
enum class SelectionSurface { CATALOG, LIBRARY, CHAPTERS, UPDATES, HISTORY }

/** Which conditional actions apply to the current selection. */
data class SelectionContext(
    /** Catalog: the selection includes titles already in the library. */
    val hasSavedTitles: Boolean = false,
    /** Library: the selection has no local title, so it can be downloaded. */
    val canDownload: Boolean = true,
    /** Library: "Remove and delete downloads" applies (no local title in the selection). */
    val canDeleteDownloads: Boolean = false,
    val canCleanTitles: Boolean = false,
    val canCollectRecommendations: Boolean = false,
    val canAddToMangaDex: Boolean = false,
    val canResetInfo: Boolean = false,
    /** Chapters: exactly one chapter, so "mark previous as read" applies. */
    val singleItem: Boolean = false,
    val hasDownloaded: Boolean = false,
)

/**
 * Ordered actions of [surface], primaries first, as table 2.3.4 lists them. Conditional actions
 * that do not apply are left out; the primaries are always present (disabled when nothing applies)
 * so the bar does not shift under the finger.
 */
fun selectionActionIds(
    surface: SelectionSurface,
    context: SelectionContext = SelectionContext(),
): List<SelectionActionId> =
    buildList {
        when (surface) {
            SelectionSurface.CATALOG -> {
                add(SelectionActionId.ADD_TO_LIBRARY)
                add(SelectionActionId.SET_CATEGORIES)
                if (context.hasSavedTitles) add(SelectionActionId.REMOVE_FROM_LIBRARY)
            }
            SelectionSurface.LIBRARY -> {
                add(SelectionActionId.MOVE)
                add(SelectionActionId.SET_CATEGORIES)
                add(SelectionActionId.MARK_READ)
                if (context.canDownload) add(SelectionActionId.DOWNLOAD)
                add(SelectionActionId.MARK_UNREAD)
                add(SelectionActionId.UPDATE)
                add(SelectionActionId.MIGRATE)
                add(SelectionActionId.MERGE)
                add(SelectionActionId.DELETE_FROM_LIBRARY)
                if (context.canDeleteDownloads) add(SelectionActionId.REMOVE_AND_DELETE_DOWNLOADS)
                if (context.canCleanTitles) add(SelectionActionId.CLEAN_TITLES)
                if (context.canCollectRecommendations) add(SelectionActionId.COLLECT_RECOMMENDATIONS)
                if (context.canAddToMangaDex) add(SelectionActionId.ADD_TO_MANGADEX)
                if (context.canResetInfo) add(SelectionActionId.RESET_INFO)
            }
            SelectionSurface.CHAPTERS -> {
                add(SelectionActionId.MARK_READ)
                if (context.canDownload) add(SelectionActionId.DOWNLOAD)
                add(SelectionActionId.BOOKMARK)
                add(SelectionActionId.MARK_UNREAD)
                if (context.singleItem) add(SelectionActionId.MARK_PREVIOUS_READ)
                add(SelectionActionId.BOOKMARK_TYPE)
                if (context.hasDownloaded) add(SelectionActionId.DELETE_DOWNLOAD)
            }
            SelectionSurface.UPDATES -> {
                add(SelectionActionId.MARK_READ)
                add(SelectionActionId.DOWNLOAD)
                add(SelectionActionId.BOOKMARK)
                add(SelectionActionId.MARK_UNREAD)
                if (context.hasDownloaded) add(SelectionActionId.DELETE_DOWNLOAD)
            }
            SelectionSurface.HISTORY -> {
                add(SelectionActionId.REMOVE_FROM_HISTORY)
                add(SelectionActionId.ADD_TO_LIBRARY)
            }
        }
    }

/** How many actions each surface shows before "More" (table 2.3.4). */
fun primaryActionCount(surface: SelectionSurface): Int = when (surface) {
    SelectionSurface.CATALOG -> 2
    SelectionSurface.LIBRARY -> 4
    SelectionSurface.CHAPTERS, SelectionSurface.UPDATES -> 3
    SelectionSurface.HISTORY -> 1
}

/** Above this font scale the bar shows one action fewer so labels are not cut (C3-08). */
const val LARGE_FONT_SCALE = 1.15f

/** Visible actions and those moved to "More". */
data class ActionPlan<T>(val visible: List<T>, val overflow: List<T>)

/**
 * Bars at least this wide (dp) keep four labelled cells even with a large font: five cells of
 * 120 dp fit a 1.3× "Categories" label without cutting it (L18, tablet landscape lost "Download").
 */
const val WIDE_SELECTION_BAR_DP = 600f

/**
 * Splits [actions] into the visible ones (at most [preferred], never more than 4, 3 when
 * [fontScale] > [LARGE_FONT_SCALE] on a bar narrower than [WIDE_SELECTION_BAR_DP]) and the "More"
 * menu. [barWidthDp] is the bar's width; 0 when unknown, which counts as narrow.
 */
fun <T> planActions(actions: List<T>, preferred: Int, fontScale: Float, barWidthDp: Float = 0f): ActionPlan<T> {
    val max = if (fontScale > LARGE_FONT_SCALE && barWidthDp < WIDE_SELECTION_BAR_DP) 3 else 4
    val visibleCount = minOf(preferred, max, actions.size)
    return ActionPlan(actions.take(visibleCount), actions.drop(visibleCount))
}

// endregion
