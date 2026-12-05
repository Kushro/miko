package eu.kanade.tachiyomi.ui.home.nav

import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.model.NavFabIcon
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.updates.UpdatesBadgeCounter
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import eu.kanade.tachiyomi.util.system.animatorDurationScale
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> Annex request 2: what every navigation style shares with the classic bar.

/** True while TalkBack (touch exploration) is on; follows the setting live. */
@Composable
internal fun rememberTouchExplorationEnabled(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AccessibilityManager::class.java) }
    var enabled by remember(manager) { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { enabled = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return enabled
}

/** "Remove animations" in the system settings: no nudge, no 2E pulse, only cuts and fades. */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { context.animatorDurationScale == 0f }
}

/** A destination's badge: the number drawn on it and what TalkBack reads for it. */
@Immutable
internal data class NavBadge(val count: Int, val description: String)

/**
 * The same badges as the classic bar: today's rows of Updates (when the count is shown) and
 * pending extension updates on Browse. Null when there is nothing to show.
 */
@Composable
internal fun rememberNavBadge(tab: Tab): NavBadge? {
    val count by when (tab) {
        is UpdatesTab -> produceState(initialValue = 0) {
            val pref = Injekt.get<LibraryPreferences>()
            combine(
                pref.newShowUpdatesCount().changes(),
                UpdatesBadgeCounter().count(),
            ) { show, count -> if (show) count else 0 }
                .collectLatest { value = it }
        }
        is BrowseTab -> produceState(initialValue = 0) {
            Injekt.get<SourcePreferences>().extensionUpdatesCount().changes()
                .collectLatest { value = it }
        }
        else -> remember { mutableStateOf(0) }
    }
    if (count <= 0) return null
    val description = when (tab) {
        is UpdatesTab -> pluralStringResource(MR.plurals.notification_chapters_generic, count = count, count)
        else -> pluralStringResource(MR.plurals.update_check_notification_ext_updates, count = count, count)
    }
    return NavBadge(count, description)
}

/**
 * The badges of every destination but [current], in preset order, as TalkBack reads them
 * ("Updates, 3 new chapters"). A collapsed control that shows only the current destination draws
 * a dot when this is not empty, like the badges the classic bar always shows.
 */
@Composable
internal fun rememberOtherNavBadges(tabs: List<Tab>, current: Tab): List<String> =
    tabs.filter { it::class != current::class }.mapNotNull { tab ->
        key(tab.key) {
            rememberNavBadge(tab)?.let { navItemDescription(tab.options.title, it.description) }
        }
    }

/** A small dot: another destination has something new. TalkBack reads [description]. */
@Composable
internal fun OtherNavBadgesDot(description: String, modifier: Modifier = Modifier) {
    Badge(modifier = modifier.semantics { contentDescription = description })
}

/**
 * The tab icon with its badge. [iconDescription] is the tab name where no visible label says it
 * (icon-only items) and null where a label does, so TalkBack reads the name once.
 */
@Composable
internal fun NavTabIcon(
    tab: Tab,
    badge: NavBadge?,
    iconDescription: String?,
    modifier: Modifier = Modifier,
) {
    BadgedBox(
        badge = {
            if (badge != null) {
                Badge {
                    Text(
                        text = badge.count.toString(),
                        modifier = Modifier.semantics { contentDescription = badge.description },
                    )
                }
            }
        },
        modifier = modifier,
    ) {
        Icon(
            painter = tab.options.icon!!,
            contentDescription = iconDescription,
            tint = LocalContentColor.current,
        )
    }
}

/**
 * `ic_komikku` is the launcher's torii mark: 208 of its 432 units wide, padded for the adaptive
 * icon's safe circle (docs/miko/brand/torii_path.txt). It is drawn this much larger than the
 * glyph it stands for so the torii itself fills the glyph.
 */
private const val MIKO_MARK_CANVAS_SCALE = 432f / 208f

/**
 * The glyph of the 2E button for [icon], [size] wide, tinted with [LocalContentColor] (the
 * brand vector is a single filled path, so the tint replaces its white fill). [section] draws the
 * current destination's icon for [NavFabIcon.SECTION].
 */
@Composable
internal fun NavFabGlyph(
    icon: NavFabIcon,
    size: Dp,
    modifier: Modifier = Modifier,
    section: @Composable () -> Unit,
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        when (icon) {
            NavFabIcon.MIKO -> Icon(
                painter = painterResource(R.drawable.ic_komikku),
                contentDescription = null,
                // Larger than the box on purpose: the canvas padding overflows it evenly.
                modifier = Modifier.requiredSize(size * MIKO_MARK_CANVAS_SCALE),
                tint = LocalContentColor.current,
            )
            NavFabIcon.UMBRELLA -> Icon(
                imageVector = Icons.Filled.Umbrella,
                contentDescription = null,
                modifier = Modifier.size(size),
                tint = LocalContentColor.current,
            )
            NavFabIcon.SECTION -> section()
        }
    }
}

/** The tab of [tabs] that is showing, falling back to the home tab. */
@Composable
internal fun currentNavTab(tabs: List<Tab>): Tab {
    val current = LocalTabNavigator.current.current
    return tabs.firstOrNull { it::class == current::class } ?: tabs.first()
}

/** Selecting a tab, or "reselecting" the current one (scroll to top, etc.), as the classic bar does. */
@Composable
internal fun rememberTabSelector(): (Tab) -> Unit {
    val tabNavigator = LocalTabNavigator.current
    val navigator = LocalNavigator.currentOrThrow
    val scope = rememberCoroutineScope()
    return remember(tabNavigator, navigator, scope) {
        { tab ->
            if (tabNavigator.current::class == tab::class) {
                scope.launch { tab.onReselect(navigator) }
            } else {
                tabNavigator.current = tab
            }
        }
    }
}
// MIKO <--
