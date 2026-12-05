package eu.kanade.tachiyomi.ui.home.nav

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.util.Tab
import kotlinx.coroutines.launch
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

// MIKO --> Annex request 2, option 2E: one button naming the current section, with three dots
// that wave a few times (annex "wave" keyframes, 2.4 s, 120 ms apart), that turns into a close
// button and unfolds every destination one after another. Opening upwards it is Material 3's
// FloatingActionButtonMenu with FloatingActionButtonMenuItem; the expanded button is a
// ToggleFloatingActionButton. The collapsed button is drawn by hand because the toggle button is
// a fixed 56 dp square and cannot hold the section name. Every zone sits in the lower band, so
// the menu opens upwards; the hand-made downward menu (same pills) is kept for a zone that would
// open downwards (menuDirection).
//
// Position: Center / Bottom left / Bottom right, or Free: hold, then drag; on release it snaps to
// the nearest bottom corner, bottom centre or side-edge middle (NavFabZone), inside the safe
// drawing and system gesture insets and within the lower band (freeFabArea), never over the top
// app bar or its tabs; the zone is stored per orientation.

private val ScreenMargin = 16.dp
private val TopBarReserve = 64.dp

/** A tab row under the top app bar (Explore, Library categories): the free band stays below it. */
private val TabRowReserve = 48.dp

/** FloatingActionButtonMenu pads its button 16 dp on the sides and below (FabMenuPadding*). */
private val MenuButtonPadding = 16.dp
private val ButtonHeight = 56.dp
private val FallbackButtonWidth = 150.dp

private const val WAVES = 3
private const val WAVE_CYCLE_MS = 2400
private const val WAVE_DOT_DELAY_MS = 120
private const val WAVE_TOTAL_MS = WAVE_CYCLE_MS + 2 * WAVE_DOT_DELAY_MS
private const val MENU_STAGGER_MS = 40

@Composable
internal fun FabMenuNavigation(
    tabs: List<Tab>,
    visible: Boolean,
    zone: NavFabZone,
    draggable: Boolean,
    onZoneChange: (NavFabZone) -> Unit,
    reducedMotion: Boolean,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(visible) { if (!visible) expanded = false }
    BackHandler(enabled = expanded) { expanded = false }

    AnimatedVisibility(visible = visible && expanded, enter = fadeIn(), exit = fadeOut()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                .pointerInput(Unit) { detectTapGestures { expanded = false } }
                // The close button and Back say the same to TalkBack.
                .clearAndSetSemantics {},
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.8f),
        exit = fadeOut() + scaleOut(targetScale = 0.8f),
    ) {
        FabMenuLayout(
            tabs = tabs,
            expanded = expanded,
            onExpandedChange = { expanded = it },
            zone = zone,
            draggable = draggable,
            onZoneChange = onZoneChange,
            reducedMotion = reducedMotion,
        )
    }
}

