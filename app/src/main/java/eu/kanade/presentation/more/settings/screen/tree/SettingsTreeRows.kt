package eu.kanade.presentation.more.settings.screen.tree

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.more.settings.LocalPreferenceHighlighted
import eu.kanade.presentation.more.settings.LocalPreferenceMinHeight
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.data.CreateBackupScreen
import eu.kanade.presentation.more.settings.screen.data.RestoreBackupScreen
import eu.kanade.presentation.more.settings.widget.NavPresetPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TitleFontSize
import eu.kanade.presentation.more.settings.widget.highlightBackground
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreJob
import eu.kanade.tachiyomi.data.sync.SyncManager
import eu.kanade.tachiyomi.util.system.DeviceUtil
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.SettingRow
import tachiyomi.presentation.core.components.SettingRowControl
import tachiyomi.presentation.core.components.SettingRowDefaults
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> R3.3 leftovers: rows the tree draws differently from the inherited screens.

/** Title id of Data's backup actions row (a custom widget titled "Backup", no preference key). */
internal const val ROW_BACKUP_ACTIONS = "title:label_backup"

/** Title id of Data's "Sync now" row (no preference key). */
internal const val ROW_SYNC_NOW = "title:pref_sync_now"

internal const val KEY_THEME_COVER_BASED = "pref_theme_cover_based_key"
internal const val KEY_THEME_COVER_BASED_STYLE = "pref_theme_cover_based_style_key"
internal const val KEY_CUSTOM_THEME_STYLE = "pref_custom_theme_style_key"
internal const val KEY_NAV_PRESET = "pref_bottom_nav_preset"
internal const val KEY_WEBDAV_URL = "connection_webdav_url"
internal const val KEY_WEBDAV_USERNAME = "connection_webdav_username"
internal const val KEY_WEBDAV_FOLDER = "connection_webdav_folder"

/** Title id of Data's WebDAV password row (a text row that opens a dialog, no preference key). */
internal const val ROW_WEBDAV_PASSWORD = "title:pref_webdav_password"

/**
 * Rows of merged screens that the tree replaces, by row id (stored key or title id). The
 * inherited screens are left as they are; the replacement keeps the row's place, page and
 * stored value, and the settings search indexes the new title because it reads the same
 * sections.
 *
 * - C3-26: "Create backup" and "Restore" as a filled and a tonal button, not a segmented button.
 * - C3-36: "Sync now" stays visible but disabled, with the reason, until the WebDAV address is
 *   usable.
 * - C3-40: "Cover colors" / "Color style", and the custom theme's style no longer repeats
 *   "Custom theme".
 * - C3-41: the navigation bar layout dialog lists name and tabs on two lines.
 * - The four WebDAV rows say their title and summary through MKMR: the inherited KMR strings
 *   have no Spanish summary (and no Spanish address or folder title), so the page mixed languages.
 */
@Composable
internal fun settingsTreeRowOverrides(): Map<String, (SettingsRow) -> SettingsRow> {
    val coverColors = stringResource(MKMR.strings.pref_cover_colors)
    val coverColorsStyle = stringResource(MKMR.strings.pref_cover_colors_style)
    val customThemeStyle = stringResource(MKMR.strings.pref_custom_theme_style_row)
    val syncNowGuard = syncNowGuard()
    val webDavUrl = stringResource(MKMR.strings.sync_webdav_url) to
        stringResource(MKMR.strings.sync_webdav_url_summary)
    val webDavUsername = stringResource(MKMR.strings.sync_webdav_username) to
        stringResource(MKMR.strings.sync_webdav_username_summary)
    val webDavPassword = stringResource(MKMR.strings.sync_webdav_password) to
        stringResource(MKMR.strings.sync_webdav_password_summary)
    val webDavFolder = stringResource(MKMR.strings.sync_webdav_folder) to
        stringResource(MKMR.strings.sync_webdav_folder_summary)
    return mapOf(
        KEY_THEME_COVER_BASED to { row -> row.retitled(coverColors) },
        KEY_THEME_COVER_BASED_STYLE to { row -> row.retitled(coverColorsStyle) },
        KEY_CUSTOM_THEME_STYLE to { row -> row.retitled(customThemeStyle) },
        KEY_NAV_PRESET to { row -> navPresetRow(row) },
        ROW_BACKUP_ACTIONS to { row -> backupActionsRow(row) },
        ROW_SYNC_NOW to syncNowGuard,
        KEY_WEBDAV_URL to { row -> row.relabeled(webDavUrl) },
        KEY_WEBDAV_USERNAME to { row -> row.relabeled(webDavUsername) },
        ROW_WEBDAV_PASSWORD to { row -> row.relabeled(webDavPassword) },
        KEY_WEBDAV_FOLDER to { row -> row.relabeled(webDavFolder) },
    )
}

/** Title ids of the keyless rows [settingsTreeRowOverrides] replaces, by their shown title. */
@Composable
internal fun settingsTreeRowTitleIds(): Map<String, String> = mapOf(
    stringResource(MR.strings.label_backup) to ROW_BACKUP_ACTIONS,
    stringResource(SYMR.strings.pref_sync_now) to ROW_SYNC_NOW,
    stringResource(KMR.strings.pref_webdav_password) to ROW_WEBDAV_PASSWORD,
)

