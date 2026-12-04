package eu.kanade.presentation.manga.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentMapOf
import tachiyomi.presentation.core.util.clickableNoIndication
import tachiyomi.presentation.core.util.secondaryItemAlpha

private const val CREDIT_ICON_ID = "miko_credit_icon"
private val CreditIconSize = 16.dp
private val CreditIconGap = 4.dp

/**
 * Miko: one credit line of the title header (author, artist). The icon is inline content in
 * front of the first word, so when a long name wraps at a large font the icon stays glued to the
 * start of the first line instead of sitting alone at the edge of a centred block, as the
 * inherited `Row(Icon, Text)` did. The icon keeps its 16 dp size whatever the font scale.
 */
@Composable
fun MangaCreditLine(
    icon: ImageVector,
    text: String,
    textAlign: TextAlign?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val inlineContent = remember(icon, density) {
        val width = with(density) { (CreditIconSize + CreditIconGap).toSp() }
        val height = with(density) { CreditIconSize.toSp() }
        persistentMapOf(
            CREDIT_ICON_ID to InlineTextContent(
                Placeholder(
                    width = width,
                    height = height,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                ),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = CreditIconGap)
                        .size(CreditIconSize),
                )
            },
        )
    }
    val annotated = remember(text) {
        buildAnnotatedString {
            appendInlineContent(CREDIT_ICON_ID)
            append(text)
        }
    }
    Text(
        text = annotated,
        inlineContent = inlineContent,
        style = MaterialTheme.typography.titleSmall,
        textAlign = textAlign,
        modifier = modifier
            .secondaryItemAlpha()
            .clickableNoIndication(onLongClick = onLongClick, onClick = onClick)
            // The placeholder's replacement character is not read aloud: only the name is.
            .clearAndSetSemantics { contentDescription = text },
    )
}
