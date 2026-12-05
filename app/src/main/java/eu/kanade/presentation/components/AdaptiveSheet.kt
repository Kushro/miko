package eu.kanade.presentation.components

import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import cafe.adriel.voyager.core.annotation.InternalVoyagerApi
import cafe.adriel.voyager.core.lifecycle.DisposableEffectIgnoringConfiguration
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.presentation.util.ScreenTransition
import eu.kanade.tachiyomi.util.system.animatorDurationScale
import tachiyomi.presentation.core.components.LocalSheetPlacement
import tachiyomi.presentation.core.components.LocalSheetSide
import tachiyomi.presentation.core.components.LocalSheetSideAlignment
import tachiyomi.presentation.core.components.MikoSideSheet
import tachiyomi.presentation.core.components.SheetPlacement
import tachiyomi.presentation.core.components.SheetSide
import tachiyomi.presentation.core.components.SheetSideHeight
import tachiyomi.presentation.core.components.SheetSideWidth
import tachiyomi.presentation.core.components.resolveSheetSide
import tachiyomi.presentation.core.components.AdaptiveSheet as AdaptiveSheetImpl

@OptIn(InternalVoyagerApi::class)
@Composable
fun NavigatorAdaptiveSheet(
    screen: Screen,
    enableSwipeDismiss: (Navigator) -> Boolean = { true },
    onDismissRequest: () -> Unit,
) {
    Navigator(
        screen = screen,
        content = { sheetNavigator ->
            AdaptiveSheet(
                enableSwipeDismiss = enableSwipeDismiss(sheetNavigator),
                onDismissRequest = onDismissRequest,
            ) {
                ScreenTransition(
                    navigator = sheetNavigator,
                    transition = {
                        fadeIn(animationSpec = tween(220, delayMillis = 90)) togetherWith
                            fadeOut(animationSpec = tween(90))
                    },
                )

                BackHandler(
                    enabled = sheetNavigator.size > 1,
                    onBack = sheetNavigator::pop,
                )
            }

            // Make sure screens are disposed no matter what
            if (sheetNavigator.parent?.disposeBehavior?.disposeNestedNavigators == false) {
                DisposableEffectIgnoringConfiguration {
                    onDispose {
                        sheetNavigator.items
                            .asReversed()
                            .forEach(sheetNavigator::dispose)
                    }
                }
            }
        },
    )
}

/**
 * Sheet with adaptive position aligned to bottom on small screen, otherwise aligned to center
 * and will not be able to dismissed with swipe gesture.
 *
 * Max width of the content is set to 460 dp.
 */
@Composable
fun AdaptiveSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    enableSwipeDismiss: Boolean = true,
    // MIKO --> side sheets: how the sheet uses a side placement (ignored at the bottom)
    sideWidth: SheetSideWidth = SheetSideWidth.Standard,
    sideHeight: SheetSideHeight = SheetSideHeight.Wrap,
    // MIKO <--
    content: @Composable () -> Unit,
) {
    // MIKO --> Batch J: a bottom sheet on tablets too (the artifact's mockups 04, 06, 09, 14–17), not
    // the centred dialog: the phone layout is already anchored to the bottom, centred and 460 dp
    // wide at most, with drag-down / scrim-tap dismiss and the 350 ms slide.
    val isTabletUi = false
    // MIKO <--
    // MIKO --> side sheets: the single decision point. The placement setting plus the live window
    // size pick the edge; BOTTOM is the inherited sheet, untouched.
    val side = rememberSheetSide()
    val alignment = LocalSheetSideAlignment.current
    val context = LocalContext.current
    val reducedMotion = remember(context) { context.animatorDurationScale == 0f }
    // Once open, a rotation (activity recreated) or a switch between bottom and side while open
    // starts the side sheet settled instead of replaying the slide.
    var opened by rememberSaveable { mutableStateOf(false) }
    // MIKO <--

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = dialogProperties,
    ) {
        // MIKO --> side sheets: the content moves between the two branches without losing its state
        val currentContent by rememberUpdatedState(content)
        val movableContent = remember { movableContentOf { currentContent() } }
        LaunchedEffect(Unit) { opened = true }
        if (side.isSide) {
            SideSheetWindowCutout()
            CompositionLocalProvider(LocalSheetSide provides side) {
                MikoSideSheet(
                    side = side,
                    enableSwipeDismiss = enableSwipeDismiss,
                    onDismissRequest = onDismissRequest,
                    modifier = modifier,
                    width = sideWidth,
                    height = sideHeight,
                    alignment = alignment,
                    reducedMotion = reducedMotion,
                    animateEntry = !opened,
                ) {
                    movableContent()
                }
            }
        } else {
            // MIKO <--
            AdaptiveSheetImpl(
                modifier = modifier,
                isTabletUi = isTabletUi,
                enableSwipeDismiss = enableSwipeDismiss,
                onDismissRequest = onDismissRequest,
            ) {
                // MIKO --> side sheets
                CompositionLocalProvider(LocalSheetSide provides SheetSide.BOTTOM) {
                    movableContent()
                }
                // MIKO <--
            }
            // MIKO -->
        }
        // MIKO <--
    }
}

private val dialogProperties = DialogProperties(
    usePlatformDefaultWidth = false,
    // MIKO --> Batch J: edge to edge, so the sheet reaches the bottom edge and pads the navigation
    // bar and the keyboard itself (presentation-core AdaptiveSheet)
    decorFitsSystemWindows = false,
    // MIKO <--
)

// MIKO --> side sheets

/**
 * A dialog window keeps out of a display cutout by default, which would leave a dimmed strip
 * between a side sheet and the physical edge on a notched phone in landscape. The sheet pads the
 * cutout itself (`MikoSideSheet`), so the window may draw into it; restored when the sheet
 * returns to the bottom.
 */
@Composable
private fun SideSheetWindowCutout() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    DisposableEffect(window) {
        val previous = window.attributes.layoutInDisplayCutoutMode
        // Only widen the default; a mode Compose or the theme already chose is left alone.
        val widen = previous == WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
        if (widen) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        onDispose {
            if (widen) window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = previous }
        }
    }
}

/**
 * The edge sheets open from on this window: the placement setting ([setting], the theme's by
 * default) resolved against the live window size. Callers that size a sheet from outside it
 * (`MikoTabbedSheet`, `MikoReaderSheet`) use it to keep a bottom-only height off the side.
 */
@Composable
fun rememberSheetSide(setting: SheetPlacement = LocalSheetPlacement.current): SheetSide {
    val windowSize = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    return remember(setting, windowSize, density) {
        with(density) {
            resolveSheetSide(
                setting = setting,
                windowWidthDp = windowSize.width.toDp().value.toInt(),
                windowHeightDp = windowSize.height.toDp().value.toInt(),
            )
        }
    }
}
// MIKO <--
