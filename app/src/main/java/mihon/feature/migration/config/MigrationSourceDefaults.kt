package mihon.feature.migration.config

// MIKO --> R1.9: which sources the migration picker starts with. Pure, so it is unit tested.

/**
 * Whether [sourceId] starts selected in the migration source picker.
 *
 * A selection the user saved (`migration_sources`) always wins. Without one, the picker follows the
 * active source preset, then the pinned sources. With neither it starts empty: preselecting every
 * enabled source (hundreds with the built-in parsers) made picking one target a chore.
 */
fun isInitiallySelectedForMigration(
    sourceId: Long,
    savedSources: Collection<Long>,
    activePresetSources: Set<Long>,
    pinnedSources: Collection<Long>,
): Boolean = when {
    savedSources.isNotEmpty() -> sourceId in savedSources
    activePresetSources.isNotEmpty() -> sourceId in activePresetSources
    pinnedSources.isNotEmpty() -> sourceId in pinnedSources
    else -> false
}
// MIKO <--
