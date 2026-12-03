package mihon.feature.migration.list.models

import mihon.domain.migration.models.MigrationFlag

// MIKO -->
/** What the final confirmation says is about to happen. */
data class MigrationSummary(
    /** Null when several titles are migrated at once. */
    val title: String?,
    val fromSources: String,
    val toSources: String,
    val copiedData: List<MigrationFlag>,
    /** Null when downloads are kept. A lower bound: the download index may still be loading. */
    val deletedDownloads: Int?,
)
// MIKO <--
