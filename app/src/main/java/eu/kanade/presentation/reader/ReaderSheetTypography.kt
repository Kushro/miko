package eu.kanade.presentation.reader

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable

// MIKO -->
/**
 * Batch G/H: the reader's overlay theme maps `bodyLarge` to `bodySmall` (KMK, for its own
 * captions). Sheets opened over the reader restore the standard `bodyLarge`, so a row's title is
 * larger than its description again (mockups 14-17).
 */
@Composable
fun ReaderSheetTypography(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        shapes = MaterialTheme.shapes,
        typography = MaterialTheme.typography.copy(bodyLarge = Typography().bodyLarge),
        content = content,
    )
}
// MIKO <--
