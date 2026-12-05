package eu.kanade.presentation.more.settings.widget

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.model.NavEdgeSide
import eu.kanade.domain.ui.model.NavFabIcon
import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.domain.ui.model.NavToolbarAnchor
import eu.kanade.tachiyomi.ui.home.nav.NavFabGlyph
import eu.kanade.tachiyomi.ui.home.nav.NavFabZone

// MIKO --> Annex request 2: a phone-sized sketch of each navigation style, drawn with the options
// the user has picked (button zone and icon, bar anchor, tab side, rail labels), so the settings row and
// the style dialog show what the choice looks like. Decorative: the row says it in words.

private val PreviewWidth = 48.dp
private val PreviewHeight = 80.dp

@Composable
internal fun NavStylePreview(
    style: NavStyle,
    fabZone: NavFabZone,
    fabIcon: NavFabIcon,
    toolbarAnchor: NavToolbarAnchor,
    edgeSide: NavEdgeSide,
    railLabels: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .size(PreviewWidth, PreviewHeight)
            .clearAndSetSemantics {},
    ) {
        Row(Modifier.fillMaxSize()) {
            if (style == NavStyle.COLLAPSIBLE_RAIL) RailSketch(railLabels)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                CoverGrid(bottomBar = style == NavStyle.CLASSIC || style == NavStyle.SHORT_BAR)
                when (style) {
                    NavStyle.CLASSIC -> BottomBarSketch(height = 12.dp, inline = false)
                    NavStyle.SHORT_BAR -> BottomBarSketch(height = 9.dp, inline = true)
                    NavStyle.EDGE_TAB -> EdgeTabSketch(edgeSide)
                    NavStyle.FLOATING_TOOLBAR -> ToolbarSketch(toolbarAnchor)
                    NavStyle.FAB_MENU -> FabSketch(fabZone, fabIcon)
                    NavStyle.COLLAPSIBLE_RAIL -> Unit
                }
            }
        }
    }
}

private val ink: Color
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f)

/** Three rows of covers, so the navigation reads against content. */
@Composable
private fun CoverGrid(bottomBar: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = if (bottomBar) 14.dp else 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        repeat(3) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                repeat(2) {
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(ink, RoundedCornerShape(2.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun Dot(size: Dp, color: Color) {
    Box(
        Modifier
            .size(size)
            .background(color, CircleShape),
    )
}

/** Classic bar (icons over names) or the short bar (icon beside name). */
@Composable
private fun BoxScope.BottomBarSketch(height: Dp, inline: Boolean) {
    Row(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(height)
            .background(MaterialTheme.colorScheme.surfaceContainer),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(if (inline) 3 else 5) { index ->
            val color = if (index == 0) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            if (inline) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(3.dp, color)
                    Box(
                        Modifier
                            .padding(start = 1.dp)
                            .size(width = 5.dp, height = 2.dp)
                            .background(color.copy(alpha = 0.6f)),
                    )
                }
            } else {
                Dot(3.dp, color)
            }
        }
    }
}

@Composable
private fun BoxScope.EdgeTabSketch(side: NavEdgeSide) {
    val end = side == NavEdgeSide.END
    Box(
        modifier = Modifier
            .align(BiasAlignment(horizontalBias = if (end) 1f else -1f, verticalBias = 0.12f))
            .size(width = 4.dp, height = 16.dp)
            .background(
                MaterialTheme.colorScheme.primary,
                if (end) {
                    RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp)
                } else {
                    RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp)
                },
            ),
    )
}

@Composable
private fun RailSketch(labels: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(if (labels) 12.dp else 9.dp)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
    ) {
        repeat(5) { index ->
            Dot(3.dp, if (index == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            if (labels) {
                Box(
                    Modifier
                        .offset(y = (-3).dp)
                        .size(width = 7.dp, height = 1.dp)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)),
                )
            }
        }
    }
}

@Composable
private fun BoxScope.ToolbarSketch(anchor: NavToolbarAnchor) {
    Row(
        modifier = Modifier
            .align(
                when (anchor) {
                    NavToolbarAnchor.START -> Alignment.BottomStart
                    NavToolbarAnchor.CENTER -> Alignment.BottomCenter
                    NavToolbarAnchor.END -> Alignment.BottomEnd
                },
            )
            .padding(3.dp)
            .height(9.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(width = 9.dp, height = 5.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
        )
        repeat(3) { Dot(3.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** The round 2E button with the chosen icon; the current section is a plain square glyph. */
@Composable
private fun BoxScope.FabSketch(zone: NavFabZone, icon: NavFabIcon) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier
            .align(BiasAlignment(zone.screenFraction.x * 2f - 1f, zone.screenFraction.y * 2f - 1f))
            .padding(3.dp)
            .size(13.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            NavFabGlyph(icon = icon, size = 8.dp) {
                Box(
                    Modifier
                        .size(6.dp)
                        .background(MaterialTheme.colorScheme.onPrimaryContainer, RoundedCornerShape(1.dp)),
                )
            }
        }
    }
}
// MIKO <--
