// MIKO --> Link: More › Link › Link settings, every value of LinkPreferences.
package eu.kanade.presentation.more.link

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.link.LinkPreferences
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.PreferenceScaffold
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.widget.EditTextPreferenceWidget
import eu.kanade.presentation.util.LocalBackPress
import eu.kanade.tachiyomi.ui.link.rememberLinkSystemState
import eu.kanade.tachiyomi.ui.link.requestIgnoreBatteryOptimizations
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableMap
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.miko.MKMR
import tachiyomi.link.api.LinkScope
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Link settings. The server reads its values (port, code, attempts, default scope) when Link
 * starts; the backend reads hidden categories, progress and trackers live.
 */
object LinkSettingsScreen : SearchableSettings {
    private fun readResolve(): Any = LinkSettingsScreen

    /** Wrong codes before the lockout. */
    private val MAX_ATTEMPTS_CHOICES = listOf(3, 5, 10)

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes(): StringResource = MKMR.strings.link_settings_title

    /** Pushed from the Link screen, outside the Settings navigator: the up arrow pops it. */
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val handleBack = LocalBackPress.current
        PreferenceScaffold(
            titleRes = getTitleRes(),
            onBackPressed = {
                if (handleBack != null) handleBack() else navigator.pop()
            },
            itemsProvider = { getPreferences() },
        )
    }

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val preferences = remember { Injekt.get<LinkPreferences>() }
        val system = rememberLinkSystemState()
        // Like the inherited settings screens, no row has a leading icon; values go in the summary
        // (SettingRowControl.Navigation), with the prototype's hint after them.
        return listOfNotNull(
            connectionGroup(context, preferences),
            pairingGroup(preferences),
            libraryGroup(preferences),
            batteryGroup(context, system.batteryRestricted),
        )
    }

    @Composable
    private fun connectionGroup(context: Context, preferences: LinkPreferences): Preference.PreferenceGroup {
        val portPref = preferences.port()
        val port by portPref.collectAsState()
        val portTitle = stringResource(MKMR.strings.link_settings_port)
        val portSummary = stringResource(
            MKMR.strings.link_settings_port_summary,
            LinkPreferences.MIN_PORT,
            LinkPreferences.MAX_PORT,
        )
        return Preference.PreferenceGroup(
            title = stringResource(MKMR.strings.link_settings_connection),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.CustomPreference(title = portTitle) {
                    EditTextPreferenceWidget(
                        title = portTitle,
                        // The widget formats "%s" with the value.
                        subtitle = "%s · " + portSummary.replace("%", "%%"),
                        icon = null,
                        value = port.toString(),
                        onConfirm = { text ->
                            val value = text.trim().toIntOrNull()
                            if (value == null || value !in LinkPreferences.MIN_PORT..LinkPreferences.MAX_PORT) {
                                context.toast(context.stringResource(MKMR.strings.link_settings_port_invalid))
                                false
                            } else {
                                portPref.set(value)
                                true
                            }
                        },
                    )
                },
                Preference.PreferenceItem.ListPreference(
                    preference = preferences.autoStopMinutes(),
                    entries = LinkPreferences.AUTO_STOP_CHOICES
                        .associateWith { minutes ->
                            if (minutes == 0) {
                                stringResource(MKMR.strings.link_settings_never)
                            } else {
                                stringResource(MKMR.strings.link_settings_minutes, minutes)
                            }
                        }
                        .toImmutableMap(),
                    title = stringResource(MKMR.strings.link_settings_auto_stop),
                    subtitle = "%s · " + stringResource(MKMR.strings.link_settings_auto_stop_summary)
                        .replace("%", "%%"),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = preferences.stopOnWifiLost(),
                    title = stringResource(MKMR.strings.link_settings_stop_on_wifi_lost),
                    subtitle = stringResource(MKMR.strings.link_settings_stop_on_wifi_lost_summary),
                ),
            ),
        )
    }

    @Composable
    private fun pairingGroup(preferences: LinkPreferences): Preference.PreferenceGroup {
        val lockout = remember { preferences.lockoutSeconds().get() }
        return Preference.PreferenceGroup(
            title = stringResource(MKMR.strings.link_settings_pairing),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.ListPreference(
                    preference = preferences.codeExpiryMinutes(),
                    entries = LinkPreferences.CODE_EXPIRY_CHOICES
                        .associateWith { stringResource(MKMR.strings.link_settings_minutes, it) }
                        .toImmutableMap(),
                    title = stringResource(MKMR.strings.link_settings_code_expiry),
                    subtitle = "%s · " + stringResource(MKMR.strings.link_settings_code_expiry_summary)
                        .replace("%", "%%"),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = preferences.maxAttempts(),
                    entries = MAX_ATTEMPTS_CHOICES
                        .associateWith { pluralStringResource(MKMR.plurals.link_settings_attempts, it, it) }
                        .toImmutableMap(),
                    title = stringResource(MKMR.strings.link_settings_max_attempts),
                    subtitle = "%s · " + stringResource(MKMR.strings.link_settings_lockout_summary, lockout)
                        .replace("%", "%%"),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = preferences.defaultScope(),
                    entries = mapOf(
                        LinkScope.FULL to stringResource(MKMR.strings.link_scope_full),
                        LinkScope.READ_ONLY to stringResource(MKMR.strings.link_scope_read_only),
                    ).toImmutableMap(),
                    title = stringResource(MKMR.strings.link_settings_default_scope),
                    subtitle = "%s · " + stringResource(MKMR.strings.link_settings_default_scope_summary)
                        .replace("%", "%%"),
                ),
                Preference.PreferenceItem.InfoPreference(
                    title = stringResource(MKMR.strings.link_settings_next_start),
                ),
            ),
        )
    }

    @Composable
    private fun libraryGroup(preferences: LinkPreferences): Preference.PreferenceGroup {
        val showHidden by preferences.showHiddenCategories().collectAsState()
        return Preference.PreferenceGroup(
            title = stringResource(MKMR.strings.link_settings_library),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = preferences.showHiddenCategories(),
                    title = stringResource(MKMR.strings.link_settings_show_hidden),
                    subtitle = stringResource(
                        if (showHidden) {
                            MKMR.strings.link_settings_show_hidden_summary_on
                        } else {
                            MKMR.strings.link_settings_show_hidden_summary
                        },
                    ),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = preferences.saveProgress(),
                    title = stringResource(MKMR.strings.link_settings_save_progress),
                    subtitle = stringResource(MKMR.strings.link_settings_save_progress_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = preferences.updateTrackers(),
                    title = stringResource(MKMR.strings.link_settings_update_trackers),
                    subtitle = stringResource(MKMR.strings.link_settings_update_trackers_summary),
                ),
            ),
        )
    }

    /** The same warning card as the Link screen, only while Android may stop Link in the background. */
    @Composable
    private fun batteryGroup(context: Context, restricted: Boolean): Preference.PreferenceGroup? {
        if (!restricted) return null
        val text = stringResource(MKMR.strings.link_warning_battery)
        return Preference.PreferenceGroup(
            title = stringResource(MKMR.strings.link_settings_battery),
            preferenceItems = persistentListOf(
                // The title is what settings search finds; the card draws it.
                Preference.PreferenceItem.CustomPreference(title = text) {
                    LinkWarningCard(
                        icon = Icons.Outlined.BatteryAlert,
                        text = text,
                        action = stringResource(MKMR.strings.link_warning_battery_action),
                        onAction = { context.requestIgnoreBatteryOptimizations() },
                    )
                },
            ),
        )
    }
}
// MIKO <--
