package eu.kanade.presentation.components

import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.SmallExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

// MIKO -->
/**
 * [SmallExtendedFloatingActionButton] that always has an accessible name.
 *
 * Material3 wraps the `text` slot of an extended FAB in `clearAndSetSemantics {}`, so the visible
 * label never reaches TalkBack; the name is expected to come from the icon. Passing [text] as the
 * icon's content description gives the button one name, read once, whether expanded or collapsed.
 */
@Composable
fun LabeledExtendedFloatingActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = true,
    containerColor: Color = FloatingActionButtonDefaults.containerColor,
) {
    SmallExtendedFloatingActionButton(
        text = { Text(text = text) },
        icon = { Icon(imageVector = icon, contentDescription = text) },
        onClick = onClick,
        expanded = expanded,
        modifier = modifier,
        containerColor = containerColor,
    )
}
// MIKO <--
