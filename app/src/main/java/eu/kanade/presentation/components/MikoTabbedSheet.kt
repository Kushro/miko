package eu.kanade.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.ProvideTextStyle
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
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.LocalSheetSide
import tachiyomi.presentation.core.components.LocalSideSheetDismiss
import tachiyomi.presentation.core.components.SheetSide
import tachiyomi.presentation.core.components.SheetSideHeight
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
    // MIKO --> side sheets: the fixed height is the bottom sheet's; on a side it fills the window
    val side = rememberSheetSide()
    AdaptiveSheet(
        onDismissRequest = onDismissRequest,
        enableSwipeDismiss = false,
        modifier = if (side.isSide) modifier else modifier.height(heightDp.dp),
        sideHeight = SheetSideHeight.Fill,
    ) {
        // MIKO <--
        val scope = rememberCoroutineScope()
        Column(modifier = Modifier.fillMaxSize()) {
            MikoSheetHandle(onDismiss = onDismissRequest)
            Row(verticalAlignment = Alignment.CenterVertically) {
                SheetTabs(
                    tabTitles = tabTitles,
                    badges = spec.tabBadges,
                    selectedIndex = pagerState.currentPage,
                    onSelect = { index -> scope.launch { pagerState.animateScrollToPage(index) } },
                    modifier = Modifier.weight(1f),
                )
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

/**
 * Width a sheet tab needs: its label (and badge) plus [SHEET_TAB_PADDING] on each side. A row of
 * them fits when the sum is at most [availableDp].
 */
fun sheetTabsFit(labelWidthsDp: List<Float>, availableDp: Float): Boolean =
    labelWidthsDp.sumOf { (it + 2 * SHEET_TAB_PADDING.value).toDouble() } <= availableDp

/**
 * The sheet's tabs. When every label fits at its own width (measured with the current font
 * scale) the tabs share the row in proportion to their labels, so none is cut at an edge: the
 * Material tabs reserve 90 dp and 16 dp of padding each, which at font scale 1.3 pushed
 * "Especial" and "Filtros" past the edges of a 411 dp phone. Only when the labels can't fit at
 * all does the row scroll, still with every label whole.
 */
@Composable
private fun SheetTabs(
    tabTitles: ImmutableList<String>,
    badges: Map<Int, MikoSheetTabBadge>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.titleSmall
    val density = LocalDensity.current
    val labelWidthsDp = remember(tabTitles, badges, labelStyle, density) {
        tabTitles.mapIndexed { index, title ->
            val textPx = textMeasurer
                .measure(text = title, style = labelStyle, maxLines = 1, softWrap = false)
                .size.width
            val textDp = with(density) { textPx.toDp() }.value
            if (badges.containsKey(index)) textDp + SHEET_TAB_BADGE_WIDTH.value else textDp
        }
    }
    val containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    BoxWithConstraints(modifier = modifier) {
        if (sheetTabsFit(labelWidthsDp, maxWidth.value)) {
            val indicatorColor = MaterialTheme.colorScheme.primary
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(containerColor)
                    .selectableGroup(),
            ) {
                tabTitles.fastForEachIndexed { index, title ->
                    val selected = selectedIndex == index
                    Tab(
                        selected = selected,
                        onClick = { onSelect(index) },
                        modifier = Modifier
                            .weight(labelWidthsDp[index] + 2 * SHEET_TAB_PADDING.value)
                            .height(SHEET_TAB_HEIGHT)
                            .drawBehind {
                                if (selected) {
                                    val inset = SHEET_TAB_PADDING.toPx()
                                    val thickness = SHEET_TAB_INDICATOR.toPx()
                                    drawRoundRect(
                                        color = indicatorColor,
                                        topLeft = Offset(inset, size.height - thickness),
                                        size = Size(size.width - 2 * inset, thickness),
                                        cornerRadius = CornerRadius(thickness, thickness),
                                    )
                                }
                            },
                        selectedContentColor = indicatorColor,
                        unselectedContentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = SHEET_TAB_PADDING),
                            contentAlignment = Alignment.Center,
                        ) {
                            ProvideTextStyle(labelStyle) {
                                SheetTabLabel(title = title, badge = badges[index])
                            }
                        }
                    }
                }
            }
        } else {
            PrimaryScrollableTabRow(
                modifier = Modifier.fillMaxWidth(),
                selectedTabIndex = selectedIndex,
                edgePadding = 0.dp,
                containerColor = containerColor,
                divider = {},
            ) {
                tabTitles.fastForEachIndexed { index, title ->
                    Tab(
                        selected = selectedIndex == index,
                        onClick = { onSelect(index) },
                        text = { SheetTabLabel(title = title, badge = badges[index]) },
                        unselectedContentColor = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

private val SHEET_TAB_PADDING = 8.dp
private val SHEET_TAB_HEIGHT = 48.dp
private val SHEET_TAB_INDICATOR = 3.dp

/** The badge glyph and the gap before it (see [SheetTabLabel]). */
private val SHEET_TAB_BADGE_WIDTH = 20.dp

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
 *
 * In a side sheet ([LocalSheetSide]) it is a 48 dp header row with a close button on the sheet's
 * inner side instead; [onDismiss] must be the sheet's own `onDismissRequest`, because the button
 * closes with the side sheet's exit slide ([LocalSideSheetDismiss]) when there is one.
 */
@Composable
fun MikoSheetHandle(onDismiss: () -> Unit, closeLabel: String = stringResource(MR.strings.action_close)) {
    // MIKO --> side sheets
    val side = LocalSheetSide.current
    if (side.isSide) {
        SideSheetCloseRow(
            side = side,
            onClose = LocalSideSheetDismiss.current ?: onDismiss,
            closeLabel = closeLabel,
        )
        return
    }
    // MIKO <--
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

// MIKO --> side sheets

/**
 * The side variant of [MikoSheetHandle]: no pill (a side sheet is not dragged down), a close
 * button on the inner side, away from the edge the sheet is attached to. Physical sides, as the
 * placement setting.
 */
@Composable
private fun SideSheetCloseRow(side: SheetSide, onClose: () -> Unit, closeLabel: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(SIDE_SHEET_HEADER_HEIGHT)
            .padding(horizontal = 4.dp),
        contentAlignment = if (side == SheetSide.LEFT) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft,
    ) {
        IconButton(onClick = onClose) {
            Icon(imageVector = Icons.Outlined.Close, contentDescription = closeLabel)
        }
    }
}

private val SIDE_SHEET_HEADER_HEIGHT = 48.dp
// MIKO <--
