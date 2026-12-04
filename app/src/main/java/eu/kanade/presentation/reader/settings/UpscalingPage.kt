package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.UpscaleIndicatorStyle
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.HeadingItem
import tachiyomi.presentation.core.components.SettingsChipRow
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.components.SliderItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

@Composable
internal fun UpscalingPage(screenModel: ReaderSettingsScreenModel) {
    val preferences = screenModel.preferences
    val enhancementMode by preferences.enhancementMode().collectAsState()

    EnhancementModeSetting(preferences)

    when (enhancementMode) {
        EnhancementMode.REMOTE -> RemoteUpscalerSettings(preferences) {
            // MIKO --> R2.6: the connection check is the server section's "Save and test" now
            // MIKO <--
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 4.dp),
            ) {
                OutlinedButton(onClick = { screenModel.forceReupscale() }) {
                    Text(stringResource(MKMR.strings.reader_force_reupscale))
                }
            }
        }
        EnhancementMode.LOCAL -> LocalUpscalerSettings(preferences)
    }

    if (enhancementMode != EnhancementMode.NONE) {
        EnhanceOnDownloadSetting(preferences)

        // Page-slider notch showing how far ahead pages are upscaled (the download
        // counterpart lives in the General tab).
        CheckboxItem(
            label = stringResource(MKMR.strings.pref_show_upscale_notch),
            pref = preferences.showUpscaleNotch(),
        )

        OverlaySettings(preferences)
    }
}

@Composable
internal fun OverlaySettings(preferences: ReaderPreferences) {
    HeadingItem(stringResource(MKMR.strings.upscaling_overlay_settings))

    // MIKO --> R2.3: one indicator in two styles instead of the four variants A–D
    val indicatorStyle by preferences.upscaleIndicator().collectAsState()
    SettingsChipRow(MKMR.strings.upscaling_overlay_type) {
        listOf(
            UpscaleIndicatorStyle.OFF to stringResource(MKMR.strings.upscaling_overlay_type_off),
            UpscaleIndicatorStyle.COMPACT to stringResource(MKMR.strings.upscale_indicator_style_compact),
            UpscaleIndicatorStyle.DETAILED to stringResource(MKMR.strings.upscale_indicator_style_detailed),
        ).forEach { (value, label) ->
            FilterChip(
                selected = indicatorStyle == value,
                onClick = { preferences.upscaleIndicator().set(value) },
                label = { Text(label) },
            )
        }
    }

    if (indicatorStyle == UpscaleIndicatorStyle.OFF) return
    // MIKO <--

    val overlayPosition by preferences.enhancementOverlayPosition().collectAsState()
    SettingsChipRow(MKMR.strings.upscaling_overlay_position) {
        listOf(
            0 to stringResource(MKMR.strings.upscaling_overlay_position_bottom_start),
            1 to stringResource(MKMR.strings.upscaling_overlay_position_bottom_end),
            2 to stringResource(MKMR.strings.upscaling_overlay_position_top_start),
            3 to stringResource(MKMR.strings.upscaling_overlay_position_top_end),
        ).forEach { (value, label) ->
            FilterChip(
                selected = overlayPosition == value,
                onClick = { preferences.enhancementOverlayPosition().set(value) },
                label = { Text(label) },
            )
        }
    }

    val overlayOpacity by preferences.enhancementOverlayOpacity().collectAsState()
    SliderItem(
        value = overlayOpacity,
        valueRange = 10..100,
        label = stringResource(MKMR.strings.upscaling_overlay_opacity),
        valueString = "$overlayOpacity%",
        onChange = { preferences.enhancementOverlayOpacity().set(it) },
    )
}
