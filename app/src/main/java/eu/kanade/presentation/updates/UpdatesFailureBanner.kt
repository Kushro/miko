package eu.kanade.presentation.updates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.util.animateItemFastScroll
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

// MIKO -->
/**
 * Inline banner under "Library last updated" when the last chapter update failed (C2-35, C3-15).
 * Offline runs (even ones that skipped every title) say so and offer only "Retry"; partial
 * failures also link to the update errors.
 * The message is plain on purpose: humanized error text is a separate piece of work.
 */
internal fun LazyListScope.updatesFailureBannerItem(
    failedCount: Int,
    noConnection: Boolean,
    onOpenErrors: () -> Unit,
    onRetry: () -> Unit,
) {
    if (!shouldShowUpdatesFailureBanner(failedCount, noConnection)) return
    item(key = "updates-failureBanner") {
        UpdatesFailureBanner(
            failedCount = failedCount,
            noConnection = noConnection,
            onOpenErrors = onOpenErrors,
            onRetry = onRetry,
            modifier = Modifier.animateItemFastScroll(),
        )
    }
}

internal fun shouldShowUpdatesFailureBanner(failedCount: Int, noConnection: Boolean): Boolean =
    failedCount > 0 || noConnection

/** The banner itself; also used above the empty state, where there is no list to host it. */
@Composable
internal fun UpdatesFailureBanner(
    failedCount: Int,
    noConnection: Boolean,
    onOpenErrors: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 12.dp),
                )
                Text(
                    text = if (noConnection) {
                        stringResource(MKMR.strings.updates_failed_no_connection)
                    } else {
                        pluralStringResource(MKMR.plurals.updates_failed_titles, failedCount, failedCount)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                if (!noConnection) {
                    TextButton(onClick = onOpenErrors) {
                        Text(text = stringResource(MKMR.strings.action_view_update_errors))
                    }
                }
                TextButton(onClick = onRetry) {
                    Text(text = stringResource(MR.strings.action_retry))
                }
            }
        }
    }
}
// MIKO <--
