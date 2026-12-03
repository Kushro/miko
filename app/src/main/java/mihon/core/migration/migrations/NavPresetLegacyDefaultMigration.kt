package mihon.core.migration.migrations

import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.navPresetToPinOnUpgrade
import mihon.core.migration.Migration
import mihon.core.migration.MigrationContext

// MIKO -->
/**
 * R0.13: the navigation bar default moved from `CUSTOM` (six tabs) to `STANDARD` (five). Version
 * gated migrations never run on a fresh install, so this only reaches installs upgraded from
 * Miko 1.2.0 (versionCode 3) or older: if the user never picked a preset, the old default is
 * written so their bar stays as it was. A preset the user did pick is left alone.
 */
class NavPresetLegacyDefaultMigration : Migration {
    override val version: Float = 4f

    override suspend fun invoke(migrationContext: MigrationContext): Boolean {
        val uiPreferences = migrationContext.get<UiPreferences>() ?: return false
        val preset = uiPreferences.bottomNavPreset()
        navPresetToPinOnUpgrade(preset.isSet())?.let(preset::set)
        return true
    }
}
// MIKO <--
