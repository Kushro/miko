package eu.kanade.presentation.manga.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * MIKO — R4.3 (C1-28, MNG-28). "Tracking" on a title while no tracker is signed in used to jump
 * straight to Settings › Tracking with no word of why. This says it first; "Go to Tracking" opens
 * the same screen, and Back from there lands on the title again.
 */
@Composable
fun TrackerSignInDialog(
    onDismissRequest: () -> Unit,
    onGoToTracking: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(MKMR.strings.tracker_sign_in_title)) },
        text = { Text(text = stringResource(MKMR.strings.tracker_sign_in_body)) },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismissRequest()
                    onGoToTracking()
                },
            ) {
                Text(text = stringResource(MKMR.strings.tracker_sign_in_go))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}
