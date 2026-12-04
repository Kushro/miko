package eu.kanade.presentation.favorites

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.bookmarks.PageBookmarksScreenModel
import eu.kanade.tachiyomi.util.bookmark.MomentCompressEstimate
import tachiyomi.domain.manga.model.PageBookmarkPreviewStats
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * MIKO — C20: Moments storage stats card, molded on `UpscalingHubScreen.CacheCard`. Shown at the
 * top of the Pages tab (D13: `item(key = "moment-stats")` before the bookmark list). Reports live
 * capture count/bytes ([stats], reactive) and hosts the two maintenance actions — bulk
 * recompression and "generate missing captures" — which never run at the same time: [opProgress]
 * disables both buttons while either is in flight.
 */
@Composable
fun MomentStorageCard(
    stats: PageBookmarkPreviewStats?,
    pendingCaptureCount: Int,
    opProgress: PageBookmarksScreenModel.OpProgress?,
    onCompressAll: () -> Unit,
    onBackfill: () -> Unit,
    modifier: Modifier = Modifier,
    // F-30: the confirmation states the estimated savings (§3.8)
    estimateCompressSavings: suspend () -> MomentCompressEstimate? = { null },
) {
    val context = LocalContext.current
    var confirmingCompress by remember { mutableStateOf(false) }
    val running = opProgress != null

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(MKMR.strings.moment_storage_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = if (stats != null && stats.count > 0) {
                    pluralStringResource(
                        MKMR.plurals.moment_storage_usage,
                        stats.count.toInt(),
                        Formatter.formatFileSize(context, stats.totalBytes),
                        stats.count.toInt(),
                    )
                } else {
                    stringResource(MKMR.strings.moment_storage_empty)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            if (opProgress != null) {
                LinearProgressIndicator(
                    progress = {
                        if (opProgress.total == 0) 0f else opProgress.done / opProgress.total.toFloat()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(
                        if (opProgress.kind == PageBookmarksScreenModel.OpProgress.Kind.COMPRESS) {
                            MKMR.strings.compress_moments_running
                        } else {
                            MKMR.strings.backfill_moments_running
                        },
                        opProgress.done,
                        opProgress.total,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { confirmingCompress = true },
                    enabled = !running && stats != null && stats.count > 0,
                ) {
                    Text(text = stringResource(MKMR.strings.action_compress_moments))
                }
                if (pendingCaptureCount > 0) {
                    OutlinedButton(
                        onClick = onBackfill,
                        enabled = !running,
                    ) {
                        Text(text = stringResource(MKMR.strings.action_backfill_moments))
                    }
                }
            }
        }
    }

    if (confirmingCompress) {
        // F-30: estimated while the dialog is open; a failed estimate falls back to the plain question
        val estimate by produceState<CompressEstimateState>(CompressEstimateState.Loading) {
            value = runCatching { estimateCompressSavings() }.getOrNull()
                ?.let(CompressEstimateState::Ready)
                ?: CompressEstimateState.Unavailable
        }
        AlertDialog(
            onDismissRequest = { confirmingCompress = false },
            title = { Text(text = stringResource(MKMR.strings.compress_moments_confirm_title)) },
            text = { CompressEstimateText(estimate) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingCompress = false
                        onCompressAll()
                    },
                ) {
                    Text(text = stringResource(MKMR.strings.compress_moments_confirm_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingCompress = false }) {
                    Text(text = stringResource(MR.strings.action_cancel))
                }
            },
        )
    }
}

/** F-30: what the compress confirmation knows about the savings. */
private sealed interface CompressEstimateState {
    data object Loading : CompressEstimateState
    data class Ready(val estimate: MomentCompressEstimate) : CompressEstimateState
    data object Unavailable : CompressEstimateState
}

/** "You'll save about 12 MB (30 MB → 18 MB)." over the irreversibility note, as one text block. */
@Composable
private fun CompressEstimateText(state: CompressEstimateState) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (state) {
            CompressEstimateState.Loading -> Text(
                text = stringResource(MKMR.strings.compress_moments_estimating),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            is CompressEstimateState.Ready -> Text(
                text = if (state.estimate.isNegligible) {
                    stringResource(MKMR.strings.compress_moments_estimate_none)
                } else {
                    stringResource(
                        MKMR.strings.compress_moments_estimate,
                        Formatter.formatFileSize(context, state.estimate.savedBytes),
                        Formatter.formatFileSize(context, state.estimate.beforeBytes),
                        Formatter.formatFileSize(context, state.estimate.afterBytes),
                    )
                },
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            CompressEstimateState.Unavailable -> Unit
        }
        Text(
            text = stringResource(
                if (state is CompressEstimateState.Unavailable) {
                    MKMR.strings.compress_moments_confirm
                } else {
                    MKMR.strings.compress_moments_confirm_detail
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
