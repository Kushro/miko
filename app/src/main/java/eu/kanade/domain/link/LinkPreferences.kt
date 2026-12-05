package eu.kanade.domain.link

import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import tachiyomi.link.LinkServerConfig
import tachiyomi.link.api.LinkScope

// MIKO --> Link: every setting of More › Link (docs/features/link/en.md).

/**
 * Settings of Miko Link. Whether Link is on and the paired devices are app state, so a backup
 * never restores a running server or a browser's token.
 */
class LinkPreferences(private val preferenceStore: PreferenceStore) {

    /** Link is on (the service is running or should be); runtime state, never backed up. */
    fun enabled() = preferenceStore.getBoolean(Preference.appStateKey("link_enabled"), false)

    /** TCP port, 1024..65535. */
    fun port() = preferenceStore.getInt("pref_link_port", LinkServerConfig.DEFAULT_PORT)

    /** Minutes without any connected browser before Link stops itself; 0 = never. */
    fun autoStopMinutes() = preferenceStore.getInt("pref_link_auto_stop_minutes", 15)

    /** Stop when the phone leaves the Wi-Fi network Link was started on. */
    fun stopOnWifiLost() = preferenceStore.getBoolean("pref_link_stop_on_wifi_lost", true)

    /** Lifetime of a pairing code in minutes (1, 2 or 5). */
    fun codeExpiryMinutes() = preferenceStore.getInt("pref_link_code_expiry_minutes", 2)

    /** Wrong pairing codes before pairing locks. */
    fun maxAttempts() = preferenceStore.getInt("pref_link_max_attempts", 5)

    /** First pairing lockout in seconds; it doubles if repeated. */
    fun lockoutSeconds() = preferenceStore.getInt("pref_link_lockout_seconds", 60)

    /** Scope newly paired devices get; changed per device afterwards. */
    fun defaultScope() = preferenceStore.getEnum("pref_link_default_scope", LinkScope.FULL)

    /** Send hidden categories (and titles only in them) to the web. */
    fun showHiddenCategories() = preferenceStore.getBoolean("pref_link_show_hidden_categories", false)

    /** Save reading progress and history from the web reader (incognito still wins). */
    fun saveProgress() = preferenceStore.getBoolean("pref_link_save_progress", true)

    /** Update trackers when a chapter is finished in the web reader. */
    fun updateTrackers() = preferenceStore.getBoolean("pref_link_update_trackers", true)

    /**
     * Paired devices as a JSON array of `tachiyomi.link.LinkPairedDevice` (token hashes only).
     * App state: excluded from backups by `PreferenceBackupCreator` (`Preference.isAppState`).
     */
    fun pairedDevices() = preferenceStore.getString(Preference.appStateKey("link_paired_devices"), "[]")

    companion object {
        val AUTO_STOP_CHOICES = listOf(5, 15, 30, 60, 0)
        val CODE_EXPIRY_CHOICES = listOf(1, 2, 5)
        const val MIN_PORT = 1024
        const val MAX_PORT = 65535
    }
}
// MIKO <--
