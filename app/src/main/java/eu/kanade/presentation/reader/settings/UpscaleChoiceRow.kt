package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// MIKO --> R2.6: single choice among two or three short options as a connected group of 48 dp
// buttons (DESIGN-target "Elección única"; the 37 dp mode chips were C3-46). The selected one
// shows a check, so the state is never told by colour alone. Labels wrap to two lines; when a
// label can't fit in two lines without breaking a word (a 360 dp phone at 1.3x font), the options
// stack into full-width rows instead of ellipsizing.

data class ChoiceOption<T>(val value: T, val label: String, val enabled: Boolean = true)

private val SegmentGap = 2.dp
private val SegmentPadding = 8.dp
private val CheckSize = 18.dp

/** Batch N: up to this many options never stack. */
private const val MAX_JOINED = 3

// Batch K/L: the SegmentedButton's content padding (8 dp, M3's 12 stacked "Modo" in a 400 dp
// pane) and the gap after its check.
private val SegmentedPadding = 8.dp
private val CheckSpacing = 8.dp

@Composable
internal fun <T> ConnectedChoiceRow(
    options: List<ChoiceOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val typography = MaterialTheme.typography
        // Batch L (mockup 11): the row stays joined in a 400 dp pane and at font 1.3 by trying a
        // smaller label before stacking (it stacked "Modo" into three boxes on the tablet)
        val styles = listOf(typography.labelLarge, typography.labelMedium, typography.labelSmall)
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val labels = options.map { it.label }
        val count = options.size.coerceAtLeast(1)
        val available = maxWidth
        val fittingStyle = remember(labels, available, styles, density) {
            // Batch K: joined M3 segments, no gap; the button's own padding and check are kept on
            // every segment, so selecting one never re-wraps it.
            val segment = available / count
            val textWidth = with(density) {
                (segment - SegmentedPadding * 2 - CheckSize - CheckSpacing).roundToPx()
            }
            // Batch N: the check shows on the chosen segment only, so the others get its room too
            val textWidthNoCheck = with(density) { (segment - SegmentedPadding * 2).roundToPx() }
            fun fitsIn(width: Int) = styles.firstOrNull { style ->
                ChoiceRowFit.fits(labels, width, maxLines = 2) { text ->
                    measurer.measure(text, style, softWrap = false, maxLines = 1).size.width
                }
            }
            // Batch N (mockup 11): two or three options stay one joined row even at font 1.3, in
            // the smallest type, rather than stacking into boxes
            fitsIn(textWidth) ?: fitsIn(textWidthNoCheck) ?: styles.last().takeIf { count <= MAX_JOINED }
        }
        if (fittingStyle != null) {
            // Batch K (mockups 11, 15, 16): one segmented style everywhere, the M3 SegmentedButton
            // look the reader sheet's scope control uses (joined, shared borders, check when chosen)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, option ->
                    val isSelected = option.value == selected
                    SegmentedButton(
                        selected = isSelected,
                        onClick = { onSelect(option.value) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                        enabled = option.enabled,
                        contentPadding = PaddingValues(horizontal = SegmentedPadding),
                        modifier = Modifier.heightIn(min = 48.dp),
                        // r4 nit: M3's own check shrank against the edge when a two-line label at
                        // font 1.3 took the width; the check is drawn below at a fixed size instead
                        icon = {},
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(CheckSpacing, Alignment.CenterHorizontally),
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    modifier = Modifier.requiredSize(CheckSize),
                                )
                            }
                            Text(
                                text = option.label,
                                style = fittingStyle,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(SegmentGap),
            ) {
                options.forEachIndexed { index, option ->
                    ChoiceSegment(
                        option = option,
                        isSelected = option.value == selected,
                        shape = segmentShape(index, options.lastIndex, stacked = true),
                        onSelect = onSelect,
                        maxLines = Int.MAX_VALUE,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** Rounded outer ends, square-ish joins: left/right in a row, top/bottom when stacked. */
private fun segmentShape(index: Int, lastIndex: Int, stacked: Boolean): RoundedCornerShape = when {
    lastIndex == 0 -> RoundedCornerShape(50)
    index == 0 -> if (stacked) {
        RoundedCornerShape(topStartPercent = 50, topEndPercent = 50, bottomEndPercent = 8, bottomStartPercent = 8)
    } else {
        RoundedCornerShape(topStartPercent = 50, topEndPercent = 8, bottomEndPercent = 8, bottomStartPercent = 50)
    }
    index == lastIndex -> if (stacked) {
        RoundedCornerShape(topStartPercent = 8, topEndPercent = 8, bottomEndPercent = 50, bottomStartPercent = 50)
    } else {
        RoundedCornerShape(topStartPercent = 8, topEndPercent = 50, bottomEndPercent = 50, bottomStartPercent = 8)
    }
    else -> RoundedCornerShape(8)
}

@Composable
private fun <T> ChoiceSegment(
    option: ChoiceOption<T>,
    isSelected: Boolean,
    shape: RoundedCornerShape,
    onSelect: (T) -> Unit,
    maxLines: Int,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .alpha(if (option.enabled) 1f else 0.38f)
            .selectable(
                selected = isSelected,
                enabled = option.enabled,
                role = Role.RadioButton,
                onClick = { onSelect(option.value) },
            ),
        shape = shape,
        color = if (isSelected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        contentColor = if (isSelected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = SegmentPadding, vertical = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier
                            .size(CheckSize)
                            .padding(end = 4.dp),
                    )
                }
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    maxLines = maxLines,
                )
            }
        }
    }
}

/** Whether the labels fit side by side. Pure: [measure] gives a one-line text width in pixels. */
internal object ChoiceRowFit {

    /** True when every label wraps into at most [maxLines] lines of [width] without breaking a word. */
    fun fits(labels: List<String>, width: Int, maxLines: Int, measure: (String) -> Int): Boolean =
        labels.all { label -> linesNeeded(label, width, measure)?.let { it <= maxLines } ?: false }

    /** Lines a greedy word wrap needs, or null when a single word is wider than [width]. */
    fun linesNeeded(label: String, width: Int, measure: (String) -> Int): Int? {
        val words = label.split(' ').filter(String::isNotEmpty)
        var lines = 1
        var line = ""
        for (word in words) {
            if (measure(word) > width) return null
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (measure(candidate) <= width) {
                line = candidate
            } else {
                lines++
                line = word
            }
        }
        return lines
    }
}
// MIKO <--
