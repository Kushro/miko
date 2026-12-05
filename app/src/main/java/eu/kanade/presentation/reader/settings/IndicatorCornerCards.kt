package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import tachiyomi.presentation.core.components.SelectableCard
import tachiyomi.presentation.core.components.SelectableCardTokens

// MIKO --> selectable cards: the indicator's four corners as a 2 × 2 grid of cards laid out like
// the screen (top corners above, bottom corners below), next to UpscaleIndicatorPreview.

/** The stored corner values (`pref_enhancement_overlay_position`) in screen order, row by row. */
internal val IndicatorCornerRows: List<List<Int>> = listOf(
    listOf(CORNER_TOP_START, CORNER_TOP_END),
    listOf(CORNER_BOTTOM_START, CORNER_BOTTOM_END),
)

internal const val CORNER_BOTTOM_START = 0
internal const val CORNER_BOTTOM_END = 1
internal const val CORNER_TOP_START = 2
internal const val CORNER_TOP_END = 3

/**
 * @param labels the name of each stored corner value.
 */
@Composable
internal fun IndicatorCornerCards(
    selected: Int,
    labels: Map<Int, String>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(SelectableCardTokens.Spacing),
    ) {
        IndicatorCornerRows.forEach { row ->
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(SelectableCardTokens.Spacing),
            ) {
                row.forEach { corner ->
                    SelectableCard(
                        title = labels[corner].orEmpty(),
                        selected = corner == selected,
                        onClick = { onSelect(corner) },
                        iconOnTop = true,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
        }
    }
}
// MIKO <--
