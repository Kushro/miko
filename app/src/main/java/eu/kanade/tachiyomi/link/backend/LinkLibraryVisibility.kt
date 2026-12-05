// MIKO --> Link: the hidden-categories rule of api.md, as a pure snapshot.
package eu.kanade.tachiyomi.link.backend

import tachiyomi.domain.category.model.Category

/**
 * What the web may see of the library, for one request. Build it per request from the live
 * `LinkPreferences.showHiddenCategories()` value and the current categories.
 *
 * - With [showHidden] on, everything is visible.
 * - Otherwise hidden categories are never sent, a library title whose only categories are hidden
 *   is never sent (404 by id), and hidden category ids in a request are 404.
 * - A title outside the library (a search hit) is always visible: its category rows are orphans.
 * - A library title with no category row lives in "Default" ([Category.UNCATEGORIZED_ID]); it is
 *   hidden only if that category itself is hidden.
 */
class LinkLibraryVisibility(
    val showHidden: Boolean,
    categories: List<Category>,
) {

    /** Every known category id (the system one included when the repository returns it). */
    val allCategoryIds: Set<Long> = categories.mapTo(mutableSetOf()) { it.id }

    /** Ids of categories the web must not see. Empty when [showHidden] is on. */
    val hiddenCategoryIds: Set<Long> =
        if (showHidden) emptySet() else categories.filter { it.hidden }.mapTo(mutableSetOf()) { it.id }

    /** Visible user (non-system) categories: the set a reorder or "set categories" works on. */
    val visibleUserCategoryIds: Set<Long> = categories
        .filter { !it.isSystemCategory && it.id !in hiddenCategoryIds }
        .mapTo(mutableSetOf()) { it.id }

    fun isCategoryVisible(categoryId: Long): Boolean = categoryId !in hiddenCategoryIds

    /**
     * Whether a title may be sent. [categoryIds] are its category rows; an empty list (or only
     * [Category.UNCATEGORIZED_ID]) means "Default".
     */
    fun isMangaVisible(favorite: Boolean, categoryIds: Collection<Long>): Boolean {
        if (showHidden || !favorite) return true
        val effective = categoryIds.ifEmpty { listOf(Category.UNCATEGORIZED_ID) }
        return effective.any { isCategoryVisible(it) }
    }

    /** The memberships of a title the web may see, in the given order. */
    fun visibleCategoryIds(categoryIds: Collection<Long>): List<Long> = categoryIds.filter { isCategoryVisible(it) }

    /** The memberships the web cannot see and every write must keep. */
    fun hiddenCategoryIdsOf(categoryIds: Collection<Long>): List<Long> = categoryIds.filter { it in hiddenCategoryIds }

    /**
     * True when every id of a request names a category the web may address: it exists and is not
     * hidden. [Category.UNCATEGORIZED_ID] is accepted and means "no category".
     */
    fun areRequestCategoriesValid(categoryIds: Collection<Long>): Boolean = categoryIds.all {
        it == Category.UNCATEGORIZED_ID || (it in allCategoryIds && isCategoryVisible(it))
    }
}
// MIKO <--
