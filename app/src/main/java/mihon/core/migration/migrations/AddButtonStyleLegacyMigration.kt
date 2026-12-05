package mihon.core.migration.migrations

import eu.kanade.domain.selection.addButtonStyleToPinOnUpgrade
import eu.kanade.domain.ui.UiPreferences
import mihon.core.migration.Migration
import mihon.core.migration.MigrationContext

// MIKO -->
/**
 * Annex Request 1: the catalog's "Add" button defaults to the split button (1e). Version gated
 * migrations never run on a fresh install, so this only reaches upgraded installs: if the user
 * never picked a style, "Classic" is written so the button they know stays as it was. A style the
 * user did pick is left alone. Version 5: 1.3.0 (versionCode 4) shipped without this preference.
 */
class AddButtonStyleLegacyMigration : Migration {
    override val version: Float = 5f

    override suspend fun invoke(migrationContext: MigrationContext): Boolean {
        val uiPreferences = migrationContext.get<UiPreferences>() ?: return false
        val style = uiPreferences.addButtonStyle()
        addButtonStyleToPinOnUpgrade(style.isSet())?.let(style::set)
        return true
    }
}
// MIKO <--
