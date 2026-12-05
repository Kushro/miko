package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.UpscaleIndicatorStyle
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.HeadingItem
import tachiyomi.presentation.core.components.RadioItem
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.components.SliderItem
import tachiyomi.presentation.core.components.useSelectableCards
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

    // MIKO --> F-11: one indicator in two styles (R2.3). Three options are a connected group and
    // the four corners a radio list (DESIGN-target "Elección única": FilterChip is for
    // multi-select), beside a preview of the indicator where and how it will appear.
    val indicatorStyle by preferences.upscaleIndicator().collectAsState()
    ChoiceLabel(stringResource(MKMR.strings.upscaling_overlay_type))
    ConnectedChoiceRow(
        options = listOf(
            ChoiceOption(UpscaleIndicatorStyle.OFF, stringResource(MKMR.strings.upscaling_overlay_type_off)),
            ChoiceOption(UpscaleIndicatorStyle.COMPACT, stringResource(MKMR.strings.upscale_indicator_style_compact)),
            ChoiceOption(UpscaleIndicatorStyle.DETAILED, stringResource(MKMR.strings.upscale_indicator_style_detailed)),
        ),
        selected = indicatorStyle,
        onSelect = { preferences.upscaleIndicator().set(it) },
        modifier = Modifier.padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 4.dp),
    )

    if (indicatorStyle == UpscaleIndicatorStyle.OFF) return

    val overlayPosition by preferences.enhancementOverlayPosition().collectAsState()
    val overlayOpacity by preferences.enhancementOverlayOpacity().collectAsState()
    ChoiceLabel(stringResource(MKMR.strings.upscaling_overlay_position))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = SettingsItemsPaddings.Horizontal),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val corners = listOf(
            0 to stringResource(MKMR.strings.upscaling_overlay_position_bottom_start),
            1 to stringResource(MKMR.strings.upscaling_overlay_position_bottom_end),
            2 to stringResource(MKMR.strings.upscaling_overlay_position_top_start),
            3 to stringResource(MKMR.strings.upscaling_overlay_position_top_end),
        )
        // Selectable cards: the corners as a 2 × 2 grid laid out like the screen.
        if (useSelectableCards()) {
            IndicatorCornerCards(
                selected = overlayPosition,
                labels = corners.toMap(),
                onSelect = { preferences.enhancementOverlayPosition().set(it) },
                modifier = Modifier
                    .weight(1f)
                    .padding(start = SettingsItemsPaddings.Horizontal, end = 12.dp, top = 4.dp, bottom = 4.dp),
            )
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .selectableGroup(),
            ) {
                corners.forEach { (value, label) ->
                    RadioItem(
                        label = label,
                        selected = overlayPosition == value,
                        onClick = { preferences.enhancementOverlayPosition().set(value) },
                    )
                }
            }
        }
        UpscaleIndicatorPreview(
            style = indicatorStyle,
            position = overlayPosition,
            opacityPct = overlayOpacity,
        )
    }
    // MIKO <--

    SliderItem(
        value = overlayOpacity,
        valueRange = 10..100,
        label = stringResource(MKMR.strings.upscaling_overlay_opacity),
        valueString = "$overlayOpacity%",
        onChange = { preferences.enhancementOverlayOpacity().set(it) },
    )
}

@Composable
private fun ChoiceLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(
            start = SettingsItemsPaddings.Horizontal,
            end = SettingsItemsPaddings.Horizontal,
            top = 8.dp,
        ),
    )
}
