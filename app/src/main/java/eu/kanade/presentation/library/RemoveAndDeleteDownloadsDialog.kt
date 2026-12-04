package eu.kanade.presentation.library

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * MIKO — confirmation of the library's "Remove and delete downloads" (2.2.8 criterion 7). The
 * plain "Remove from library" acts at once with "Undo"; this entry asks because deleted downloads
 * cannot be brought back. The removal itself is still journaled and can be undone.
 */
@Composable
fun RemoveAndDeleteDownloadsDialog(
    count: Int,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismissRequest()
                    onConfirm()
                },
                // R4.5 (C1-36): the destructive verb in the error colour
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text(text = stringResource(MKMR.strings.library_remove_delete_downloads_confirm))
            }
        },
        title = {
            Text(text = pluralStringResource(MKMR.plurals.library_remove_delete_downloads_title, count, count))
        },
        text = {
            Text(text = stringResource(MKMR.strings.library_remove_delete_downloads_text))
        },
    )
}
