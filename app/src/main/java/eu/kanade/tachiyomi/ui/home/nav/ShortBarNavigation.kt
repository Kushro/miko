package eu.kanade.tachiyomi.ui.home.nav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.material3.NavigationItemIconPosition
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarArrangement
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import eu.kanade.presentation.util.Tab

// MIKO --> Annex request 2, option 2D: Material 3's short navigation bar (64 dp). On a window at
// least 600 dp wide the destinations are centred with the icon beside the name, as in the annex;
// on a phone five side-by-side items do not fit, so the icon sits above the name (still 64 dp,
// 16 dp shorter than the classic bar). It hides while scrolling down and returns on scroll up.

private const val WIDE_WINDOW_DP = 600

@Composable
internal fun ShortBarNavigation(tabs: List<Tab>, visible: Boolean) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(),
        exit = shrinkVertically(),
    ) {
        val wide = LocalConfiguration.current.screenWidthDp >= WIDE_WINDOW_DP
        val current = currentNavTab(tabs)
        val select = rememberTabSelector()
        ShortNavigationBar(
            arrangement = if (wide) {
                ShortNavigationBarArrangement.Centered
            } else {
                ShortNavigationBarArrangement.EqualWeight
            },
        ) {
            tabs.forEach { tab ->
                key(tab.key) {
                    val badge = rememberNavBadge(tab)
                    ShortNavigationBarItem(
                        selected = tab == current,
                        onClick = { select(tab) },
                        icon = { NavTabIcon(tab = tab, badge = badge, iconDescription = null) },
                        label = {
                            Text(
                                text = tab.options.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        iconPosition = if (wide) NavigationItemIconPosition.Start else NavigationItemIconPosition.Top,
                    )
                }
            }
        }
    }
}
// MIKO <--
