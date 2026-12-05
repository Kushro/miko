package eu.kanade.tachiyomi.ui.home.nav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuOpen
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalWideNavigationRail
import androidx.compose.material3.NavigationItemIconPosition
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults.rememberTooltipPositionProvider
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailState
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.util.Tab
import kotlinx.coroutines.launch
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource

// MIKO --> Annex request 2, options 2A and 2B.
//
// 2B is a 56 dp icons-only rail (80 dp with "Show labels in the rail") with a menu button on
// top that opens the expanded rail as a modal layer with labels. The collapsed rail is plain
// Compose: Material 3's WideNavigationRail is 96 dp wide when collapsed, wider than the 80 dp
// rail it replaces. The expanded layer is Material 3's ModalWideNavigationRail (hideOnCollapse),
// shared with the 2A edge tab: focus moves into it, Back or a tap outside closes it.

private val RailWidth = 56.dp
private val RailWidthWithLabels = 80.dp

@Composable
internal fun CollapsibleRailNavigation(tabs: List<Tab>, showLabels: Boolean, visible: Boolean) {
    val scope = rememberCoroutineScope()
    val railState = rememberWideNavigationRailState(WideNavigationRailValue.Collapsed)
    val current = currentNavTab(tabs)
    val select = rememberTabSelector()
    // Selection mode or the keyboard hides the navigation: an open modal rail closes with it.
    LaunchedEffect(visible) { if (!visible) railState.collapse() }

    AnimatedVisibility(visible = visible, enter = expandHorizontally(), exit = shrinkHorizontally()) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(if (showLabels) RailWidthWithLabels else RailWidth)
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start),
                    )
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                IconButton(onClick = { scope.launch { railState.expand() } }) {
                    Icon(
                        imageVector = Icons.Outlined.Menu,
                        contentDescription = stringResource(MKMR.strings.nav_open_menu),
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .selectableGroup(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                ) {
                    tabs.forEach { tab ->
                        key(tab.key) {
                            CollapsedRailItem(
                                tab = tab,
                                selected = tab == current,
                                showLabel = showLabels,
                                onClick = { select(tab) },
                            )
                        }
                    }
                }
            }
        }
    }

    ModalNavRail(tabs = tabs, state = railState, endSide = false)
}

/** One destination of the collapsed rail: indicator pill, icon, optional name, tooltip on hold. */
@Composable
private fun CollapsedRailItem(tab: Tab, selected: Boolean, showLabel: Boolean, onClick: () -> Unit) {
    val title = tab.options.title
    val badge = rememberNavBadge(tab)
    TooltipBox(
        positionProvider = rememberTooltipPositionProvider(TooltipAnchorPosition.End),
        tooltip = { PlainTooltip { Text(title) } },
        state = rememberTooltipState(),
        focusable = false,
    ) {
        Column(
            modifier = Modifier
                .width(if (showLabel) RailWidthWithLabels else RailWidth)
                .heightIn(min = 48.dp)
                .selectable(selected = selected, role = Role.Tab, onClick = onClick),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(width = if (showLabel) 56.dp else 48.dp, height = 32.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(
                    LocalContentColor provides if (selected) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                ) {
                    NavTabIcon(tab = tab, badge = badge, iconDescription = if (showLabel) null else title)
                }
            }
            if (showLabel) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/**
 * The expanded rail as a modal layer: every destination with its icon, name and badge. Choosing
 * one closes it. [endSide] mirrors it to the end edge for a 2A tab on the right, by flipping the
 * layout direction of the rail and restoring it for its content.
 */
@Composable
internal fun ModalNavRail(tabs: List<Tab>, state: WideNavigationRailState, endSide: Boolean) {
    val scope = rememberCoroutineScope()
    val select = rememberTabSelector()
    val current = currentNavTab(tabs)
    val contentDirection = LocalLayoutDirection.current
    val railDirection = when {
        !endSide -> contentDirection
        contentDirection == LayoutDirection.Ltr -> LayoutDirection.Rtl
        else -> LayoutDirection.Ltr
    }
    CompositionLocalProvider(LocalLayoutDirection provides railDirection) {
        ModalWideNavigationRail(
            state = state,
            hideOnCollapse = true,
            header = {
                CompositionLocalProvider(LocalLayoutDirection provides contentDirection) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { scope.launch { state.collapse() } }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.MenuOpen,
                                contentDescription = stringResource(MKMR.strings.nav_close_navigation),
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                }
            },
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides contentDirection) {
                tabs.forEach { tab ->
                    key(tab.key) {
                        val badge = rememberNavBadge(tab)
                        WideNavigationRailItem(
                            selected = tab == current,
                            onClick = {
                                select(tab)
                                scope.launch { state.collapse() }
                            },
                            icon = { NavTabIcon(tab = tab, badge = badge, iconDescription = null) },
                            label = { Text(text = tab.options.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            railExpanded = true,
                            iconPosition = NavigationItemIconPosition.Start,
                        )
                    }
                }
            }
        }
    }
}
// MIKO <--
