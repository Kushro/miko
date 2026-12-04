package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.LocalUpscaleSizing
import eu.kanade.tachiyomi.util.waifu2x.RemoteUpscaleStrategy
import eu.kanade.tachiyomi.util.waifu2x.UpscaleModels
import tachiyomi.core.common.preference.Preference
import tachiyomi.i18n.miko.MKMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.HeadingItem
import tachiyomi.presentation.core.components.SettingsChipRow
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.mikoColors
import tachiyomi.presentation.core.util.collectAsState

// KMK -->
/** Success colour shared by the upscaling status UI. */
// MIKO --> R4.1: the theme's success role; #4CAF50 gave 2.15:1 on the sheet (C2-11).
internal val UpscalingSuccessColor: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.mikoColors.success
// MIKO <--

// MIKO --> R4.8: every chip here is a 48 dp target; they measured 37 dp on the phone (C3-46).
private val ChipTarget = Modifier.heightIn(min = 48.dp)
// MIKO <--

/**
 * Shared upscaling configuration controls, used by both the reader sheet tab
 * ([UpscalingPage]) and the Upscaling Hub settings screen. Each composable reads and
 * writes the same [ReaderPreferences], so both entry points always stay in sync.
 */
@Composable
internal fun EnhancementModeSetting(preferences: ReaderPreferences) {
    val enhancementMode by preferences.enhancementMode().collectAsState()
    SettingsChipRow(MKMR.strings.reader_enhancement_mode) {
        listOf(
            EnhancementMode.NONE to stringResource(MKMR.strings.reader_enhancement_none),
            EnhancementMode.LOCAL to stringResource(MKMR.strings.reader_enhancement_live),
            EnhancementMode.REMOTE to stringResource(MKMR.strings.reader_enhancement_remote),
        ).forEach { (value, label) ->
            FilterChip(
                modifier = ChipTarget,
                selected = enhancementMode == value,
                onClick = { preferences.enhancementMode().set(value) },
                label = { Text(label) },
            )
        }
    }
}

/**
 * Remote mode controls: strategy, server host/port and preload window.
 * [extraContent] renders between the server fields and the preload chips — the reader
 * tab injects its connection-check and force-reupscale rows there.
 */
@Composable
internal fun RemoteUpscalerSettings(
    preferences: ReaderPreferences,
    extraContent: @Composable () -> Unit = {},
) {
    val remoteStrategy by preferences.remoteUpscaleStrategy().collectAsState()
    SettingsChipRow(MKMR.strings.reader_remote_strategy) {
        listOf(
            RemoteUpscaleStrategy.IMAGE to stringResource(MKMR.strings.reader_remote_strategy_image),
            RemoteUpscaleStrategy.BATCH_IMAGE to stringResource(MKMR.strings.reader_remote_strategy_batch_image),
            RemoteUpscaleStrategy.URL to stringResource(MKMR.strings.reader_remote_strategy_url),
            RemoteUpscaleStrategy.BATCH_URL to stringResource(MKMR.strings.reader_remote_strategy_batch_url),
        ).forEach { (value, label) ->
            FilterChip(
                modifier = ChipTarget,
                selected = remoteStrategy == value,
                onClick = { preferences.remoteUpscaleStrategy().set(value) },
                label = { Text(label) },
            )
        }
    }
    SettingsInfoText(MKMR.strings.reader_remote_strategy_summary)
    SettingsInfoText(MKMR.strings.reader_remote_upscaler_model_info)

    // MIKO --> R2.6: validated fields saved by "Save and test" instead of on every keystroke,
    // with a result row in words (the reader showed a bare red "!", UPS-30)
    val scope = rememberCoroutineScope()
    val form = remember(preferences) { UpscaleServerForm(preferences, scope) }
    UpscaleServerSection(form)
    // MIKO <--

    extraContent()

    PagePreloadSetting(preferences)
}

