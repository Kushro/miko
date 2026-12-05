package tachiyomi.presentation.core.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

// MIKO --> side sheets: the left/right variant of the app sheet (Material 3 modal side sheet).

/**
 * Inside a [MikoSideSheet], its dismiss with the exit slide (the same end result as the sheet's
 * `onDismissRequest`). Null outside a side sheet. `MikoSheetHandle`'s close button uses it so
 * closing from the button slides out like a drag or a scrim tap.
 */
val LocalSideSheetDismiss = compositionLocalOf<(() -> Unit)?> { null }

/**
 * A modal sheet flush with the [side] edge of a full-window dialog. The caller owns the dialog
 * window (its dim is the scrim); the app `AdaptiveSheet` is the only caller.
 *
 * @param side [SheetSide.LEFT] or [SheetSide.RIGHT].
 * @param enableSwipeDismiss false keeps meaning "the surface does not drag"; back, the scrim and
 *   the close button still close it.
 * @param width see [sideSheetWidthDp].
 * @param height [SheetSideHeight.Fill] for long content, [SheetSideHeight.Wrap] otherwise.
 * @param alignment the stored setting; only used by [SheetSideHeight.Wrap].
 * @param reducedMotion "Remove animations": appear and disappear with a cut, no slide.
 * @param animateEntry false starts settled (the sheet was already open before a rotation or a
 *   switch between bottom and side).
 */
@Composable
fun MikoSideSheet(
    side: SheetSide,
    enableSwipeDismiss: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    width: SheetSideWidth = SheetSideWidth.Standard,
    height: SheetSideHeight = SheetSideHeight.Wrap,
    alignment: SheetSideAlignment = DEFAULT_SHEET_SIDE_ALIGNMENT,
    reducedMotion: Boolean = false,
    animateEntry: Boolean = true,
    content: @Composable () -> Unit,
) {
    TODO()
}
// MIKO <--
