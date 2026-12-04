package eu.kanade.tachiyomi.ui.download

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.data.download.CompletedDownload
import kotlinx.collections.immutable.ImmutableList
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.mikoColors
import java.util.Date

// MIKO --> F-29 (proposal §3.7): "Completed today", a folded section of the download queue that
// keeps the chapters finished in this session instead of letting them vanish. Same visual
// language as the queue rows (mockup 13): title on the first line, "Chapter · state" below, a
// leading glyph where the drag handle sits. Each row is one TalkBack stop and opens the title.

/** Most of the screen height the unfolded list may take; it scrolls inside that. */
private const val COMPLETED_LIST_MAX_SCREEN_FRACTION = 0.4f

@Composable
fun DownloadCompletedTodaySection(
    entries: ImmutableList<CompletedDownload>,
    onClickEntry: (CompletedDownload) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val stateText = stringResource(
        if (expanded) MKMR.strings.upscale_setup_expanded else MKMR.strings.upscale_setup_collapsed,
    )
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button) { expanded = !expanded }
                .semantics { stateDescription = stateText }
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(MKMR.strings.download_completed_today_header, entries.size),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (expanded) {
            val maxHeight = (LocalConfiguration.current.screenHeightDp * COMPLETED_LIST_MAX_SCREEN_FRACTION).dp
            LazyColumn(modifier = Modifier.heightIn(max = maxHeight)) {
                items(items = entries, key = { it.chapterId }) { entry ->
                    CompletedDownloadRow(entry = entry, onClick = { onClickEntry(entry) })
                }
            }
        }
        HorizontalDivider()
    }
}

@Composable
private fun CompletedDownloadRow(entry: CompletedDownload, onClick: () -> Unit) {
    val context = LocalContext.current
    val time = remember(entry.completedAt) { DateFormat.getTimeFormat(context).format(Date(entry.completedAt)) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.mikoColors.success,
            modifier = Modifier.size(24.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.mangaTitle,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(MKMR.strings.download_completed_today_row, entry.chapterName, time),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
// MIKO <--
