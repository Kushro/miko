package eu.kanade.presentation.category

// MIKO --> R4.6: the pure parts of creating and deleting categories (C1-22, C1-23).

/**
 * What the "Add category" field holds once read as one name per line.
 *
 * @param names the names to create: trimmed, blank lines dropped, each once, none that exists.
 * @param alreadyExisting names typed that are already categories (they are skipped).
 */
data class CategoryNamesInput(
    val names: List<String>,
    val alreadyExisting: List<String>,
) {
    val isEmpty: Boolean get() = names.isEmpty() && alreadyExisting.isEmpty()
}

/**
 * Reads [input] as one category name per line, so pasting a list creates them all at once.
 * Comparison with [existing] is exact after trimming, as the single-name dialog always was.
 */
fun parseCategoryNames(input: String, existing: Collection<String>): CategoryNamesInput {
    val typed = input
        .split('\n', '\r')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
    val existingSet = existing.toSet()
    val (already, fresh) = typed.partition { it in existingSet }
    return CategoryNamesInput(names = fresh, alreadyExisting = already)
}

/**
 * What deleting a category does to the library.
 *
 * @param titles library titles in the category.
 * @param toDefault those of them in no other category, which end up in Default.
 */
data class CategoryDeleteImpact(val titles: Int, val toDefault: Int)

/**
 * Counts [categoryId]'s titles from each library title's category ids. A title listed twice (one
 * row per category in some queries) is counted once.
 */
fun categoryDeleteImpact(library: List<Pair<Long, List<Long>>>, categoryId: Long): CategoryDeleteImpact {
    // A title can be listed once per category: gather all its categories before filtering.
    val inCategory = library
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, lists) -> lists.flatten().toSet() }
        .filterValues { categoryId in it }
    val toDefault = inCategory.count { (_, categories) -> categories.all { it == categoryId || it == 0L } }
    return CategoryDeleteImpact(titles = inCategory.size, toDefault = toDefault)
}
// MIKO <--
