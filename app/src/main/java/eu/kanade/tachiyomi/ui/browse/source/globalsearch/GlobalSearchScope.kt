package eu.kanade.tachiyomi.ui.browse.source.globalsearch

// MIKO --> R1.8: which sources a global search covers. Pure, so the rules are unit tested.

/**
 * The source filter a search starts with.
 *
 * A filter the user picked ([saved], i.e. `global_search_pinned_toggle_state` was written) always
 * wins. Without one, the search follows the active source preset if it still exists, else the
 * pinned sources, and searches every source only when neither exists. Searching every source is
 * an explicit choice: the "All" chip.
 */
fun resolveSourceFilter(
    saved: SourceFilter?,
    activePreset: String,
    presets: Collection<String>,
    hasPinnedSources: Boolean,
): SourceFilter = when {
    saved != null -> saved
    activePreset.isNotEmpty() && activePreset in presets -> SourceFilter.Preset(activePreset)
    hasPinnedSources -> SourceFilter.PinnedOnly
    else -> SourceFilter.All
}

/**
 * What to do with the per-source queries when the scope of a search is (re)applied.
 *
 * @property cancel sources whose running query must stop: they fell out of the scope, or the
 *   query text changed.
 * @property launch sources to query now, in scope order.
 */
data class SearchScopePlan(
    val cancel: Set<Long>,
    val launch: List<Long>,
)

/**
 * Plans a search over [scope] (source ids, in display order) given the [previous] results.
 *
 * With the same query, results already in [previous] are reused and queries still running for
 * sources that stay in scope keep running; only the sources that left the scope are cancelled.
 * With a new query everything running is cancelled and every source in scope is queried again.
 * A source outside [scope] is never launched.
 */
fun planSearchScope(
    scope: List<Long>,
    previous: Map<Long, SearchItemResult>,
    sameQuery: Boolean,
): SearchScopePlan {
    val running = previous.filterValues { it == SearchItemResult.Loading }.keys
    if (!sameQuery) return SearchScopePlan(cancel = running, launch = scope.distinct())
    val inScope = scope.toSet()
    return SearchScopePlan(
        cancel = running - inScope,
        launch = scope.distinct().filter { it !in previous },
    )
}

/** Sources whose last query failed, which "Retry failed" queries again. */
fun failedSourceIds(results: Map<Long, SearchItemResult>): List<Long> =
    results.filterValues { it is SearchItemResult.Error }.keys.toList()
// MIKO <--
