package tachiyomi.presentation.core.components

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource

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
 * - Width from [sideSheetWidthDp], plus the system inset on its own edge (3-button navigation in
 *   landscape, a cutout), so the content keeps its width and 56 dp of the page stays visible.
 * - [SheetSideHeight.Fill] spans the window and pads the status bar, the navigation bar and the
 *   keyboard inside. [SheetSideHeight.Wrap] takes its content's height and sits where
 *   [resolveSheetVerticalPosition] says; it never goes under the status bar, and its bottom edge
 *   rises with the keyboard.
 * - Corners are rounded on the inner side only, and only where the sheet does not touch an edge.
 * - Closes on a scrim tap, back (predictive back on API 34+: the sheet follows the gesture
 *   towards its edge), the TalkBack dismiss action, and a horizontal drag towards its edge. The
 *   drag is a plain `draggable`, not a nested-scroll connection: pagers, sliders and horizontal
 *   lists consume their own drags first, and over-scrolling them never closes the sheet.
 *
 * @param side [SheetSide.LEFT] or [SheetSide.RIGHT].
 * @param enableSwipeDismiss false keeps meaning "the surface does not drag"; back, the scrim and
 *   the close button still close it. True also draws a decorative grabber on the inner edge.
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
    val isRight = side != SheetSide.LEFT
    // +1: the sheet hides towards +x (right edge); -1: towards -x (left edge). Physical, not RTL-aware.
    val edgeSign = if (isRight) 1f else -1f
    val position = resolveSheetVerticalPosition(side, height, alignment)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()
    val currentOnDismissRequest by rememberUpdatedState(onDismissRequest)
    val currentReducedMotion by rememberUpdatedState(reducedMotion)

    // 0 = open, 1 = off screen past its edge. A fraction of the width, so a rotation keeps it valid.
    var hiddenFraction by remember { mutableFloatStateOf(if (animateEntry && !reducedMotion) 1f else 0f) }
    var dismissing by remember { mutableStateOf(false) }
    val motion = remember { SideSheetMotion() }

    fun moveTo(target: Float, spec: AnimationSpec<Float>, then: (() -> Unit)? = null) {
        motion.job?.cancel()
        motion.job = scope.launch {
            if (currentReducedMotion) {
                hiddenFraction = target
            } else {
                animate(initialValue = hiddenFraction, targetValue = target, animationSpec = spec) { value, _ ->
                    hiddenFraction = value
                }
            }
            then?.invoke()
        }
    }

    val animatedDismiss: () -> Unit = remember {
        {
            if (!dismissing) {
                dismissing = true
                moveTo(1f, SideSheetExitSpec) {
                    dismissing = false
                    currentOnDismissRequest()
                }
            }
        }
    }
    val settleOpen: () -> Unit = remember { { moveTo(0f, SideSheetSettleSpec) } }

    LaunchedEffect(Unit) {
        if (hiddenFraction > 0f) moveTo(0f, SideSheetEnterSpec)
    }

    // Composed before the content, so a handler inside it (a nested navigator's pop) wins.
    PredictiveBackHandler(enabled = !dismissing) { progress ->
        try {
            progress.collect { event ->
                if (!currentReducedMotion) {
                    motion.job?.cancel()
                    hiddenFraction = event.progress * PREDICTIVE_BACK_MAX_FRACTION
                }
            }
            animatedDismiss()
        } catch (e: CancellationException) {
            settleOpen()
            throw e
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // Own-edge system inset (navigation bar on a side in phone landscape, a cutout).
        val edgeInsets = WindowInsets.navigationBars
            .union(WindowInsets.displayCutout)
            .only(if (isRight) WindowInsetsSides.Right else WindowInsetsSides.Left)
        val edgeInsetPadding = edgeInsets.asPaddingValues()
        val edgeInsetDp = if (isRight) {
            edgeInsetPadding.calculateRightPadding(layoutDirection)
        } else {
            edgeInsetPadding.calculateLeftPadding(layoutDirection)
        }
        val windowWidthDp = maxWidth.value.toInt()
        val surfaceWidth = (sideSheetWidthDp(windowWidthDp, width).dp + edgeInsetDp)
            .coerceAtMost((windowWidthDp - SHEET_SIDE_PAGE_PEEK_DP).coerceAtLeast(0).dp)
        val surfaceWidthPx = with(density) { surfaceWidth.toPx() }.coerceAtLeast(1f)
        val positionalThresholdPx = with(density) { DRAG_DISMISS_DISTANCE.toPx() }
        val velocityThresholdPx = with(density) { DRAG_DISMISS_VELOCITY.toPx() }

        // The scrim: the dialog window's dim. Not a TalkBack stop (the pane has a dismiss action).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(interactionSource = null, indication = null, onClick = animatedDismiss)
                .clearAndSetSemantics {},
        )

        val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
        // A sheet that pads the top inside itself keeps the status bar's room while the bar is
        // hidden: the reader shows and hides it between the quick sheet's tabs, and the header
        // must not jump.
        val stableTopInsets = WindowInsets.statusBarsIgnoringVisibility
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Top)
        val bottomBarAndIme = WindowInsets.navigationBars.union(WindowInsets.ime).only(WindowInsetsSides.Bottom)
        // Outside the surface: where it must not reach. Inside: what it pads under itself.
        val (outerInsets, innerVertical) = when (position) {
            SheetVerticalPosition.FILL -> NoInsets to stableTopInsets.union(bottomBarAndIme)
            SheetVerticalPosition.TOP -> bottomBarAndIme to stableTopInsets
            SheetVerticalPosition.CENTER -> topInsets.union(bottomBarAndIme) to NoInsets
            SheetVerticalPosition.BOTTOM -> topInsets.union(WindowInsets.ime.only(WindowInsetsSides.Bottom)) to
                WindowInsets.navigationBars.exclude(WindowInsets.ime).only(WindowInsetsSides.Bottom)
        }
        val corner = MaterialTheme.shapes.extraLarge.topStart
        val shape = sideSheetShape(isRight, position, corner)
        val grabberColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = GRABBER_ALPHA)
        val paneTitleText = stringResource(MKMR.strings.side_sheet_pane_title)
        val dismissLabel = stringResource(MKMR.strings.side_sheet_close)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(outerInsets),
            contentAlignment = sideSheetAlignment(isRight, position),
        ) {
            Surface(
                modifier = Modifier
                    .width(surfaceWidth)
                    .then(if (position == SheetVerticalPosition.FILL) Modifier.fillMaxHeight() else Modifier)
                    .graphicsLayer { translationX = hiddenFraction * size.width * edgeSign }
                    .draggable(
                        state = rememberDraggableState { delta ->
                            hiddenFraction = (hiddenFraction + delta * edgeSign / surfaceWidthPx).coerceIn(0f, 1f)
                        },
                        orientation = Orientation.Horizontal,
                        enabled = enableSwipeDismiss && !dismissing,
                        onDragStarted = { motion.job?.cancel() },
                        onDragStopped = { velocity ->
                            val towardsEdge = velocity * edgeSign
                            val shouldDismiss = when {
                                towardsEdge > velocityThresholdPx -> true
                                towardsEdge < -velocityThresholdPx -> false
                                else -> hiddenFraction * surfaceWidthPx > positionalThresholdPx
                            }
                            if (shouldDismiss) animatedDismiss() else settleOpen()
                        },
                    )
                    .semantics {
                        paneTitle = paneTitleText
                        dismiss(label = dismissLabel) {
                            animatedDismiss()
                            true
                        }
                    }
                    .then(modifier),
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Box(
                    modifier = Modifier
                        .then(
                            if (enableSwipeDismiss) {
                                Modifier.drawWithContent {
                                    drawContent()
                                    // Decorative grabber, centred on the inner edge: drawn, not laid out,
                                    // so it takes no space, no touches and no TalkBack focus.
                                    val w = GRABBER_THICKNESS.toPx()
                                    val h = GRABBER_LENGTH.toPx()
                                    val inset = GRABBER_INSET.toPx()
                                    val x = if (isRight) inset else size.width - inset - w
                                    drawRoundRect(
                                        color = grabberColor,
                                        topLeft = Offset(x, (size.height - h) / 2f),
                                        size = Size(w, h),
                                        cornerRadius = CornerRadius(w / 2f, w / 2f),
                                    )
                                }
                            } else {
                                Modifier
                            },
                        )
                        .windowInsetsPadding(edgeInsets.union(innerVertical)),
                    propagateMinConstraints = true,
                ) {
                    CompositionLocalProvider(LocalSideSheetDismiss provides animatedDismiss) {
                        content()
                    }
                }
            }
        }
    }
}

