package mihon.core.migration.migrations

import eu.kanade.domain.source.service.SourcePreferences
import mihon.core.migration.Migration
import mihon.core.migration.MigrationContext

// MIKO -->
/**
 * R1.4: a long-press in a catalog now selects instead of adding at once. Version gated migrations
 * never run on a fresh install, so this only reaches upgraded installs: if the user never chose a
 * value, the inherited quick add is written so their one-gesture add keeps working. A value the
 * user did choose is left alone.
 */
class CatalogLongPressLegacyDefaultMigration : Migration {
    override val version: Float = 4f

    override suspend fun invoke(migrationContext: MigrationContext): Boolean {
        val sourcePreferences = migrationContext.get<SourcePreferences>() ?: return false
        val preference = sourcePreferences.catalogLongPress()
        catalogLongPressToPinOnUpgrade(preference.isSet())?.let(preference::set)
        return true
    }
}

/** The value an upgrade writes: quick add while the user never picked one, nothing otherwise. */
fun catalogLongPressToPinOnUpgrade(isSet: Boolean): SourcePreferences.CatalogLongPress? =
    if (isSet) null else SourcePreferences.CatalogLongPress.QUICK_ADD
// MIKO <--