/** Local (on-device NCNN) mode controls: model, denoise, scale, preload, GPU and resolution. */
@Composable
internal fun LocalUpscalerSettings(
    preferences: ReaderPreferences,
    // MIKO --> R2.6: the Image enhancement screen shows the preload as a value row elsewhere and
    // marks the performance this device should use
    showPreload: Boolean = true,
    recommendedPerformance: Int? = null,
    // MIKO <--
) {
    val realCuganModel by preferences.realCuganModel().collectAsState()

    SettingsChipRow(MKMR.strings.reader_model) {
        UpscaleModels.names.forEachIndexed { index, name ->
            FilterChip(
                modifier = ChipTarget,
                selected = realCuganModel == index,
                onClick = { preferences.realCuganModel().set(index) },
                label = { Text(name) },
            )
        }
    }

    DenoiseLevelSetting(preferences, realCuganModel)
    ScaleFactorSetting(preferences, realCuganModel)
    if (/* MIKO --> */showPreload/* MIKO <-- */) PagePreloadSetting(preferences)
    PerformanceModeSetting(preferences/* MIKO --> */, recommendedPerformance/* MIKO <-- */)
    TargetResolutionSetting(preferences)
}

@Composable
private fun DenoiseLevelSetting(preferences: ReaderPreferences, model: Int) {
    // Real-ESRGAN and Real-CUGAN Nose have no denoise parameter.
    val levels = when (model) {
        UpscaleModels.REAL_CUGAN_PRO -> listOf(
            0 to stringResource(MKMR.strings.reader_none),
            3 to "3x",
            4 to stringResource(MKMR.strings.reader_conservative),
        )
        UpscaleModels.WAIFU2X -> listOf(0 to "1x", 1 to "2x", 2 to "3x")
        UpscaleModels.WAIFU2X_FAST -> listOf(
            0 to stringResource(MKMR.strings.reader_none),
            1 to "1x",
            2 to "2x",
            3 to "3x",
        )
        UpscaleModels.REAL_CUGAN_SE -> listOf(
            0 to stringResource(MKMR.strings.reader_none),
            1 to "1x",
            2 to "2x",
            3 to "3x",
            4 to stringResource(MKMR.strings.reader_conservative),
        )
        else -> return
    }

    val realCuganNoiseLevel by preferences.realCuganNoiseLevel().collectAsState()
    SettingsChipRow(MKMR.strings.reader_denoise_level) {
        levels.forEach { (value, name) ->
            FilterChip(
                modifier = ChipTarget,
                selected = realCuganNoiseLevel == value,
                onClick = { preferences.realCuganNoiseLevel().set(value) },
                label = { Text(name) },
            )
        }
    }
}

@Composable
private fun ScaleFactorSetting(preferences: ReaderPreferences, model: Int) {
    // MIKO --> one table for the chips and for what really runs: a scale stored for another
    // model (4x, then Pro) shows the scale that will be used instead of no chip at all.
    val scales = UpscaleModels.supportedScales(model)

    val realCuganScale by preferences.realCuganScale().collectAsState()
    val effectiveScale = UpscaleModels.effectiveScale(model, realCuganScale)
    SettingsChipRow(MKMR.strings.reader_scale_factor) {
        if (scales.size == 1) {
            FilterChip(
                modifier = ChipTarget,
                selected = true,
                onClick = {},
                label = { Text(stringResource(MKMR.strings.reader_scale_fixed_2x)) },
            )
        } else {
            scales.forEach { scale ->
                FilterChip(
                    modifier = ChipTarget,
                    selected = effectiveScale == scale,
                    onClick = { preferences.realCuganScale().set(scale) },
                    label = { Text("${scale}x") },
                )
            }
        }
    }
    // MIKO <--
}

/**
 * Quick access to the reader's page-preload amount (the same preference as
 * Settings → Reader → Page downloading). Upscaling has no window of its own — it follows
 * the download frontier — so this is the setting that decides how far ahead it runs.
 */
