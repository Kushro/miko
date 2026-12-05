package eu.kanade.tachiyomi.ui.home.nav

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import eu.kanade.core.preference.asState
import eu.kanade.domain.ui.NavStylePreferences
import eu.kanade.domain.ui.model.NavFabPosition
import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.presentation.util.Tab
import tachiyomi.presentation.core.components.material.LocalFloatingNavBottomInset
import tachiyomi.presentation.core.components.material.LocalOwnFabReporter
import tachiyomi.presentation.core.components.material.OwnFabReporter
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> Annex request 2: the navigation styles other than "Classic", wired into HomeScreen
// through three calls: [MikoNavStartBar], [MikoNavBottomBar] and [MikoNavContentHost].

/** Scroll distance in one direction before a hide-on-scroll control reacts. */
private val CollapseThreshold = 24.dp

/**
 * Shared state of the home navigation: whether scrolling collapsed the 2C toolbar or hid the 2D
 * bar, and the floating action buttons the tabs report (so 2E can move out of their way).
 */
@Stable
internal class MikoNavController : OwnFabReporter {
    var collapsed by mutableStateOf(false)
        private set

    /** Set from composition: whether the current style may collapse at all. */
    internal var collapseEnabled = false
    internal var thresholdPx = 1f

    private var accumulated = 0f
    private val ownFabs = mutableStateMapOf<Any, Float>()

    /** Horizontal centre (fraction of the width, from the left) of a FAB a tab shows, if any. */
    val ownFabCenter: Float? get() = ownFabs.values.firstOrNull()

    override fun report(key: Any, centerXFraction: Float?) {
        if (centerXFraction == null) {
            ownFabs.remove(key)
        } else if (ownFabs[key] != centerXFraction) {
            ownFabs[key] = centerXFraction
        }
    }

    fun expand() {
        accumulated = 0f
        collapsed = false
    }

    fun onScroll(delta: Float) {
        if (!collapseEnabled) {
            if (collapsed) expand()
            return
        }
        val (next, sum) = nextCollapsed(collapsed, accumulated, delta, thresholdPx)
        accumulated = sum
        if (next != collapsed) collapsed = next
    }

    /** Observes the tabs' lists without consuming anything. */
    val scrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            onScroll(consumed.y)
            return Offset.Zero
        }
    }
}

@Composable
internal fun rememberMikoNavController(): MikoNavController = remember { MikoNavController() }

/** The style the user picked; read once by HomeScreen to decide between classic and Miko slots. */
@Composable
internal fun rememberNavStyle(): NavStyle {
    val scope = rememberCoroutineScope()
    val preferences = remember { Injekt.get<NavStylePreferences>() }
    val style by remember { preferences.navStyle().asState(scope) }
    return style
}

/**
 * The navigation is hidden in selection mode ([visible] from `HomeScreen.showBottomNav`) and while
 * the keyboard is open.
 */
@Composable
internal fun mikoNavVisible(visible: Boolean): Boolean = visible && !WindowInsets.isImeVisible

/** Start slot of the home Scaffold: the 2B rail. */
@Composable
internal fun MikoNavStartBar(style: NavStyle, tabs: List<Tab>, visible: Boolean) {
    if (style != NavStyle.COLLAPSIBLE_RAIL) return
    val preferences = remember { Injekt.get<NavStylePreferences>() }
    val scope = rememberCoroutineScope()
    val showLabels by remember { preferences.railLabels().asState(scope) }
    CollapsibleRailNavigation(tabs = tabs, showLabels = showLabels, visible = mikoNavVisible(visible))
}

/** Bottom slot of the home Scaffold: the 2D short bar. */
@Composable
internal fun MikoNavBottomBar(style: NavStyle, tabs: List<Tab>, visible: Boolean, controller: MikoNavController) {
    if (style != NavStyle.SHORT_BAR) return
    ShortBarNavigation(
        tabs = tabs,
        visible = mikoNavVisible(visible) && !controller.collapsed,
    )
}

/**
 * Wraps the tab content: watches its scrolling, tells its Scaffolds how much room a floating
 * style needs at the bottom, and draws the floating styles (2A, 2C, 2E) on top of it.
 */
@Composable
internal fun MikoNavContentHost(
    style: NavStyle,
    tabs: List<Tab>,
    visible: Boolean,
    controller: MikoNavController,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val preferences = remember { Injekt.get<NavStylePreferences>() }
    val navVisible = mikoNavVisible(visible)
    val touchExploration = rememberTouchExplorationEnabled()
    val reducedMotion = rememberReducedMotion()
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val toolbarShrink by remember { preferences.toolbarShrinkOnScroll().asState(scope) }
    val shortBarHide by remember { preferences.shortBarHideOnScroll().asState(scope) }
    val fabPosition by remember { preferences.fabPosition().asState(scope) }
    val fabFree by remember(landscape) { preferences.fabFreePosition(landscape).asState(scope) }
    val fabIcon by remember { preferences.fabIcon().asState(scope) }

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    SideEffect {
        controller.thresholdPx = with(density) { CollapseThreshold.toPx() }
        controller.collapseEnabled = when (style) {
            NavStyle.FLOATING_TOOLBAR -> canCollapseOnScroll(toolbarShrink, touchExploration)
            NavStyle.SHORT_BAR -> canCollapseOnScroll(shortBarHide, touchExploration)
            else -> false
        }
    }

    // A new tab starts with the navigation fully shown.
    val currentTab = LocalTabNavigator.current.current
    LaunchedEffect(currentTab, style, touchExploration) { controller.expand() }

    val ownFabSide = controller.ownFabCenter?.let { fromLeft ->
        val fromStart = if (layoutDirection == LayoutDirection.Rtl) 1f - fromLeft else fromLeft
        sideOf(fromStart, 1f)
    }
    val fabZone = avoidOwnFab(NavFabZone.of(fabPosition, fabFree), ownFabSide)
    val bottomInset = floatingNavBottomInsetDp(style, fabZone, navVisible).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(controller.scrollConnection),
    ) {
        CompositionLocalProvider(
            LocalFloatingNavBottomInset provides bottomInset,
            LocalOwnFabReporter provides controller,
        ) {
            content()
        }
        when (style) {
            NavStyle.EDGE_TAB -> EdgeTabNavigation(
                tabs = tabs,
                visible = navVisible,
                landscape = landscape,
                reducedMotion = reducedMotion,
            )
            NavStyle.FLOATING_TOOLBAR -> FloatingToolbarNavigation(
                tabs = tabs,
                visible = navVisible,
                expanded = !controller.collapsed,
                onExpand = controller::expand,
            )
            NavStyle.FAB_MENU -> FabMenuNavigation(
                tabs = tabs,
                visible = navVisible,
                zone = fabZone,
                icon = fabIcon,
                draggable = fabPosition == NavFabPosition.FREE,
                onZoneChange = { preferences.fabFreePosition(landscape).set(it.fraction.encode()) },
                reducedMotion = reducedMotion,
            )
            NavStyle.COLLAPSIBLE_RAIL,
            NavStyle.SHORT_BAR,
            NavStyle.CLASSIC,
            -> Unit
        }
    }
}
// MIKO <--
