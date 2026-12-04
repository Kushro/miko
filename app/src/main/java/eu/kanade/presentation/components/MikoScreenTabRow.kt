package eu.kanade.presentation.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.collections.immutable.ImmutableList
import tachiyomi.presentation.core.components.material.TabText

// MIKO -->
/**
 * F-07 (proposal §3.2 item 2): the tab row of [TabbedScreen] when the screen opts in. While every
 * label fits whole in an equal share of the width (measured at the current font scale) it is the
 * usual fixed [PrimaryTabRow], so a tablet looks as before; otherwise the row scrolls and no label
 * is cut ("Extension…" on a phone, or at font scale 1.3).
 */
@Composable
fun MikoScreenTabRow(
    titles: ImmutableList<String>,
    badges: ImmutableList<Int?>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.titleSmall
    val density = LocalDensity.current
    val labelWidthsDp = remember(titles, badges, labelStyle, density) {
        titles.mapIndexed { index, title ->
            val textPx = textMeasurer
                .measure(text = title, style = labelStyle, maxLines = 1, softWrap = false)
                .size.width
            val textDp = with(density) { textPx.toDp() }.value
            if (badges.getOrNull(index) != null) textDp + TAB_BADGE_WIDTH_DP else textDp
        }
    }
    BoxWithConstraints {
        val fits = screenTabsFit(labelWidthsDp, maxWidth.value)
        val tabs: @Composable () -> Unit = {
            titles.forEachIndexed { index, title ->
                Tab(
                    selected = selectedIndex == index,
                    onClick = { onSelect(index) },
                    text = { TabText(text = title, badgeCount = badges.getOrNull(index)) },
                    unselectedContentColor = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        if (fits) {
            PrimaryTabRow(
                selectedTabIndex = selectedIndex,
                modifier = Modifier.zIndex(1f),
            ) { tabs() }
        } else {
            PrimaryScrollableTabRow(
                selectedTabIndex = selectedIndex,
                modifier = Modifier.zIndex(1f),
                edgePadding = 0.dp,
            ) { tabs() }
        }
    }
}

/** True when each label plus the tab's own 16 dp padding per side fits in an equal share. */
internal fun screenTabsFit(labelWidthsDp: List<Float>, availableDp: Float): Boolean {
    if (labelWidthsDp.isEmpty()) return true
    val share = availableDp / labelWidthsDp.size
    return labelWidthsDp.all { it + 2 * TAB_PADDING_DP <= share }
}

private const val TAB_PADDING_DP = 16f
private const val TAB_BADGE_WIDTH_DP = 24f
// MIKO <--
