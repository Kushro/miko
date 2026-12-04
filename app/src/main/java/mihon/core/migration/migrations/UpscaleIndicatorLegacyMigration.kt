package mihon.core.migration.migrations

import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.waifu2x.UpscaleIndicatorStyle
import mihon.core.migration.Migration
import mihon.core.migration.MigrationContext

// MIKO -->
/**
 * R2.3: the four overlay variants (A bar, B counter, C panel, D ring) became one indicator in two
 * styles, on by default. Version gated migrations never run on a fresh install (which gets the
 * compact default), so this only reaches upgraded installs: when the new preference was never set,
 * the old variant is mapped once (see [UpscaleIndicatorStyle.fromLegacyOverlay]). A style the user
 * already picked is left alone.
 */
class UpscaleIndicatorLegacyMigration : Migration {
    override val version: Float = 4f

    override suspend fun invoke(migrationContext: MigrationContext): Boolean {
        val readerPreferences = migrationContext.get<ReaderPreferences>() ?: return false
        val indicator = readerPreferences.upscaleIndicator()
        upscaleIndicatorToPinOnUpgrade(indicator.isSet(), readerPreferences.enhancementOverlayType().get())
            ?.let(indicator::set)
        return true
    }
}

/** The style an upgrade writes: the mapped legacy variant while the user never picked one. */
fun upscaleIndicatorToPinOnUpgrade(isSet: Boolean, legacyOverlayType: Int): Int? =
    if (isSet) null else UpscaleIndicatorStyle.fromLegacyOverlay(legacyOverlayType)
// MIKO <--