@Composable
internal fun PagePreloadSetting(preferences: ReaderPreferences) {
    val preloadSize by preferences.preloadSize().collectAsState()
    SettingsChipRow(SYMR.strings.reader_preload_amount) {
        listOf(4, 6, 8, 10, 12, 14, 16, 20).forEach { amount ->
            FilterChip(
                modifier = ChipTarget,
                selected = preloadSize == amount,
                onClick = { preferences.preloadSize().set(amount) },
                label = { Text("$amount") },
            )
        }
    }
    SettingsInfoText(MKMR.strings.upscaling_follows_page_preload)
}

@Composable
private fun PerformanceModeSetting(
    preferences: ReaderPreferences,
    // MIKO -->
    recommended: Int? = null,
    // MIKO <--
) {
    val performanceMode by preferences.realCuganPerformanceMode().collectAsState()
    SettingsChipRow(MKMR.strings.reader_gpu_performance_mode) {
        listOf(
            0 to stringResource(MKMR.strings.reader_gpu_performance_high),
            1 to stringResource(MKMR.strings.reader_gpu_performance_balanced),
            2 to stringResource(MKMR.strings.reader_gpu_performance_power_saving),
        ).forEach { (value, name) ->
            FilterChip(
                modifier = ChipTarget,
                selected = performanceMode == value,
                onClick = { preferences.realCuganPerformanceMode().set(value) },
                // MIKO --> R2.6
                label = {
                    Text(
                        if (value == recommended) {
                            stringResource(MKMR.strings.upscale_setup_recommended, name)
                        } else {
                            name
                        },
                    )
                },
                // MIKO <--
            )
        }
    }
}

@Composable
private fun TargetResolutionSetting(preferences: ReaderPreferences) {
    Column {
        HeadingItem(MKMR.strings.reader_target_resolution)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IntPreferenceTextField(
                pref = preferences.realCuganMaxSizeWidth(),
                label = stringResource(MKMR.strings.reader_target_width),
                modifier = Modifier.weight(1f),
                // MIKO --> L18: 0 stores 0 (no limit) instead of being refused
                range = LocalUpscaleSizing.FINAL_SIZE_RANGE,
                supportingText = stringResource(MKMR.strings.reader_final_size_zero_hint),
                // MIKO <--
            )
            IntPreferenceTextField(
                pref = preferences.realCuganMaxSizeHeight(),
                label = stringResource(MKMR.strings.reader_target_height),
                modifier = Modifier.weight(1f),
                // MIKO --> L18
                range = LocalUpscaleSizing.FINAL_SIZE_RANGE,
                supportingText = stringResource(MKMR.strings.reader_final_size_zero_hint),
                // MIKO <--
            )
        }
    }
}

@Composable
internal fun EnhanceOnDownloadSetting(preferences: ReaderPreferences) {
    CheckboxItem(
        label = stringResource(MKMR.strings.reader_enhance_on_download),
        pref = preferences.enhanceOnDownload(),
    )
    SettingsInfoText(MKMR.strings.reader_enhance_on_download_summary)
}

@Composable
internal fun SettingsInfoText(textRes: StringResource) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 4.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Numeric text field bound to an int preference. Keeps a local text state so the field
 * can be cleared while typing (a bare `pref.toString()` binding snaps back on every
 * keystroke and makes the value impossible to erase); only valid in-range values are
 * committed to the preference.
 */
@Composable
private fun IntPreferenceTextField(
    pref: Preference<Int>,
    label: String,
    modifier: Modifier = Modifier,
    range: IntRange = 1..99999,
    // MIKO -->
    supportingText: String? = null,
    // MIKO <--
) {
    val prefValue by pref.collectAsState()
    var text by remember(prefValue) { mutableStateOf(prefValue.toString()) }
    OutlinedTextField(
        modifier = modifier,
        value = text,
        onValueChange = { input ->
            val digits = input.filter { it.isDigit() }
            text = digits
            digits.toIntOrNull()?.takeIf { it in range }?.let(pref::set)
        },
        label = { Text(label) },
        // MIKO -->
        supportingText = supportingText?.let { { Text(it) } },
        // MIKO <--
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
    )
}
// KMK <--
