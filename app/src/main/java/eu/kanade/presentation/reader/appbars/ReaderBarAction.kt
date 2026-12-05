package eu.kanade.presentation.reader.appbars

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults.rememberTooltipPositionProvider
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.reader.setting.ReaderBottomButton
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode

// MIKO — R3.1 / proposal §2.5.2: the reader's bottom buttons carry a label under the icon when
// they fit, and a tooltip with the same name when they do not.

/** Batch K: the width a labelled button needs; below it tooltips take over. */
const val READER_BAR_LABELLED_MIN_DP = 64f

/** Labels show whenever every one of [count] buttons gets [READER_BAR_LABELLED_MIN_DP]. */
fun readerBarShowsLabels(count: Int, widthDp: Float): Boolean =
    count <= 0 || widthDp / count >= READER_BAR_LABELLED_MIN_DP

/**
 * How many buttons [ReaderBottomBar] draws: the same conditions, in the same order. Settings is
 * always there; image enhancement is unless it was removed in "Bottom buttons" (F-15).
 */
fun readerBottomBarButtonCount(
    enabledButtons: Set<String>,
    hasWebView: Boolean,
    hasBrowser: Boolean,
    hasShare: Boolean,
    currentReadingMode: ReadingMode,
    dualPageSplitEnabled: Boolean,
    doublePages: Boolean,
): Int {
    val cropBorders = when (currentReadingMode) {
        ReadingMode.WEBTOON -> ReaderBottomButton.CropBordersWebtoon
        ReadingMode.CONTINUOUS_VERTICAL -> ReaderBottomButton.CropBordersContinuesVertical
        else -> ReaderBottomButton.CropBordersPager
    }
    return listOf(
        ReaderBottomButton.ViewChapters.isIn(enabledButtons),
        ReaderBottomButton.WebView.isIn(enabledButtons) && hasWebView,
        ReaderBottomButton.Browser.isIn(enabledButtons) && hasBrowser,
        ReaderBottomButton.Share.isIn(enabledButtons) && hasShare,
        ReaderBottomButton.ReadingMode.isIn(enabledButtons),
        ReaderBottomButton.Rotation.isIn(enabledButtons),
        cropBorders.isIn(enabledButtons),
        ReaderBottomButton.ImageEnhancement.isIn(enabledButtons),
        !dualPageSplitEnabled &&
            ReaderBottomButton.PageLayout.isIn(enabledButtons) &&
            ReadingMode.isPagerType(currentReadingMode.flagValue),
        doublePages,
        // Settings
        true,
    ).count { it }
}

/**
 * One bottom-bar button. The [icon] keeps its content description (the spoken name); the visible
 * label is hidden from TalkBack so the name is not read twice. A non-null [checked] makes it a
 * toggle that exposes its on/off state (the image-enhancement button).
 */
@Composable
fun ReaderBarAction(
    label: String,
    showLabel: Boolean,
    onClick: () -> Unit,
    checked: Boolean? = null,
    icon: @Composable () -> Unit,
) {
    if (showLabel) {
        Column(
            modifier = Modifier
                .clip(MaterialTheme.shapes.small)
                .then(
                    if (checked != null) {
                        Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = { onClick() })
                    } else {
                        Modifier.clickable(role = Role.Button, onClick = onClick)
                    },
                )
                .widthIn(min = 56.dp)
                .heightIn(min = 56.dp)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            // Batch L (mockup 07): an active toggle sits on a tonal pill, like a selected
            // navigation item, so "Mejora" on reads apart from the other buttons
            Box(
                modifier = if (checked == true) {
                    Modifier
                        .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                } else {
                    Modifier.padding(vertical = 2.dp)
                },
                contentAlignment = Alignment.Center,
            ) {
                icon()
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                // Batch K (mockup 07): an active toggle ("Enhance") is primary, like its icon
                color = if (checked == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    } else {
        TooltipBox(
            positionProvider = rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
            tooltip = { PlainTooltip { Text(label) } },
            state = rememberTooltipState(),
            focusable = false,
        ) {
            if (checked != null) {
                IconToggleButton(checked = checked, onCheckedChange = { onClick() }) {
                    icon()
                }
            } else {
                IconButton(onClick = onClick) {
                    icon()
                }
            }
        }
    }
}
