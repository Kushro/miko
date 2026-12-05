package eu.kanade.tachiyomi.ui.home.nav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.core.preference.asState
import eu.kanade.domain.ui.NavStylePreferences
import eu.kanade.domain.ui.model.NavToolbarAnchor
import eu.kanade.presentation.util.Tab
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> Annex request 2, option 2C: Material 3's HorizontalFloatingToolbar with every
// destination; the current one is the toolbar's content (with its name) and the others are its
// leading and trailing content, so "collapsed" leaves a pill with the current section. Scrolling
// down collapses it, scrolling up or tapping the pill expands it; with TalkBack on it never
// collapses (MikoNavContentHost). The lists add 96 dp at the bottom through the Scaffold inset.
// Shrunk, the pill carries a dot when another destination has a badge.

private val ScreenMargin = 16.dp
private val ItemHeight = 48.dp
private val ItemWidth = 56.dp
private val CompactItemWidth = 48.dp
private val ToolbarPadding = 8.dp

/** Icon (24) + gap (8) + pill padding (16 + 20) around the current destination's name. */
private val CurrentItemChrome = 68.dp
private val MinLabelWidth = 32.dp

@Composable
internal fun FloatingToolbarNavigation(
    tabs: List<Tab>,
    visible: Boolean,
    expanded: Boolean,
    onExpand: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val preferences = remember { Injekt.get<NavStylePreferences>() }
    val anchor by remember { preferences.toolbarAnchor().asState(scope) }
    val current = currentNavTab(tabs)
    val select = rememberTabSelector()
    val (before, after) = splitAroundCurrent(tabs, current)
    val otherBadges = rememberOtherNavBadges(tabs, current)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(ScreenMargin),
    ) {
        // Narrow phones with six destinations: 48 dp items, and the current name shrinks first.
        val others = tabs.size - 1
        val itemWidth = if (maxWidth < ItemWidth * tabs.size + 160.dp) CompactItemWidth else ItemWidth
        val labelMax: Dp = maxWidth - ToolbarPadding * 2 - itemWidth * others - CurrentItemChrome
        val showLabel = labelMax >= MinLabelWidth

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(
                when (anchor) {
                    NavToolbarAnchor.START -> Alignment.BottomStart
                    NavToolbarAnchor.CENTER -> Alignment.BottomCenter
                    NavToolbarAnchor.END -> Alignment.BottomEnd
                },
            ),
        ) {
            HorizontalFloatingToolbar(
                expanded = expanded,
                colors = FloatingToolbarDefaults.standardFloatingToolbarColors(),
                contentPadding = PaddingValues(horizontal = ToolbarPadding),
                leadingContent = {
                    before.forEach { tab ->
                        key(tab.key) { ToolbarIconItem(tab, itemWidth) { select(tab) } }
                    }
                },
                trailingContent = {
                    after.forEach { tab ->
                        key(tab.key) { ToolbarIconItem(tab, itemWidth) { select(tab) } }
                    }
                },
                content = {
                    ToolbarCurrentItem(
                        tab = current,
                        expanded = expanded,
                        showLabel = showLabel,
                        labelMaxWidth = labelMax,
                        otherBadges = otherBadges,
                        onActivate = { if (expanded) select(current) else onExpand() },
                    )
                },
            )
        }
    }
}

/** A destination other than the current one: 56 × 48 dp (48 × 48 on narrow phones), icon only. */
@Composable
private fun ToolbarIconItem(tab: Tab, width: Dp, onClick: () -> Unit) {
    val badge = rememberNavBadge(tab)
    Box(
        modifier = Modifier
            .size(width, ItemHeight)
            .clip(CircleShape)
            .selectable(selected = false, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
            NavTabIcon(tab = tab, badge = badge, iconDescription = tab.options.title)
        }
    }
}

/** The current destination: a secondary-container pill with its icon and name. */
@Composable
private fun ToolbarCurrentItem(
    tab: Tab,
    expanded: Boolean,
    showLabel: Boolean,
    labelMaxWidth: Dp,
    otherBadges: List<String>,
    onActivate: () -> Unit,
) {
    val badge = rememberNavBadge(tab)
    val title = tab.options.title
    val expandLabel = stringResource(MKMR.strings.nav_show_sections)
    Row(
        modifier = Modifier
            .heightIn(min = ItemHeight)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .selectable(selected = true, role = Role.Tab, onClick = onActivate)
            .semantics {
                // Collapsed, a tap shows the other destinations instead of reselecting this one.
                if (!expanded) {
                    onClick(label = expandLabel) {
                        onActivate()
                        true
                    }
                }
            }
            .padding(start = 16.dp, end = if (showLabel) 20.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSecondaryContainer) {
            NavTabIcon(tab = tab, badge = badge, iconDescription = if (showLabel) null else title)
            if (showLabel) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = labelMaxWidth),
                )
            }
            // Shrunk to this pill, the other destinations' badges are out of sight: a dot says so.
            if (!expanded && otherBadges.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                OtherNavBadgesDot(
                    description = otherBadges.joinToString(". "),
                    modifier = Modifier.align(Alignment.Top).padding(top = 10.dp),
                )
            }
        }
    }
}
// MIKO <--
