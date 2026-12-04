package eu.kanade.tachiyomi.data.preference

import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO -->
/**
 * Device-local state Miko keeps next to upstream's preferences. Every key is an app-state key, so
 * none of it travels in backups: it describes what happened on this device.
 *
 * Kept in its own class (not in `LibraryPreferences` / `BackupPreferences`) so the upstream
 * preference files stay untouched.
 */
class MikoAppStatePreferences(
    private val preferenceStore: PreferenceStore = Injekt.get(),
) {

    /**
     * How many titles failed in the last chapter update. 0 after a clean run; reset when a new run
     * starts. Read by the Updates screen to show its failure banner.
     */
    fun libraryUpdateFailedCount() = preferenceStore.getInt(
        Preference.appStateKey("miko_library_update_failed_count"),
        0,
    )

    /** True when every title of the last chapter update failed and the device was offline. */
    fun libraryUpdateNoConnection() = preferenceStore.getBoolean(
        Preference.appStateKey("miko_library_update_no_connection"),
        false,
    )

    /** When the last manual backup was written. Upstream only records automatic ones. */
    fun lastManualBackupTimestamp() = preferenceStore.getLong(
        Preference.appStateKey("miko_last_manual_backup_timestamp"),
        0L,
    )

    /**
     * Developer mode, unlocked with 7 taps on "Version" in About and turned off from
     * Settings → Advanced. Debug builds count as developer mode whatever this says.
     */
    fun developerMode() = preferenceStore.getBoolean(
        Preference.appStateKey("miko_developer_mode"),
        false,
    )

    /**
     * F-31: when the Updates tab was last on screen (epoch millis, 0 = never). The navigation
     * badge counts the chapters of the "Today" group fetched after this.
     */
    fun updatesLastSeenAt() = preferenceStore.getLong(
        Preference.appStateKey("miko_updates_last_seen_at"),
        0L,
    )
}
// MIKO <--