@Composable
private fun FabMenuLayout(
    tabs: List<Tab>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    zone: NavFabZone,
    draggable: Boolean,
    onZoneChange: (NavFabZone) -> Unit,
    reducedMotion: Boolean,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val rtl = layoutDirection == LayoutDirection.Rtl
        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current

        var buttonSize by remember { mutableStateOf(IntSize.Zero) }
        val anchorWidth = buttonSize.width.takeIf { it > 0 } ?: with(density) { FallbackButtonWidth.roundToPx() }
        val anchorHeight = buttonSize.height.takeIf { it > 0 } ?: with(density) { ButtonHeight.roundToPx() }

        // The window: safe drawing and system gesture insets and a 16 dp margin.
        val insets = WindowInsets.safeDrawing.union(WindowInsets.systemGestures)
        val margin = with(density) { ScreenMargin.roundToPx() }
        val window = NavRect(
            left = insets.getLeft(density, layoutDirection) + margin,
            top = insets.getTop(density) + margin,
            right = constraints.maxWidth - insets.getRight(density, layoutDirection) - margin,
            bottom = constraints.maxHeight - insets.getBottom(density) - margin,
        )
        // The button lives in the lower band, clear of the top app bar and its tabs; the open menu
        // (modal, over a scrim) may still rise up to the top bar.
        val area = freeFabArea(
            window = window,
            topReserve = with(density) { (TopBarReserve + TabRowReserve).roundToPx() },
            buttonHeight = anchorHeight,
        )
        val menuBounds = window.copy(
            top = (window.top + with(density) { TopBarReserve.roundToPx() }).coerceAtMost(area.top),
        )

        /** Zones speak of start and end; the layout below works in left/right pixels. */
        fun leftFraction(zone: NavFabZone): NavFraction =
            if (rtl) NavFraction(1f - zone.fraction.x, zone.fraction.y) else zone.fraction

        val target = placeInArea(leftFraction(zone), anchorWidth, anchorHeight, area)
        val position = remember { Animatable(IntOffset(target.x, target.y), IntOffset.VectorConverter) }
        var placed by remember { mutableStateOf(false) }
        LaunchedEffect(target, reducedMotion) {
            val goal = IntOffset(target.x, target.y)
            if (!placed || reducedMotion) {
                position.snapTo(goal)
            } else {
                position.animateTo(goal, spring(dampingRatio = Spring.DampingRatioLowBouncy))
            }
            placed = buttonSize != IntSize.Zero
        }

        // The drag handler outlives recompositions (rotation, a longer section name): read live values.
        val currentArea by rememberUpdatedState(area)
        val currentAnchor by rememberUpdatedState(IntSize(anchorWidth, anchorHeight))
        val currentOnZoneChange by rememberUpdatedState(onZoneChange)
        val dragModifier = if (draggable && !expanded) {
            Modifier.pointerInput(rtl) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                    onDrag = { change, amount ->
                        change.consume()
                        val area = currentArea
                        val size = currentAnchor
                        val next = IntOffset(
                            (position.value.x + amount.x.roundToInt())
                                .coerceIn(area.left, (area.right - size.width).coerceAtLeast(area.left)),
                            (position.value.y + amount.y.roundToInt())
                                .coerceIn(area.top, (area.bottom - size.height).coerceAtLeast(area.top)),
                        )
                        scope.launch { position.snapTo(next) }
                    },
                    onDragEnd = {
                        val area = currentArea
                        val size = currentAnchor
                        val dropped = fractionInArea(
                            NavPoint(position.value.x, position.value.y),
                            size.width,
                            size.height,
                            area,
                        )
                        val fromStart = if (rtl) NavFraction(1f - dropped.x, dropped.y) else dropped
                        val snapped = NavFabZone.nearest(fromStart, area.width.toFloat(), area.height.toFloat())
                        currentOnZoneChange(snapped)
                        val goal = placeInArea(leftFraction(snapped), size.width, size.height, area)
                        scope.launch { position.animateTo(IntOffset(goal.x, goal.y), spring()) }
                    },
                )
            }
        } else {
            Modifier
        }

        val direction = menuDirection(zone)
        val relativeAlign = menuAlign(zone)
        val absoluteAlign = when {
            !rtl || relativeAlign == NavMenuAlign.CENTER -> relativeAlign
            relativeAlign == NavMenuAlign.START -> NavMenuAlign.END
            else -> NavMenuAlign.START
        }
        val horizontalAlignment = when (relativeAlign) {
            NavMenuAlign.START -> Alignment.Start
            NavMenuAlign.CENTER -> Alignment.CenterHorizontally
            NavMenuAlign.END -> Alignment.End
        }
        val buttonPadding = if (direction == NavMenuDirection.UP) with(density) { MenuButtonPadding.roundToPx() } else 0

        val button: @Composable () -> Unit = {
            SectionButton(
                tabs = tabs,
                expanded = expanded,
                onToggle = { onExpandedChange(!expanded) },
                alignment = horizontalAlignment,
                reducedMotion = reducedMotion,
                draggable = draggable,
                onMoveToOtherSide = { onZoneChange(zone.mirrored()) },
                onCollapsedSize = { buttonSize = it },
                modifier = dragModifier,
            )
        }

        Layout(
            content = {
                if (direction == NavMenuDirection.UP) {
                    UpwardMenu(
                        tabs = tabs,
                        expanded = expanded,
                        horizontalAlignment = horizontalAlignment,
                        onSelect = { onExpandedChange(false) },
                        button = button,
                    )
                } else {
                    DownwardMenu(
                        tabs = tabs,
                        expanded = expanded,
                        horizontalAlignment = horizontalAlignment,
                        reducedMotion = reducedMotion,
                        onSelect = { onExpandedChange(false) },
                        button = button,
                    )
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            val topLeft = position.value
            // FloatingActionButtonMenu's own padding sits in the screen margin around the button.
            val anchor = NavRect(
                left = topLeft.x - buttonPadding,
                top = topLeft.y,
                right = topLeft.x + anchorWidth + buttonPadding,
                bottom = topLeft.y + anchorHeight + buttonPadding,
            )
            val menuArea = NavRect(
                left = menuBounds.left - buttonPadding,
                top = menuBounds.top - buttonPadding,
                right = menuBounds.right + buttonPadding,
                bottom = menuBounds.bottom + buttonPadding,
            )
            val placeable = measurables.first().measure(
                Constraints(
                    maxWidth = menuArea.width.coerceAtLeast(0),
                    maxHeight = menuMaxHeight(anchor, direction, menuArea).coerceAtLeast(0),
                ),
            )
            val menuTopLeft = placeMenu(anchor, placeable.width, placeable.height, direction, absoluteAlign, menuArea)
            layout(constraints.maxWidth, constraints.maxHeight) {
                placeable.place(menuTopLeft.x, menuTopLeft.y)
            }
        }
    }
}

