package eu.kanade.presentation.more

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp

// MIKO -->
/**
 * F-04 (proposal §2.2.5 c): the status dot on More while a long job runs. It wraps the tab's own
 * icon so the navigation bar and rail draw it without changes of their own: a 6 dp dot at the
 * icon's top end, the size and colour of a Material small badge. It marks a state and is not a
 * target; the "Activity" row in More says the same in words.
 */
@Composable
fun rememberStatusDotPainter(base: Painter, show: Boolean): Painter {
    if (!show) return base
    val color = MaterialTheme.colorScheme.error
    return remember(base, color) { StatusDotPainter(base, color) }
}

private class StatusDotPainter(
    private val base: Painter,
    private val color: Color,
) : Painter() {

    override val intrinsicSize: Size get() = base.intrinsicSize

    override fun DrawScope.onDraw() {
        with(base) { draw(size) }
        val radius = DOT_SIZE.toPx() / 2
        drawCircle(color = color, radius = radius, center = Offset(size.width - radius, radius))
    }

    private companion object {
        val DOT_SIZE = 6.dp
    }
}
// MIKO <--
