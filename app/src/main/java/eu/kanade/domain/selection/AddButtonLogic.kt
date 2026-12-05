package eu.kanade.domain.selection

import tachiyomi.domain.journal.model.CategoryAssignment

/*
 * MIKO — annex Request 1: the catalog's "Add" button remembers where it added last. Pure rules
 * only (no Android, no Compose), unit-tested in AddButtonLogicTest; the button itself is
 * `AddDestinationButton` and the settings row `AddButtonStylePreference`.
 */

// region Style

/**
 * How the selection bar's "Add" button names its destination (annex options 1a-1f). [CLASSIC] is
 * the button as it was before Request 1: same look, same target rules (`quickAddTarget`), no
 * long-press. Every other style uses the remembered destination ([resolveAddDestination]).
 */
enum class AddButtonStyle {
    CLASSIC,

    /** 1a: "Add to Xianxia" and a "+2" pill. */
    FIRST_NAME_COUNT,

    /** 1b: the name rotates every 1.5 s; reduced motion shows 1a. */
    TELEPROMPTER,

    /** 1c: "Add to 3 categories". */
    COUNT,

    /** 1d: the first name and one colour dot per category (colour derived from the id). */
    COLOR_DOTS,

    /** 1e: split button; the chevron segment changes the destination. */
    SPLIT,

    /** 1f: "Add to" and stacked initials that fan out when a selection starts. */
    INITIALS,
    ;

    /** Whether the remembered destination, the long-press and the destination sheet apply. */
    val remembersDestination: Boolean get() = this != CLASSIC
}

/** What a fresh install gets (the annex recommendation, 1e). */
val DEFAULT_ADD_BUTTON_STYLE = AddButtonStyle.SPLIT

/**
 * The style an upgrade writes: [AddButtonStyle.CLASSIC] while the user never picked one, so the
 * button they know stays as it was; nothing when they already chose.
 */
fun addButtonStyleToPinOnUpgrade(isSet: Boolean): AddButtonStyle? = if (isSet) null else AddButtonStyle.CLASSIC

/**
 * How many actions the catalog bar shows before "More". 1e puts "Category…" under "More" (its
 * chevron already changes the destination), so only the split button stays in the bar.
 */
fun catalogPreferredVisible(style: AddButtonStyle): Int =
    if (style == AddButtonStyle.SPLIT) 1 else primaryActionCount(SelectionSurface.CATALOG)

/** Catalog actions in bar order. With 1e, "Category…" goes last so it lands under "More". */
fun catalogActionOrder(style: AddButtonStyle, ids: List<SelectionActionId>): List<SelectionActionId> =
    if (style != AddButtonStyle.SPLIT) {
        ids
    } else {
        ids.filterNot { it == SelectionActionId.SET_CATEGORIES } +
            ids.filter { it == SelectionActionId.SET_CATEGORIES }
    }

// endregion

// region Destination

/**
 * Where the button adds. [Categories.ids] are in recency order (the category marked last first)
 * and never empty; [DEFAULT_CATEGORY_ROW] alone is "Default".
 */
sealed interface AddDestination {
    data class Categories(val ids: List<Long>) : AddDestination {
        /** True when the destination is the default category. */
        val isDefault: Boolean get() = ids == listOf(DEFAULT_CATEGORY_ROW)

        /** The categories new titles get; empty is "Default". */
        val assignmentIds: List<Long> get() = ids.filter { it != DEFAULT_CATEGORY_ROW }
    }

    /** First use, or every remembered category was deleted: the button reads "Add to…". */
    data object Ask : AddDestination
}

/** `miko_add_destination` is a comma-separated list of category ids, most recent first. */
fun encodeAddDestination(ids: List<Long>): String = ids.distinct().joinToString(",")

fun decodeAddDestination(raw: String): List<Long> =
    raw.split(',').mapNotNull { it.trim().toLongOrNull() }.filter { it >= 0 }.distinct()

/**
 * The destination written after an add: exactly [chosen] (so deleted categories drop out on the
 * next add), ordered by recency: categories not in [previous] first (just marked, in [chosen]
 * order), then the ones already there in their previous order. "Default" never mixes with others.
 */
fun nextAddDestination(previous: List<Long>, chosen: Collection<Long>): List<Long> {
    val picked = chosen.distinct().let { ids ->
        if (ids.size > 1) ids.filter { it != DEFAULT_CATEGORY_ROW } else ids
    }
    if (picked.isEmpty()) return listOf(DEFAULT_CATEGORY_ROW)
    val fresh = picked.filter { it !in previous }
    val kept = previous.filter { it in picked }
    return fresh + kept
}

/** The categories an add assigns to a new title, as the destination records them. */
fun destinationIdsOf(assignment: CategoryAssignment): List<Long> =
    assignment.resolve(emptyList()).ifEmpty { listOf(DEFAULT_CATEGORY_ROW) }

/**
 * The button's destination: the remembered categories that still exist; else the explicit
 * `defaultCategory` (0 = "Default"); else [AddDestination.Ask]. With no user category at all
 * everything goes to "Default", as the inherited add does.
 */
