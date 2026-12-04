package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.reader.StateGlyph
import eu.kanade.presentation.reader.indicatorText
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.UpscaleDeviceCapabilities
import eu.kanade.tachiyomi.util.waifu2x.UpscaleDeviceRules
import eu.kanade.tachiyomi.util.waifu2x.progress.IndicatorState
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleProgressStore
import eu.kanade.tachiyomi.util.waifu2x.progress.activeIndicator
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.SettingRow
import tachiyomi.presentation.core.components.SettingRowControl
import tachiyomi.presentation.core.components.SettingRowDefaults
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> F-02: the quick sheet's Enhance tab as mockup 16 draws it (proposal §2.5.1, Mejora
// row): a status card with "See progress", "Mode" with three short connected buttons, the scope
// line, "Enhance this chapter again" with the page count, a divider and the link to the "Image
// enhancement" screen. Server fields are not here: criterion 2.5.5 (8), one editable home each.

@Composable
internal fun EnhanceTab(
    screenModel: ReaderSettingsScreenModel,
    onOpenProgress: () -> Unit,
    onOpenEnhancementSettings: () -> Unit,
) {
    val preferences = screenModel.preferences
    val store = remember { Injekt.get<UpscaleProgressStore>() }
    val indicatorFlow = remember(store) { store.activeIndicator() }
    val indicator by indicatorFlow.collectAsState(IndicatorState.Hidden)
    val mode by preferences.enhancementMode().collectAsState()
    val host by preferences.remoteUpscalerHost().collectAsState()
    val context = LocalContext.current

    EnhanceStatusCard(
        mode = mode,
        indicator = indicator,
        serverMissing = mode == EnhancementMode.REMOTE && host.isBlank(),
        onOpenProgress = onOpenProgress,
        onOpenEnhancementSettings = onOpenEnhancementSettings,
    )

    SheetSectionHeading(stringResource(MKMR.strings.upscale_setup_mode))
    ConnectedChoiceRow(
        options = listOf(
            ChoiceOption(EnhancementMode.NONE, stringResource(MKMR.strings.reader_sheet_enhance_mode_off)),
            ChoiceOption(EnhancementMode.LOCAL, stringResource(MKMR.strings.reader_sheet_enhance_mode_device)),
            ChoiceOption(EnhancementMode.REMOTE, stringResource(MKMR.strings.reader_sheet_enhance_mode_server)),
        ),
        selected = mode,
        onSelect = { newMode ->
            if (newMode != mode) {
                // As on the Image enhancement screen: a first on-device activation starts at the
                // device's recommended performance (read before the mode marks it activated).
                if (newMode == EnhancementMode.LOCAL) {
                    UpscaleDeviceRules.applyFirstActivationDefaults(
                        preferences,
                        UpscaleDeviceCapabilities.read(context.applicationContext),
                    )
                }
                // F-01: the bar button turns back on what was chosen here, never a default.
                if (newMode == EnhancementMode.NONE) UpscaleDeviceRules.rememberModeBeforeOff(preferences, mode)
                preferences.enhancementMode().set(newMode)
            }
        },
        modifier = Modifier.padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 4.dp),
    )
    Text(
        text = stringResource(MKMR.strings.reader_sheet_enhance_scope),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 4.dp),
    )

    if (mode != EnhancementMode.NONE) {
        EnhanceAgainRow(
            pages = screenModel.totalPages,
            onServer = mode == EnhancementMode.REMOTE,
            onConfirm = screenModel::forceReupscale,
        )
    }

    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

    val primary = MaterialTheme.colorScheme.primary
    val linkStyle = sheetIconRowStyle()
    SettingRow(
        title = stringResource(MKMR.strings.reader_image_enhancement),
        summary = stringResource(MKMR.strings.reader_sheet_enhance_configure_summary),
        control = SettingRowControl.Navigation,
        onClick = onOpenEnhancementSettings,
        style = linkStyle.copy(titleStyle = linkStyle.titleStyle.copy(color = primary)),
        leading = { Icon(Icons.Outlined.Tune, contentDescription = null, tint = primary) },
        trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null) },
    )
}

