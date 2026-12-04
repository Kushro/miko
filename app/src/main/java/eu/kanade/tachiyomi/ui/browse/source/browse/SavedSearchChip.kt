package eu.kanade.tachiyomi.ui.browse.source.browse

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource

// MIKO -->
/**
 * F-22 (proposal §2.3.1 last row, §3.2 item 9): a saved search with a visible "×" that deletes it
 * (after the usual confirmation). The chip is 32 dp tall as before; the "×" is its own 48 × 48 dp
 * target laid over the chip's end, with its own accessible name ("Delete “Name”"). Holding the
 * chip still deletes too, for whoever learned that.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SavedSearchChip(
    name: String,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Box(
        modifier = Modifier.height(TARGET),
        contentAlignment = Alignment.CenterStart,
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = CONTAINER_ALPHA),
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.height(CHIP_HEIGHT),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .combinedClickable(onClick = onClick, onLongClick = onDelete)
                    .padding(start = 12.dp, end = TARGET),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = MAX_LABEL_WIDTH),
                )
            }
        }
        val deleteLabel = stringResource(MKMR.strings.saved_search_delete_named, name)
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(TARGET)
                .clickable(onClickLabel = deleteLabel, role = Role.Button, onClick = onDelete),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = deleteLabel,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private val TARGET = 48.dp
private val CHIP_HEIGHT = 32.dp
private val MAX_LABEL_WIDTH = 220.dp
private const val CONTAINER_ALPHA = 0.12f
// MIKO <--
