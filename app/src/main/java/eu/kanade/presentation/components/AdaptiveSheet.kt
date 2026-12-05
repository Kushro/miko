package eu.kanade.presentation.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cafe.adriel.voyager.core.annotation.InternalVoyagerApi
import cafe.adriel.voyager.core.lifecycle.DisposableEffectIgnoringConfiguration
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.presentation.util.ScreenTransition
import tachiyomi.presentation.core.components.LocalSheetPlacement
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

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = dialogProperties,
    ) {
        AdaptiveSheetImpl(
            modifier = modifier,
            isTabletUi = isTabletUi,
            enableSwipeDismiss = enableSwipeDismiss,
            onDismissRequest = onDismissRequest,
        ) {
            content()
        }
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
