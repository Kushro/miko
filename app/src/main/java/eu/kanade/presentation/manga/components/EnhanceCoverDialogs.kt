package eu.kanade.presentation.manga.components

import android.text.format.Formatter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.SelectableCard
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.components.useSelectableCards
import tachiyomi.presentation.core.i18n.stringResource

/**
 * MIKO — asks whether to upscale the cover on the remote server or on this device.
 *
 * R4.3 (C2-32): the rows are a real single choice now, with the mode the reader is set to already
 * selected, and "Enhance" starts it. Before, two radio buttons that were never selected acted as
 * buttons, with no hint of which mode was configured.
 *
 * @param remoteAvailable null while the server is still being probed, false when there is no host
 * configured or it answered that it can't upscale — that row is then disabled rather than hidden,
 * so the option doesn't silently disappear and leave the user wondering.
 * @param preferRemote the reader enhances on the server, so that row starts selected.
 */
@Composable
fun EnhanceCoverChoiceDialog(
    remoteAvailable: Boolean?,
    onDismissRequest: () -> Unit,
    onSelect: (remote: Boolean) -> Unit,
    preferRemote: Boolean = false,
) {
    // null until the reader picks a row: the default then follows the server check, so a remote
    // preference falls back to this device as soon as the server turns out to be unavailable.
    var picked by remember { mutableStateOf<Boolean?>(null) }
    val remoteSelected = enhanceCoverRemoteSelected(picked, preferRemote, remoteAvailable)
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(MKMR.strings.enhance_cover)) },
        text = {
            Column(modifier = Modifier.selectableGroup()) {
                Text(
                    text = stringResource(MKMR.strings.enhance_cover_hint),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(MaterialTheme.padding.small))
                EnhanceModeRow(
                    label = stringResource(MKMR.strings.reader_enhancement_live),
                    selected = !remoteSelected,
                    enabled = true,
                    onClick = { picked = false },
                )
                EnhanceModeRow(
                    label = stringResource(MKMR.strings.reader_enhancement_remote),
                    secondaryLabel = when (remoteAvailable) {
                        null -> stringResource(MKMR.strings.enhance_cover_checking_server)
                        false -> stringResource(MKMR.strings.enhance_cover_server_unavailable)
                        true -> null
                    },
                    selected = remoteSelected,
                    enabled = remoteAvailable == true,
                    onClick = { picked = true },
                )
            }
        },
        confirmButton = {
            TextButton(
                // While the server is still being checked, "Enhance" waits for the answer.
                enabled = !remoteSelected || remoteAvailable == true,
                onClick = { onSelect(remoteSelected) },
            ) {
                Text(text = stringResource(MKMR.strings.enhance_cover_start))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}

/**
 * Which row of [EnhanceCoverChoiceDialog] is selected: the reader's own pick, else the configured
 * mode, except that the server is never selected once it is known to be unavailable.
 */
internal fun enhanceCoverRemoteSelected(picked: Boolean?, preferRemote: Boolean, remoteAvailable: Boolean?): Boolean {
    val wanted = picked ?: preferRemote
    return wanted && remoteAvailable != false
}

@Composable
private fun EnhanceModeRow(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    secondaryLabel: String? = null,
) {
    // Selectable cards; Classic keeps the radio row below.
    if (useSelectableCards()) {
        SelectableCard(
            title = label,
            subtitle = secondaryLabel,
            selected = selected,
            enabled = enabled,
            onClick = onClick,
            modifier = Modifier.padding(vertical = 4.dp),
        )
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, enabled = enabled, onClick = null)
        Spacer(modifier = Modifier.width(MaterialTheme.padding.small))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            if (secondaryLabel != null) {
                Text(
                    text = secondaryLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * MIKO — runs while the cover is being upscaled. Not dismissable by tapping away, like
 * `MigrationProgressDialog`; the Cancel button and Back stop it.
 *
 * @param status the upscaler's own description of the current step. The remote upscaler reports
 * these; the on-device one has nothing to say, so it stays null.
 * @param percent 0..100 when the on-device model reports progress. It is drawn as a bar only once
 * it actually moves — that counter is unused anywhere else in the app, so a spinner is the
 * baseline and the bar is the bonus, never a bar frozen at zero.
 */
@Composable
fun EnhanceCoverProgressDialog(
    status: String?,
    percent: Int?,
    onCancel: () -> Unit,
) {
    AlertDialog(
        // R4.3 (C2-32): Back cancels, like the button; a tap outside still doesn't.
        onDismissRequest = onCancel,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false),
        title = { Text(text = stringResource(MKMR.strings.enhance_cover_in_progress)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (percent != null) {
                    val animated by animateFloatAsState(
                        targetValue = percent / 100f,
                        animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
                        label = "enhance_cover_progress",
                    )
                    LinearProgressIndicator(
                        progress = { animated },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(text = "$percent%", style = MaterialTheme.typography.bodySmall)
                } else {
                    CircularProgressIndicator()
                }
                if (status != null) {
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCancel) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}

/**
 * MIKO — R4.3 (C2-32): the enhanced cover is already showing behind this dialog. It says what
 * changed, in pixels and file size, and lets the reader keep it or go back to the original.
 * Dismissing it keeps the new cover.
 */
@Composable
fun EnhanceCoverResultDialog(
    beforeWidth: Int,
    beforeHeight: Int,
    beforeBytes: Long?,
    afterWidth: Int,
    afterHeight: Int,
    afterBytes: Long?,
    onKeep: () -> Unit,
    onRevert: () -> Unit,
) {
    val context = LocalContext.current
    fun describe(width: Int, height: Int, bytes: Long?): String {
        val pixels = "$width × $height"
        return if (bytes == null) pixels else "$pixels · ${Formatter.formatShortFileSize(context, bytes)}"
    }
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(text = stringResource(MKMR.strings.enhance_cover_result_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
                Text(
                    text = stringResource(
                        MKMR.strings.enhance_cover_result_before,
                        describe(beforeWidth, beforeHeight, beforeBytes),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = stringResource(
                        MKMR.strings.enhance_cover_result_after,
                        describe(afterWidth, afterHeight, afterBytes),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onKeep) {
                Text(text = stringResource(MKMR.strings.enhance_cover_keep))
            }
        },
        dismissButton = {
            TextButton(onClick = onRevert) {
                Text(text = stringResource(MKMR.strings.enhance_cover_revert))
            }
        },
    )
}
