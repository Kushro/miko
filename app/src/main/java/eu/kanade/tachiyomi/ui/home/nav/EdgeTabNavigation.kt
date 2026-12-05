package eu.kanade.tachiyomi.ui.home.nav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.core.preference.asState
import eu.kanade.domain.ui.NavStylePreferences
import eu.kanade.domain.ui.model.NavEdgeSide
import eu.kanade.presentation.util.Tab
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.math.roundToInt

// MIKO --> Annex request 2, option 2A: no rail at all; a 24 × 96 dp tab peeks from the edge at
// thumb height and opens the expanded rail (ModalNavRail) as a modal layer. At rest only a 12 dp
// sliver shows, narrower than the start padding of list rows, so it does not sit over their icons
// (r5); it grows to 24 dp with its arrow while touched, dragged or nudging, and stays 24 dp with
// TalkBack on. The touch area is 48 × 96 dp either way.
//
// The back-gesture conflict is handled as the annex says: the main activation is a tap (or an
// inward swipe), which the system does not intercept, and only the tab's own 48 × 96 dp touch
// area is declared as a gesture exclusion rect, so it can be dragged. Hold, then drag, moves it
// along the edge; the position is remembered per orientation. Every few seconds it nudges
// (annex keyframes, 3.6 s cycle), three times per visit, until it has been opened five times;
// never with "Remove animations".

/** Width of the tab at rest: under the 16 dp start padding of list rows, so it never covers their icons. */
private val RestTabWidth = 12.dp

private val TabHeight = 96.dp
private val TouchWidth = 48.dp

/** Room kept clear under the status bar for the tabs' top app bar. */
private val TopBarReserve = 64.dp
private val BottomMargin = 16.dp

/** The arrow (20 dp) is drawn only once the tab is at least this wide. */
private const val ARROW_MIN_WIDTH_DP = 20f

private const val NUDGES_PER_VISIT = 3
private const val NUDGE_REST_MS = 2520L
private val StandardEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Fraction of the free height a TalkBack "move up/down" action moves the tab. */
private const val ACCESSIBILITY_STEP = 0.1f

