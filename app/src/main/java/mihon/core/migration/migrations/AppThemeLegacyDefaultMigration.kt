package mihon.core.migration.migrations

import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.appThemeToPinOnUpgrade
import mihon.core.migration.Migration
import mihon.core.migration.MigrationContext

// MIKO -->
/**
 * R4.1: the theme default moved from `MONET` ("Dynamic") to `DEFAULT` ("Original", Miko red).
 * Version gated migrations never run on a fresh install, so this only reaches installs upgraded
 * from Miko 1.2.0 (versionCode 3) or older: if the user never picked a theme, the old default is
 * written so their colours stay as they were. A theme the user did pick is left alone.
 */
class AppThemeLegacyDefaultMigration : Migration {
    override val version: Float = 4f

    override suspend fun invoke(migrationContext: MigrationContext): Boolean {
        val uiPreferences = migrationContext.get<UiPreferences>() ?: return false
        val theme = uiPreferences.appTheme()
        appThemeToPinOnUpgrade(theme.isSet())?.let(theme::set)
        return true
    }
}
// MIKO <--