@Suppress("UNCHECKED_CAST")
private fun SettingsRow.retitled(title: String): SettingsRow = when (this) {
    is Preference.PreferenceItem.SwitchPreference -> copy(title = title)
    is Preference.PreferenceItem.ListPreference<*> -> copy(title = title)
    is Preference.PreferenceItem.TextPreference -> copy(title = title)
    else -> this
} as SettingsRow

/** Title and summary of a text or edit-text row; any other kind stays as it is. */
private fun SettingsRow.relabeled(label: Pair<String, String>): SettingsRow = when (this) {
    is Preference.PreferenceItem.EditTextPreference -> copy(title = label.first, subtitle = label.second)
    is Preference.PreferenceItem.TextPreference -> copy(title = label.first, subtitle = label.second)
    else -> this
}

private fun navPresetRow(row: SettingsRow): SettingsRow {
    if (row !is Preference.PreferenceItem.ListPreference<*>) return row
    val title = row.title
    return Preference.PreferenceItem.CustomPreference(title = title) {
        val preference = remember { Injekt.get<UiPreferences>().bottomNavPreset() }
        val value by preference.collectAsState()
        NavPresetPreferenceWidget(title = title, value = value, onValueChange = preference::set)
    }
}

private fun backupActionsRow(row: SettingsRow): SettingsRow {
    // Only the custom widget titled "Backup"; any other row with that title stays as it is.
    if (row !is Preference.PreferenceItem.CustomPreference) return row
    return Preference.PreferenceItem.CustomPreference(title = row.title) { BackupActions() }
}

/** C3-36: while WebDAV is the sync service and its address is not usable, "Sync now" says why. */
@Composable
private fun syncNowGuard(): (SettingsRow) -> SettingsRow {
    val syncPreferences = remember { Injekt.get<SyncPreferences>() }
    val service by syncPreferences.syncService().collectAsState()
    val url by syncPreferences.webDavUrl().collectAsState()
    val reason = stringResource(MKMR.strings.sync_now_needs_server)
    val blocked = isSyncNowBlocked(
        isWebDav = SyncManager.SyncService.fromInt(service) == SyncManager.SyncService.WEB_DAV,
        url = url,
    )
    return { row ->
        if (blocked && row is Preference.PreferenceItem.TextPreference) blockedSyncNowRow(row, reason) else row
    }
}

/**
 * "Sync now" drawn disabled with its reason. Not `TextPreference(enabled = false)`: the inherited
 * `StatusWrapper` hides a disabled item, which made the row vanish instead of explaining itself.
 */
private fun blockedSyncNowRow(row: Preference.PreferenceItem.TextPreference, reason: String): SettingsRow =
    Preference.PreferenceItem.CustomPreference(title = row.title) {
        SettingRow(
            title = row.title,
            modifier = Modifier.highlightBackground(LocalPreferenceHighlighted.current),
            summary = row.subtitle,
            control = SettingRowControl.Action,
            onClick = row.onClick,
            enabled = false,
            disabledReason = reason,
            style = SettingRowDefaults.preferenceStyle(
                minHeight = LocalPreferenceMinHeight.current,
                titleStyle = MaterialTheme.typography.titleLarge.copy(fontSize = TitleFontSize),
            ),
        )
    }

/**
 * C3-26: the two backup actions as buttons, "Create backup" filled and "Restore" tonal, side by
 * side and one line each. The restore checks are the ones of the inherited row.
 */
@Composable
private fun BackupActions() {
    val context = LocalContext.current
    val navigator = LocalNavigator.currentOrThrow
    val chooseBackup = rememberLauncherForActivityResult(
        object : ActivityResultContracts.GetContent() {
            override fun createIntent(context: Context, input: String): Intent {
                val intent = super.createIntent(context, input)
                return Intent.createChooser(intent, context.stringResource(MR.strings.file_select_backup))
            }
        },
    ) {
        if (it == null) {
            context.toast(MR.strings.file_null_uri_error)
            return@rememberLauncherForActivityResult
        }
        navigator.push(RestoreBackupScreen(it.toString()))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = { navigator.push(CreateBackupScreen()) },
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        ) {
            BackupActionLabel(icon = Icons.Outlined.Backup, text = stringResource(MKMR.strings.backup_action_create))
        }
        FilledTonalButton(
            onClick = {
                if (!BackupRestoreJob.isRunning(context)) {
                    if (DeviceUtil.isMiui && DeviceUtil.isMiuiOptimizationDisabled()) {
                        context.toast(MR.strings.restore_miui_warning)
                    }
                    // No need to catch: the intent is wrapped in a chooser.
                    chooseBackup.launch("*/*")
                } else {
                    context.toast(MR.strings.restore_in_progress)
                }
            },
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        ) {
            BackupActionLabel(
                icon = Icons.Outlined.SettingsBackupRestore,
                text = stringResource(MKMR.strings.backup_action_restore),
            )
        }
    }
}

@Composable
private fun BackupActionLabel(icon: ImageVector, text: String) {
    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
    Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
    Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
// MIKO <--