/** Where the surface sits in the window. Physical edges: "Left" stays left in an RTL locale. */
private fun sideSheetAlignment(isRight: Boolean, position: SheetVerticalPosition): Alignment = when (position) {
    SheetVerticalPosition.TOP -> if (isRight) AbsoluteAlignment.TopRight else AbsoluteAlignment.TopLeft
    SheetVerticalPosition.BOTTOM -> if (isRight) AbsoluteAlignment.BottomRight else AbsoluteAlignment.BottomLeft
    SheetVerticalPosition.FILL,
    SheetVerticalPosition.CENTER,
    -> if (isRight) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft
}

/**
 * Rounded on the inner side, square on the sheet's own edge and wherever it touches the top or
 * the bottom of the window.
 */
private fun sideSheetShape(
    isRight: Boolean,
    position: SheetVerticalPosition,
    corner: CornerSize,
): AbsoluteRoundedCornerShape {
    val innerTop = if (position == SheetVerticalPosition.TOP) ZeroCornerSize else corner
    val innerBottom = if (position == SheetVerticalPosition.BOTTOM) ZeroCornerSize else corner
    // AbsoluteRoundedCornerShape(topLeft, topRight, bottomRight, bottomLeft)
    return if (isRight) {
        AbsoluteRoundedCornerShape(innerTop, ZeroCornerSize, ZeroCornerSize, innerBottom)
    } else {
        AbsoluteRoundedCornerShape(ZeroCornerSize, innerTop, innerBottom, ZeroCornerSize)
    }
}