@Composable
internal fun EdgeTabNavigation(
    tabs: List<Tab>,
    visible: Boolean,
    landscape: Boolean,
    reducedMotion: Boolean,
) {
    val scope = rememberCoroutineScope()
    val preferences = remember { Injekt.get<NavStylePreferences>() }
    val side by remember { preferences.edgeSide().asState(scope) }
    val nudgeEnabled by remember { preferences.edgeNudge().asState(scope) }
    val openCount by remember { preferences.edgeOpenCount().asState(scope) }

    val railState = rememberWideNavigationRailState(WideNavigationRailValue.Collapsed)
    val endSide = side == NavEdgeSide.END
    val open: () -> Unit = {
        preferences.edgeOpenCount().set(openCount + 1)
        scope.launch { railState.expand() }
    }

    // Selection mode or the keyboard hides the navigation: an open modal rail closes with it.
    LaunchedEffect(visible) { if (!visible) railState.collapse() }

    AnimatedVisibility(
        visible = visible && railState.targetValue == WideNavigationRailValue.Collapsed,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = TopBarReserve, bottom = BottomMargin),
        ) {
            val density = LocalDensity.current
            val freeHeightPx = with(density) { (maxHeight - TabHeight).toPx() }.coerceAtLeast(1f)
            // Seeded once per orientation; drags and TalkBack actions write it back to the preference.
            var offset by remember(landscape) {
                mutableFloatStateOf(clampEdgeOffset(preferences.edgeOffset(landscape).get()))
            }
            val haptic = LocalHapticFeedback.current
            val layoutDirection = LocalLayoutDirection.current
            // The inward direction of a horizontal swipe, in screen pixels.
            val inwardSign = if (endSide == (layoutDirection == LayoutDirection.Ltr)) -1f else 1f

            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            var dragging by remember { mutableStateOf(false) }
            val touchExploration = rememberTouchExplorationEnabled()
            val baseWidth by animateFloatAsState(
                targetValue = edgeTabWidthDp(active = pressed || dragging, touchExploration = touchExploration),
                animationSpec = if (reducedMotion) snap() else tween(200, easing = StandardEasing),
                label = "edgeTabWidth",
            )
            // The annex's "nudge" keyframes (24 → 34 → 22 → 26 → 24 dp) as offsets from the rest width.
            val nudge = remember { Animatable(0f) }
            LaunchedEffect(shouldNudgeEdgeTab(nudgeEnabled, openCount, reducedMotion)) {
                if (!shouldNudgeEdgeTab(nudgeEnabled, openCount, reducedMotion)) return@LaunchedEffect
                repeat(NUDGES_PER_VISIT) {
                    delay(NUDGE_REST_MS)
                    nudge.animateTo(10f, tween(288, easing = StandardEasing))
                    nudge.animateTo(-2f, tween(288, easing = StandardEasing))
                    nudge.animateTo(2f, tween(252, easing = StandardEasing))
                    nudge.animateTo(0f, tween(252, easing = StandardEasing))
                }
            }
            val tabWidth = (baseWidth + nudge.value).coerceAtLeast(RestTabWidth.value - 2f)

            val description = stringResource(MKMR.strings.nav_open_navigation_in, currentNavTab(tabs).options.title)
            val moveUp = stringResource(MKMR.strings.nav_move_up)
            val moveDown = stringResource(MKMR.strings.nav_move_down)
            val shape = if (endSide) {
                RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp)
            } else {
                RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
            }

            Box(
                modifier = Modifier
                    .align(if (endSide) Alignment.TopEnd else Alignment.TopStart)
                    .offset { IntOffset(0, (freeHeightPx * offset).roundToInt()) }
                    .size(TouchWidth, TabHeight)
                    // Only this 48 × 96 dp area is taken from the back gesture.
                    .systemGestureExclusion()
                    .pointerInput(freeHeightPx, landscape) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                dragging = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                offset = (offset + amount.y / freeHeightPx).coerceIn(0f, 1f)
                            },
                            onDragEnd = {
                                dragging = false
                                preferences.edgeOffset(landscape).set(offset)
                            },
                            onDragCancel = {
                                dragging = false
                                preferences.edgeOffset(landscape).set(offset)
                            },
                        )
                    }
                    .draggable(
                        state = rememberDraggableState { },
                        orientation = Orientation.Horizontal,
                        onDragStopped = { velocity -> if (velocity * inwardSign > 0f) open() },
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClick = open,
                    )
                    .semantics {
                        contentDescription = description
                        customActions = listOf(
                            CustomAccessibilityAction(moveUp) {
                                offset = (offset - ACCESSIBILITY_STEP).coerceIn(0f, 1f)
                                preferences.edgeOffset(landscape).set(offset)
                                true
                            },
                            CustomAccessibilityAction(moveDown) {
                                offset = (offset + ACCESSIBILITY_STEP).coerceIn(0f, 1f)
                                preferences.edgeOffset(landscape).set(offset)
                                true
                            },
                        )
                    },
            ) {
                Box(
                    modifier = Modifier
                        .align(if (endSide) Alignment.CenterEnd else Alignment.CenterStart)
                        .width(tabWidth.dp)
                        .height(TabHeight)
                        .background(MaterialTheme.colorScheme.primaryContainer, shape),
                    contentAlignment = Alignment.Center,
                ) {
                    // The arrow needs the full 24 dp; the 12 dp sliver at rest is plain colour.
                    if (tabWidth >= ARROW_MIN_WIDTH_DP) {
                        Icon(
                            imageVector = if (endSide) {
                                Icons.AutoMirrored.Outlined.KeyboardArrowLeft
                            } else {
                                Icons.AutoMirrored.Outlined.KeyboardArrowRight
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }

    ModalNavRail(tabs = tabs, state = railState, endSide = endSide)
}
// MIKO <--
