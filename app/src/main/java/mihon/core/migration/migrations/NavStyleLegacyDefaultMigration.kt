package mihon.core.migration.migrations

import eu.kanade.domain.ui.NavStylePreferences
import eu.kanade.domain.ui.model.navStyleToPinOnUpgrade
import mihon.core.migration.Migration
import mihon.core.migration.MigrationContext

// MIKO -->
/**
 * Annex request 2: fresh installs start with the section button (2E). Version gated migrations
 * never run on a fresh install, so this only reaches upgraded installs: if the user never picked a
 * navigation style, "Classic" is written so the bar or rail they know stays. A style the user did
 * pick is left alone.
 *
 * Version 5 is the first versionCode after 1.3.0 (versionCode 4). The release that ships this
 * must raise `versionCode` to at least 5, or the migration never runs.
 */
class NavStyleLegacyDefaultMigration : Migration {
    override val version: Float = 5f

    override suspend fun invoke(migrationContext: MigrationContext): Boolean {
        val preferences = migrationContext.get<NavStylePreferences>() ?: return false
        val style = preferences.navStyle()
        navStyleToPinOnUpgrade(style.isSet())?.let(style::set)
        return true
    }
}
// MIKO <--
