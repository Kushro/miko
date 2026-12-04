package eu.kanade.presentation.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import eu.kanade.presentation.more.settings.screen.modeConsequence
import eu.kanade.presentation.reader.settings.UpscaleServerForm
import eu.kanade.presentation.reader.settings.UpscaleServerSection
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.UpscaleDeviceCapabilities
import eu.kanade.tachiyomi.util.waifu2x.UpscaleDeviceRules
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> R2.7: the first tap on the reader's enhancement button explains the two modes, what
// this device can do, and leads to the server test, instead of turning on-device enhancement on
// at "High" in silence (C2-21, proposal 2.4.5 "Primera activación desde el lector").

/**
 * Nothing is turned on until the user picks a mode and taps "Turn on". "Not now" closes the sheet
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
    var choice by rememberSaveable { mutableStateOf<Int?>(null) }
    val savedHost by preferences.remoteUpscalerHost().collectAsState()
    val scope = rememberCoroutineScope()
    val form = remember(preferences) { UpscaleServerForm(preferences, scope) }

    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(vertical = 16.dp),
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
                    hint = stringResource(
                        if (localAvailable) {
                            modeConsequence(EnhancementMode.LOCAL)
                        } else {
                            MKMR.strings.upscale_setup_mode_local_unavailable
                        },
                    ),
                    selected = choice == EnhancementMode.LOCAL,
                    enabled = localAvailable,
                    onClick = { choice = EnhancementMode.LOCAL },
                )
                ModeOption(
                    label = stringResource(MKMR.strings.reader_enhancement_remote),
                    hint = stringResource(modeConsequence(EnhancementMode.REMOTE)),
                    selected = choice == EnhancementMode.REMOTE,
                    enabled = true,
                    onClick = { choice = EnhancementMode.REMOTE },
                )
            }

            capabilities?.let { DeviceSummary(it) }

            if (choice == EnhancementMode.REMOTE) {
                UpscaleServerSection(form = form)
            }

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
                    },
                    // A server mode needs a saved address; the test result may still be a failure
                    // (a server that is off right now), the indicator will say so in the reader.
                    enabled = mode == EnhancementMode.LOCAL ||
                        (mode == EnhancementMode.REMOTE && savedHost.isNotBlank()),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(MKMR.strings.upscale_first_run_turn_on))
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
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** What this device can do, from the same checks the screen and the protection use. */
@Composable
private fun DeviceSummary(caps: UpscaleDeviceCapabilities) {
    Column(
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = stringResource(MKMR.strings.upscale_first_run_device),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        val lines = buildList {
            add(
                stringResource(
                    if (caps.hasVulkan) {
                        MKMR.strings.upscale_first_run_vulkan_yes
                    } else {
                        MKMR.strings.upscale_first_run_vulkan_no
                    },
                ),
            )
            if (caps.memoryClassMb > 0) add(stringResource(MKMR.strings.upscale_first_run_memory, caps.memoryClassMb))
            if (UpscaleDeviceRules.isLowMemory(caps)) add(stringResource(MKMR.strings.upscale_first_run_low_memory))
            if (caps.thermalSevere) add(stringResource(MKMR.strings.upscale_first_run_hot))
            if (UpscaleDeviceRules.localAvailable(caps)) {
                add(
                    stringResource(
                        MKMR.strings.upscale_first_run_recommended,
                        stringResource(performanceLabel(UpscaleDeviceRules.recommendedPerformance(caps))),
                    ),
                )
            }
        }
        lines.forEach { line ->
            Text(text = line, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun performanceLabel(mode: Int) = when (mode) {
    UpscaleDeviceRules.PERFORMANCE_HIGH -> MKMR.strings.reader_gpu_performance_high
    UpscaleDeviceRules.PERFORMANCE_BALANCED -> MKMR.strings.reader_gpu_performance_balanced
    else -> MKMR.strings.reader_gpu_performance_power_saving
}
// MIKO <--
