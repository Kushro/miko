package eu.kanade.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/*
 * MIKO — R1.4: the one selection mark of every title and chapter list (proposal 2.3.2). The state
 * is never carried by colour alone: a check badge and a frame show it, and `selected = true` makes
 * TalkBack say "selected".
 */

/** Opacity of the tonal `primary` veil drawn over a selected cover. */
const val SELECTION_VEIL_ALPHA = 0.12f

/**
 * Frame of 2 dp in `primary` plus the 12 % `primary` veil over the content, and the `selected`
 * semantics. A no-op (apart from the semantics) when [selected] is false.
 */
@Composable
fun Modifier.selectionFrame(selected: Boolean, shape: Shape = MaterialTheme.shapes.small): Modifier {
    val primary = MaterialTheme.colorScheme.primary
    val marked = if (selected) {
        border(width = 2.dp, color = primary, shape = shape)
            .drawWithContent {
                drawContent()
                drawRect(color = primary.copy(alpha = SELECTION_VEIL_ALPHA))
            }
    } else {
        this
    }
    val isSelected = selected
    return marked.semantics { this.selected = isSelected }
}

/**
 * The 24 dp check badge: `primary` circle with an `onPrimary` check. Goes on the top **end** corner
 * of a cover (the start corner keeps the "in library", unread and download badges) or at the end
 * of a list row.
 */
@Composable
fun SelectionCheckBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(24.dp)
            .background(color = MaterialTheme.colorScheme.primary, shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Check,
            // The item itself announces "selected"; the badge would only repeat it.
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(16.dp),
        )
    }
}

/**
 * Selection state of a chapter row (2.3.2): `secondaryContainer` background plus the `selected`
 * semantics; the row adds [SelectionCheckBadge] at its trailing edge.
 */
@Composable
fun Modifier.rowSelection(selected: Boolean): Modifier {
    val isSelected = selected
    val marked = if (isSelected) background(MaterialTheme.colorScheme.secondaryContainer) else this
    return marked.semantics { this.selected = isSelected }
}
