package tachiyomi.presentation.core.components.material

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp

// MIKO --> Annex request 2: floating navigation styles float over the home tabs, so the tabs'
// Scaffolds need to know how much room to leave at the bottom and to say when they show a FAB.

/**
 * Extra bottom inset that every [Scaffold] inside the home tabs adds to its content padding (and
 * under its FAB and snackbar) while a floating navigation is shown, so the last row of a list
 * scrolls clear of it. A parent that consumes its padding passes nothing on, as with real insets.
 */
val LocalFloatingNavBottomInset = compositionLocalOf { 0.dp }

/**
 * Told when a [Scaffold] inside the home tabs shows a floating action button, with the
 * horizontal centre of that button as a fraction of the window width from the left (null when it
 * goes away), so the floating navigation can move out of its way.
 */
fun interface OwnFabReporter {
    fun report(key: Any, centerXFraction: Float?)
}

val LocalOwnFabReporter = staticCompositionLocalOf<OwnFabReporter?> { null }

/** The FAB slot of [Scaffold], reporting where its button is while a reporter listens. */
@Composable
internal fun ReportedFab(content: @Composable () -> Unit) {
    val reporter = LocalOwnFabReporter.current
    if (reporter == null) {
        content()
        return
    }
    val key = remember { Any() }
    DisposableEffect(reporter, key) {
        onDispose { reporter.report(key, null) }
    }
    Box(
        modifier = Modifier.onGloballyPositioned { coordinates ->
            val rootWidth = coordinates.findRootCoordinates().size.width
            val shown = coordinates.size.width > 0 && coordinates.size.height > 0 && rootWidth > 0
            reporter.report(
                key,
                if (shown) coordinates.boundsInRoot().center.x / rootWidth else null,
            )
        },
    ) {
        content()
    }
}
// MIKO <--
