package eu.kanade.presentation.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.components.MikoSheetHandle
import eu.kanade.presentation.more.settings.screen.modeConsequence
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsActivity
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.UpscaleDeviceCapabilities
import eu.kanade.tachiyomi.util.waifu2x.UpscaleDeviceRules
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.SelectableCard
import tachiyomi.presentation.core.components.useSelectableCards
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> R2.7: the first tap on the reader's enhancement button explains the two modes, what
// this device can do, and leads to the server test, instead of turning on-device enhancement on
// at "High" in silence (C2-21, proposal 2.4.5 "Primera activación desde el lector").
// F-13 (mockup 14): the cost and the recommendation sit in each option's line, an info line says
// what reading looks like, and "Set up" opens Image enhancement with the chosen mode, where the
// server is entered and tested.

/**
 * Nothing is turned on until the user picks a mode and taps "Set up". "Not now" closes the sheet
 * and changes nothing. [onTurnedOn] receives the mode that was turned on.
 */
@Composable
fun UpscaleFirstRunSheet(
    onDismissRequest: () -> Unit,
    onTurnedOn: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    val preferences = remember { Injekt.get<ReaderPreferences>() }
    val capabilities by produceState<UpscaleDeviceCapabilities?>(null) {
        value = withIOContext { UpscaleDeviceCapabilities.read(context.applicationContext) }
    }
    val localAvailable = capabilities?.let(UpscaleDeviceRules::localAvailable) ?: true
    // Batch F (mockup 14): "On a server" comes selected, so "Set up" is ready at once. With no
    // address yet the reader waits for the setup instead of queueing pages (remoteWaitsForSetup).
    var choice by rememberSaveable { mutableStateOf<Int?>(EnhancementMode.REMOTE) }

    // Batch H (mockup 14): option titles larger than their descriptions
    ReaderSheetTypography {
        UpscaleFirstRunSheetContent(
            capabilities = capabilities,
            localAvailable = localAvailable,
            choice = choice,
            onChoice = { choice = it },
            preferences = preferences,
            onDismissRequest = onDismissRequest,
            onTurnedOn = onTurnedOn,
        )
    }
}

@Composable
private fun UpscaleFirstRunSheetContent(
    capabilities: UpscaleDeviceCapabilities?,
    localAvailable: Boolean,
    choice: Int?,
    onChoice: (Int) -> Unit,
    preferences: ReaderPreferences,
    onDismissRequest: () -> Unit,
    onTurnedOn: (Int) -> Unit,
) {
    val context = LocalContext.current
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        // Batch K (mockup 14): the same handle as the reader sheet, outside the scrolling part
        Column {
            MikoSheetHandle(onDismiss = onDismissRequest)
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(MKMR.strings.upscale_first_run_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .semantics { heading() },
                )
                Text(
                    text = stringResource(MKMR.strings.upscale_first_run_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )

                Column(modifier = Modifier.selectableGroup()) {
                    ModeOption(
                        label = stringResource(MKMR.strings.reader_enhancement_live),
                        hint = localHint(capabilities, localAvailable),
                        selected = choice == EnhancementMode.LOCAL,
                        enabled = localAvailable,
                        onClick = { onChoice(EnhancementMode.LOCAL) },
                    )
                    ModeOption(
                        label = stringResource(MKMR.strings.reader_enhancement_remote),
                        hint = stringResource(modeConsequence(EnhancementMode.REMOTE)),
                        selected = choice == EnhancementMode.REMOTE,
                        enabled = true,
                        onClick = { onChoice(EnhancementMode.REMOTE) },
                    )
                }

                InfoLine(stringResource(MKMR.strings.upscale_first_run_info))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    TextButton(onClick = onDismissRequest, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(MKMR.strings.upscale_first_run_not_now))
                    }
                    val mode = choice
                    Button(
                        onClick = onClick@{
                            if (mode == null) return@onClick
                            if (mode == EnhancementMode.LOCAL) {
                                // Before writing the mode: that marks enhancement as activated.
                                UpscaleDeviceRules.applyFirstActivationDefaults(
                                    preferences,
                                    capabilities ?: UpscaleDeviceCapabilities.read(context.applicationContext),
                                )
                            }
                            preferences.enhancementMode().set(mode)
                            onTurnedOn(mode)
                            onDismissRequest()
                            // Image enhancement with the chosen mode; back returns to the page.
                            context.startActivity(ReaderSettingsActivity.newIntent(context, enhancement = true))
                        },
                        enabled = mode != null,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(MKMR.strings.upscale_first_run_configure))
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeOption(
    label: String,
    hint: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    // MIKO selectable cards; Classic keeps the radio row below.
    if (useSelectableCards()) {
        SelectableCard(
            title = label,
            subtitle = hint,
            selected = selected,
            enabled = enabled,
            onClick = onClick,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .alpha(if (enabled) 1f else 0.6f)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Column(modifier = Modifier.padding(start = 8.dp)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The on-device option's line: its cost, then what this device suggests (the recommended
 * performance, a low-memory or heat warning), or why it can't be used here.
 */
@Composable
private fun localHint(caps: UpscaleDeviceCapabilities?, localAvailable: Boolean): String {
    if (!localAvailable) return stringResource(MKMR.strings.upscale_setup_mode_local_unavailable)
    val parts = buildList {
        add(stringResource(modeConsequence(EnhancementMode.LOCAL)))
        if (caps != null) {
            add(
                stringResource(
                    MKMR.strings.upscale_first_run_recommended_line,
                    stringResource(performanceLabel(UpscaleDeviceRules.recommendedPerformance(caps))),
                ),
            )
            if (UpscaleDeviceRules.isLowMemory(caps)) add(stringResource(MKMR.strings.upscale_first_run_low_memory))
            if (caps.thermalSevere) add(stringResource(MKMR.strings.upscale_first_run_hot))
        }
    }
    // Batch F: "(30 %)" never breaks before the percent sign
    return parts.joinToString(" ").replace(" %", "\u00A0%")
}

/** The mockup's info row: an icon and one tonal line, read as one stop. */
@Composable
private fun InfoLine(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        // Batch F: the sheet itself is surfaceContainerHigh, so the line needs the next tone up to
        // read as its own container (mockup 14)
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun performanceLabel(mode: Int) = when (mode) {
    UpscaleDeviceRules.PERFORMANCE_HIGH -> MKMR.strings.reader_gpu_performance_high
    UpscaleDeviceRules.PERFORMANCE_BALANCED -> MKMR.strings.reader_gpu_performance_balanced
    else -> MKMR.strings.reader_gpu_performance_power_saving
}
// MIKO <--