/** The running slide, so a drag or a back gesture can take over from it. */
private class SideSheetMotion {
    var job: Job? = null
}

private val NoInsets = WindowInsets(0, 0, 0, 0)

/** Token `sheet`: 350 ms; decelerate in, accelerate out (DESIGN-target "Motion"). */
private const val SIDE_SHEET_DURATION_MS = 350
private val SideSheetEnterSpec = tween<Float>(SIDE_SHEET_DURATION_MS, easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f))
private val SideSheetExitSpec = tween<Float>(SIDE_SHEET_DURATION_MS, easing = CubicBezierEasing(0.3f, 0f, 1f, 1f))
private val SideSheetSettleSpec = tween<Float>(SIDE_SHEET_DURATION_MS, easing = FastOutSlowInEasing)

/** How far the predictive back gesture moves the sheet towards its edge, as a share of its width. */
private const val PREDICTIVE_BACK_MAX_FRACTION = 0.1f

/** Same thresholds as the bottom sheet's anchored drag. */
private val DRAG_DISMISS_DISTANCE = 56.dp
private val DRAG_DISMISS_VELOCITY = 125.dp

private val GRABBER_THICKNESS = 4.dp
private val GRABBER_LENGTH = 32.dp
private val GRABBER_INSET = 6.dp
private const val GRABBER_ALPHA = 0.4f
// MIKO <--
