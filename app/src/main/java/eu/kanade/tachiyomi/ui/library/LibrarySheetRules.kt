package eu.kanade.tachiyomi.ui.library

import tachiyomi.domain.library.model.LibraryGroupType

/**
 * R4.5: the pure rules behind the library settings sheet and the covers it controls. Kept apart
 * from the composables so they are unit-tested (`LibrarySheetRulesTest`).
 */
object LibrarySheetRules {

    /** Above this many categories the tab counts are on until the user decides (C1-21). */
    const val ITEM_COUNT_DEFAULT_CATEGORIES = 5

    /**
     * "Show the number of items": what the user chose when they ever touched it, otherwise on
     * for collectors with more than [ITEM_COUNT_DEFAULT_CATEGORIES] categories. The stored value
     * is never rewritten; this only changes the answer for a preference that was never set.
     */
    fun effectiveShowItemCount(isSet: Boolean, stored: Boolean, categoryCount: Int): Boolean =
        if (isSet) stored else categoryCount > ITEM_COUNT_DEFAULT_CATEGORIES

    /** Which per-cover badges still tell covers apart on one page (C1-20). */
    data class BadgeVisibility(val source: Boolean, val language: Boolean)

    /**
     * A source (or language) badge only carries information when the page shows more than one
     * source (or language). With a single one, every cover would wear the same badge.
     */
    fun badgeVisibility(sourceIds: Collection<Long>, languages: Collection<String>): BadgeVisibility =
        BadgeVisibility(
            source = sourceIds.distinct().size > 1,
            language = languages.filter { it.isNotEmpty() }.distinct().size > 1,
        )

    /**
     * The grouping criteria offered first (C1-18 / proposal 3.1 point 7); the rest go under
     * "More criteria".
     */
    val PRIMARY_GROUP_TYPES = listOf(
        LibraryGroupType.CATEGORY,
        LibraryGroupType.SOURCE,
        LibraryGroupType.STATUS,
        LibraryGroupType.READ_PROGRESS,
        LibraryGroupType.RUIJI_TITLES,
    )

    data class GroupTypeChoices(val primary: List<LibraryGroupType>, val more: List<LibraryGroupType>)

    /**
     * Splits the [available] criteria into the short list and the folded rest, in their declared
     * order. A [selected] criterion that lives in the folded part is lifted to the short list, so
     * the current choice is always visible without unfolding.
     */
    fun splitGroupTypes(available: List<LibraryGroupType>, selected: LibraryGroupType?): GroupTypeChoices {
        val primary = available.filter { it in PRIMARY_GROUP_TYPES || it == selected }
        return GroupTypeChoices(primary = primary, more = available - primary.toSet())
    }
}