fun resolveAddDestination(stored: List<Long>, defaultCategory: Int, userCategoryIds: Set<Long>): AddDestination {
    if (userCategoryIds.isEmpty()) return AddDestination.Categories(listOf(DEFAULT_CATEGORY_ROW))
    val existing = stored.filter { it in userCategoryIds }
    val remembered = when {
        existing.isNotEmpty() -> existing
        stored.contains(DEFAULT_CATEGORY_ROW) -> listOf(DEFAULT_CATEGORY_ROW)
        else -> emptyList()
    }
    return when {
        remembered.isNotEmpty() -> AddDestination.Categories(remembered)
        defaultCategory == 0 -> AddDestination.Categories(listOf(DEFAULT_CATEGORY_ROW))
        defaultCategory > 0 && defaultCategory.toLong() in userCategoryIds ->
            AddDestination.Categories(listOf(defaultCategory.toLong()))
        else -> AddDestination.Ask
    }
}

// endregion

// region Labels

/**
 * Full list, never abbreviated (TalkBack): "Xianxia", "Xianxia and Chinese",
 * "Xianxia, Chinese and Murim". [pair] joins the last two ("%1$s and %2$s"); [separator] the rest.
 */
fun fullNameList(names: List<String>, separator: String, pair: (String, String) -> String): String = when (names.size) {
    0 -> ""
    1 -> names.single()
    else -> pair(names.dropLast(1).joinToString(separator), names.last())
}

/**
 * Short list for the snackbar and the first-use button: up to two names, then "and N more":
 * "Xianxia and Chinese", "Xianxia, Chinese and 1 more". [more] gets the two names and the rest.
 */
fun shortNameList(
    names: List<String>,
    pair: (String, String) -> String,
    more: (first: String, second: String, rest: Int) -> String,
): String = when (names.size) {
    0 -> ""
    1 -> names.single()
    2 -> pair(names[0], names[1])
    else -> more(names[0], names[1], names.size - 2)
}

/** The pill of 1a/1e: "+2" for three categories, nothing for one; capped at "+99". */
fun extraCountLabel(total: Int): String? = when {
    total <= 1 -> null
    total - 1 > MAX_EXTRA_COUNT -> "+$MAX_EXTRA_COUNT"
    else -> "+${total - 1}"
}

private const val MAX_EXTRA_COUNT = 99

/** The disc letter of 1f: the first letter or digit, upper-cased; a symbol-only name keeps its first character. */
fun categoryInitial(name: String): String {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return "?"
    var index = 0
    while (index < trimmed.length) {
        val codePoint = trimmed.codePointAt(index)
        if (Character.isLetterOrDigit(codePoint)) {
            return String(Character.toChars(codePoint)).uppercase()
        }
        index += Character.charCount(codePoint)
    }
    return String(Character.toChars(trimmed.codePointAt(0)))
}

/** 1f shows at most three discs; more become "+N" on the third. */
const val MAX_STACKED_INITIALS = 3

/** The discs of 1f: the first initials, and the count the last disc replaces with "+N" (0 = none). */
fun stackedInitials(names: List<String>): Pair<List<String>, Int> {
    if (names.size <= MAX_STACKED_INITIALS) return names.map(::categoryInitial) to 0
    val shown = names.take(MAX_STACKED_INITIALS - 1).map(::categoryInitial)
    return shown to (names.size - shown.size)
}

/** 1d draws at most this many dots; the name and TalkBack still carry the full list. */
const val MAX_COLOR_DOTS = 5

/**
 * A stable palette index for a category: categories have no colour of their own, so one is
 * derived from the id (not the name, so renaming keeps it). Mixed with a 64-bit multiplier so
 * consecutive ids land on different colours.
 */
fun categoryColorIndex(categoryId: Long, paletteSize: Int): Int {
    require(paletteSize > 0)
    val mixed = (categoryId + 1) * -0x61c8864680b583ebL
    return Math.floorMod(mixed ushr 33, paletteSize.toLong()).toInt()
}

// endregion

// region Teleprompter (1b)

/** One name every 1.5 s, as in the annex mock. */
const val TELEPROMPTER_STEP_MS = 1_500L

/** WCAG 2.2.2: the rotation stops by itself after two full loops. */
const val TELEPROMPTER_LOOPS = 2

/**
 * The name shown at step [tick] (0 = when the selection bar appears). After [loops] full loops,
 * or with fewer than two names, it rests on the first one.
 */
fun teleprompterIndex(tick: Int, count: Int, loops: Int = TELEPROMPTER_LOOPS): Int {
    if (count <= 1 || tick <= 0 || isTeleprompterDone(tick, count, loops)) return 0
    return tick % count
}

/** Whether the rotation has ended: two loops shown (it ends back on the first name). */
fun isTeleprompterDone(tick: Int, count: Int, loops: Int = TELEPROMPTER_LOOPS): Boolean =
    count <= 1 || tick >= count * loops

/** The position marks of 1b: one per name, at most this many (the label still names the rest). */
const val MAX_TELEPROMPTER_MARKS = 6

/** Index of the lit mark for [index] when only [MAX_TELEPROMPTER_MARKS] marks are drawn. */
fun teleprompterMark(index: Int, count: Int): Int {
    val marks = count.coerceAtMost(MAX_TELEPROMPTER_MARKS)
    if (marks <= 0) return 0
    return index.coerceIn(0, count - 1).coerceAtMost(marks - 1)
}

// endregion