/** Material 3's menu: the destinations rise from the button, the nearest first. */
@Composable
private fun UpwardMenu(
    tabs: List<Tab>,
    expanded: Boolean,
    horizontalAlignment: Alignment.Horizontal,
    onSelect: () -> Unit,
    button: @Composable () -> Unit,
) {
    val current = currentNavTab(tabs)
    val select = rememberTabSelector()
    FloatingActionButtonMenu(
        expanded = expanded,
        button = button,
        horizontalAlignment = horizontalAlignment,
    ) {
        tabs.forEach { tab ->
            key(tab.key) {
                val badge = rememberNavBadge(tab)
                val isCurrent = tab == current
                FloatingActionButtonMenuItem(
                    onClick = {
                        onSelect()
                        select(tab)
                    },
                    text = { Text(text = tab.options.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { NavTabIcon(tab = tab, badge = badge, iconDescription = null) },
                    modifier = Modifier.semantics { selected = isCurrent },
                    containerColor = if (isCurrent) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (isCurrent) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                )
            }
        }
    }
}

/** The same pills unfolding downwards, for a button near the top of the screen. */
@Composable
private fun DownwardMenu(
    tabs: List<Tab>,
    expanded: Boolean,
    horizontalAlignment: Alignment.Horizontal,
    reducedMotion: Boolean,
    onSelect: () -> Unit,
    button: @Composable () -> Unit,
) {
    val current = currentNavTab(tabs)
    val select = rememberTabSelector()
    Column(horizontalAlignment = horizontalAlignment) {
        button()
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(top = 8.dp),
            horizontalAlignment = horizontalAlignment,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            tabs.forEachIndexed { index, tab ->
                key(tab.key) {
                    val delay = if (reducedMotion) 0 else index * MENU_STAGGER_MS
                    AnimatedVisibility(
                        visible = expanded,
                        enter = fadeIn(tween(200, delayMillis = delay)) +
                            scaleIn(tween(300, delayMillis = delay), initialScale = 0.8f) +
                            slideInVertically(tween(300, delayMillis = delay)) { -it / 2 },
                        exit = fadeOut(tween(150)),
                    ) {
                        MenuPill(
                            tab = tab,
                            isCurrent = tab == current,
                            onClick = {
                                onSelect()
                                select(tab)
                            },
                        )
                    }
                }
            }
        }
    }
}

/** A destination of the downward menu, drawn like FloatingActionButtonMenuItem (56 dp). */
@Composable
private fun MenuPill(tab: Tab, isCurrent: Boolean, onClick: () -> Unit) {
    val badge = rememberNavBadge(tab)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
        contentColor = if (isCurrent) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
        shadowElevation = 2.dp,
        modifier = Modifier.semantics { selected = isCurrent },
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = ButtonHeight)
                .padding(start = 20.dp, end = 26.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavTabIcon(tab = tab, badge = badge, iconDescription = null)
            Spacer(Modifier.width(12.dp))
            Text(
                text = tab.options.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Collapsed: the current section, its badge and the waving dots, 56 dp high, one TalkBack stop
 * ("Navigation, Library. Collapsed"). Expanded: Material 3's toggle button with a close icon.
 */
@Composable
private fun SectionButton(
    tabs: List<Tab>,
    expanded: Boolean,
    onToggle: () -> Unit,
    alignment: Alignment.Horizontal,
    reducedMotion: Boolean,
    draggable: Boolean,
    onMoveToOtherSide: () -> Unit,
    onCollapsedSize: (IntSize) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current = currentNavTab(tabs)
    val badge = rememberNavBadge(current)
    val title = current.options.title
    // The other destinations' badges: a dot on the collapsed button and read after its name.
    val otherBadges = rememberOtherNavBadges(tabs, current)
    val description = navSummaryDescription(
        current = navItemDescription(stringResource(MKMR.strings.nav_fab_description, title), badge?.description),
        others = otherBadges,
    )
    val collapsedState = stringResource(MKMR.strings.nav_state_collapsed)
    val expandedState = stringResource(MKMR.strings.nav_state_expanded)
    val closeLabel = stringResource(MKMR.strings.nav_close_navigation)
    val moveLabel = stringResource(MKMR.strings.nav_move_other_side)
    val contentAlignment = when (alignment) {
        Alignment.Start -> Alignment.BottomStart
        Alignment.End -> Alignment.BottomEnd
        else -> Alignment.BottomCenter
    }

    AnimatedContent(
        targetState = expanded,
        transitionSpec = {
            (fadeIn(tween(150)) + scaleIn(initialScale = 0.85f)) togetherWith fadeOut(tween(100)) using
                SizeTransform(clip = false)
        },
        contentAlignment = contentAlignment,
        label = "sectionButton",
    ) { isExpanded ->
        if (isExpanded) {
            ToggleFloatingActionButton(
                checked = true,
                onCheckedChange = { onToggle() },
                modifier = Modifier.semantics {
                    contentDescription = closeLabel
                    stateDescription = expandedState
                },
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = null,
                    modifier = Modifier.animateIcon({ checkedProgress }),
                )
            }
        } else {
            Surface(
                onClick = onToggle,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shadowElevation = 3.dp,
                modifier = modifier
                    .onSizeChanged(onCollapsedSize)
                    .semantics {
                        contentDescription = description
                        stateDescription = collapsedState
                        if (draggable) {
                            customActions = listOf(
                                CustomAccessibilityAction(moveLabel) {
                                    onMoveToOtherSide()
                                    true
                                },
                            )
                        }
                    },
            ) {
                Box(modifier = Modifier.clearAndSetSemantics {}) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = ButtonHeight)
                            .padding(start = 16.dp, end = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NavTabIcon(tab = current, badge = badge, iconDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 180.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        WavingDots(waveKey = current, reducedMotion = reducedMotion)
                    }
                    if (otherBadges.isNotEmpty()) {
                        OtherNavBadgesDot(
                            description = otherBadges.joinToString(". "),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 8.dp, end = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The "…" of the button: three 4 dp dots that wave [WAVES] times when the section changes, then
 * rest (nothing moves at rest, WCAG 2.2.2). Still with "Remove animations".
 */
@Composable
private fun WavingDots(waveKey: Any, reducedMotion: Boolean) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(waveKey, reducedMotion) {
        progress.snapTo(0f)
        if (reducedMotion) return@LaunchedEffect
        repeat(WAVES) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(WAVE_TOTAL_MS, easing = LinearEasing))
        }
        progress.snapTo(0f)
    }
    val color = LocalContentColor.current
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(3) { index ->
            Box(
                modifier = Modifier
                    .offset {
                        val elapsed = progress.value * WAVE_TOTAL_MS - index * WAVE_DOT_DELAY_MS
                        val cycle = (elapsed / WAVE_CYCLE_MS).coerceIn(0f, 1f)
                        IntOffset(0, dotWaveOffsetDp(cycle).dp.roundToPx())
                    }
                    .size(4.dp)
                    .background(color, CircleShape),
            )
        }
    }
}
// MIKO <--
