package eu.kanade.presentation.components

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

/** Below this height the window is `WindowHeightSizeClass.Compact` (landscape phone). */
const val SHEET_COMPACT_HEIGHT_DP = 480

/** Token `sheet-library`: 70 % of the screen, for the library settings and category sheets. */
const val LIBRARY_SHEET_HEIGHT_FRACTION = 0.7f

/**
 * The one height rule of DESIGN-target (`sheet-*` / `sheet-compact`): a sheet has a single height
 * that no tab changes; on a compact-height window it takes all of it.
 */
fun fixedSheetHeightDp(screenHeightDp: Int, fraction: Float): Int = if (screenHeightDp < SHEET_COMPACT_HEIGHT_DP) {
    screenHeightDp
} else {
    (screenHeightDp * fraction).roundToInt()
}

/** A glyph drawn after a tab's label, with the words TalkBack reads for it. */
@Immutable
data class MikoSheetTabBadge(val icon: ImageVector, val contentDescription: String)

/**
 * R4.5: what [TabbedDialog] needs to draw the Miko sheet instead of the inherited one: a fixed
 * height ([heightFraction]), scrollable tabs whose labels are never cut, a drag handle as the only
 * place that drags the sheet closed (content scrolls, it doesn't close the sheet), optional tab
 * badges and a [header] drawn under the tabs on every page (the scope line).
 */
@Immutable
class MikoTabbedSheetSpec(
    val heightFraction: Float = LIBRARY_SHEET_HEIGHT_FRACTION,
    val tabBadges: Map<Int, MikoSheetTabBadge> = emptyMap(),
    val header: (@Composable () -> Unit)? = null,
)

@Composable
internal fun MikoTabbedSheet(
    onDismissRequest: () -> Unit,
    tabTitles: ImmutableList<String>,
    modifier: Modifier,
    pagerState: PagerState,
    spec: MikoTabbedSheetSpec,
    trailing: (@Composable () -> Unit)?,
    content: @Composable (Int) -> Unit,
) {
    val heightDp = fixedSheetHeightDp(LocalConfiguration.current.screenHeightDp, spec.heightFraction)
    AdaptiveSheet(
        onDismissRequest = onDismissRequest,
        enableSwipeDismiss = false,
        modifier = modifier.height(heightDp.dp),
    ) {
        val scope = rememberCoroutineScope()
        Column(modifier = Modifier.fillMaxSize()) {
            MikoSheetHandle(onDismiss = onDismissRequest)
            Row(verticalAlignment = Alignment.CenterVertically) {
                PrimaryScrollableTabRow(
                    modifier = Modifier.weight(1f),
                    selectedTabIndex = pagerState.currentPage,
                    edgePadding = 0.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    divider = {},
                ) {
                    tabTitles.fastForEachIndexed { index, title ->
                        Tab(
                            selected = pagerState.currentPage == index,
                            onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                            text = { SheetTabLabel(title = title, badge = spec.tabBadges[index]) },
                            unselectedContentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                trailing?.invoke()
            }
            HorizontalDivider()
            spec.header?.invoke()
            HorizontalPager(
                modifier = Modifier.weight(1f),
                state = pagerState,
                verticalAlignment = Alignment.Top,
                pageContent = { page -> content(page) },
            )
        }
    }
}

/** The full label on one line (the row scrolls instead of cutting it) and the optional badge. */
@Composable
private fun SheetTabLabel(title: String, badge: MikoSheetTabBadge?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = title, maxLines = 1, softWrap = false)
        if (badge != null) {
            Icon(
                imageVector = badge.icon,
                contentDescription = badge.contentDescription,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/**
 * The only place that drags the sheet closed; a tap closes it too, and TalkBack gets a "Close"
 * button with the same action. Same behaviour as the reader quick sheet's handle.
 */
@Composable
fun MikoSheetHandle(onDismiss: () -> Unit, closeLabel: String = stringResource(MR.strings.action_close)) {
    val threshold = with(LocalDensity.current) { HANDLE_DISMISS_DISTANCE.toPx() }
    var dragged by remember { mutableFloatStateOf(0f) }
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .draggable(
                state = rememberDraggableState { delta -> dragged += delta },
                orientation = Orientation.Vertical,
                onDragStarted = { dragged = 0f },
                onDragStopped = { velocity ->
                    if (dragged > threshold || velocity > HANDLE_DISMISS_VELOCITY) currentOnDismiss()
                },
            )
            .pointerInput(Unit) { detectTapGestures(onTap = { currentOnDismiss() }) }
            .clearAndSetSemantics {
                contentDescription = closeLabel
                role = Role.Button
                onClick(label = closeLabel) {
                    currentOnDismiss()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        BottomSheetDefaults.DragHandle()
    }
}

private val HANDLE_DISMISS_DISTANCE = 56.dp
private const val HANDLE_DISMISS_VELOCITY = 1500f