/**
 * The state first, in the indicator's own words ("Enhancing · 12 of 40" / "2 failed · about 1 min
 * 30 s left"), with the action on the right. Off, or a server mode with no address, says so; the
 * latter links to the screen where the address is written.
 */
@Composable
private fun EnhanceStatusCard(
    mode: Int,
    indicator: IndicatorState,
    serverMissing: Boolean,
    onOpenProgress: () -> Unit,
    onOpenEnhancementSettings: () -> Unit,
) {
    val notConfigured = serverMissing || indicator == IndicatorState.NotConfigured
    val text = indicatorText(indicator)
    val (title, detail) = when {
        mode == EnhancementMode.NONE -> stringResource(MKMR.strings.reader_sheet_enhance_off) to null
        notConfigured -> stringResource(MKMR.strings.upscale_indicator_not_configured) to
            stringResource(MKMR.strings.reader_sheet_enhance_no_server)
        indicator == IndicatorState.Hidden -> stringResource(MKMR.strings.reader_sheet_enhance_idle) to null
        else -> text.title to text.detail.ifBlank { null }
    }
    val isProblem = mode != EnhancementMode.NONE &&
        (notConfigured || (indicator != IndicatorState.Hidden && text.isProblem))

    Surface(
        // Batch F (mockup 16): the sheet is surfaceContainerHigh, so the card takes the next tone
        // up to show as its own rounded container
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 72.dp)
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when {
                mode == EnhancementMode.NONE || (indicator == IndicatorState.Hidden && !notConfigured) -> Icon(
                    imageVector = Icons.Outlined.Image,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
                notConfigured -> StateGlyph(IndicatorState.NotConfigured)
                else -> StateGlyph(indicator)
            }
            // One stop for TalkBack: the state; the action is the next stop.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {},
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isProblem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                if (detail != null) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            when {
                mode == EnhancementMode.NONE -> Unit
                notConfigured -> TextButton(
                    onClick = onOpenEnhancementSettings,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(MKMR.strings.upscale_progress_configure))
                }
                else -> TextButton(onClick = onOpenProgress, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(MKMR.strings.reader_sheet_enhance_progress))
                }
            }
        }
    }
}

/** Says what it costs before doing it: how many pages, and where (C2-22). */
@Composable
private fun EnhanceAgainRow(pages: Int, onServer: Boolean, onConfirm: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    val summary = if (pages > 0) {
        pluralStringResource(
            if (onServer) {
                MKMR.plurals.reader_sheet_enhance_again_server
            } else {
                MKMR.plurals.reader_sheet_enhance_again_device
            },
            pages,
            pages,
        )
    } else {
        null
    }
    SettingRow(
        title = stringResource(MKMR.strings.reader_sheet_enhance_again),
        summary = summary,
        control = SettingRowControl.Action,
        onClick = { confirm = true },
        style = sheetIconRowStyle(),
        leading = { Icon(Icons.Outlined.RestartAlt, contentDescription = null) },
    )
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(MKMR.strings.reader_sheet_enhance_again)) },
            text = {
                Text(
                    if (pages > 0) {
                        pluralStringResource(MKMR.plurals.reader_sheet_enhance_again_confirm_pages, pages, pages)
                    } else {
                        stringResource(MKMR.strings.reader_sheet_enhance_again_confirm)
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirm = false
                        onConfirm()
                    },
                ) {
                    Text(stringResource(MKMR.strings.upscale_progress_reenhance_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            },
        )
    }
}

/** A row with an icon, a title and a subtitle, inset like the rest of the sheet. */
@Composable
internal fun sheetIconRowStyle() = SettingRowDefaults.style(hasSummary = true).copy(
    rowPadding = PaddingValues(horizontal = SettingsItemsPaddings.Horizontal, vertical = 8.dp),
    slotSpacing = 24.dp,
)

/**
 * A section heading of the sheet ("Mode", "Mode and rotation", "Vertical strip"), in the primary
 * colour as the mockups draw it, with an optional scope on the right ("All series").
 */
@Composable
internal fun SheetSectionHeading(text: String, scope: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = SettingsItemsPaddings.Horizontal,
                end = SettingsItemsPaddings.Horizontal,
                top = 12.dp,
                bottom = 4.dp,
            )
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        if (scope != null) {
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = scope,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
// MIKO <--
