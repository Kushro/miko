package mihon.feature.migration.list

import mihon.feature.migration.list.models.MigratingManga.SearchResult

// MIKO --> R1.9: leaving the migration list only asks "Stop migrating?" when leaving loses work.

/**
 * Whether leaving the list would throw work away: a title is still being searched, or has a
 * match waiting to be migrated. A list with only unmatched titles (or none) can be left freely.
 */
fun hasPendingMigrationWork(results: Collection<SearchResult>): Boolean =
    results.any { it == SearchResult.Searching || it is SearchResult.Success }
// MIKO <--
