package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.reader.UpscaleIndicatorContent
import eu.kanade.tachiyomi.util.waifu2x.UpscaleIndicatorStyle
import eu.kanade.tachiyomi.util.waifu2x.progress.IndicatorState
import kotlin.math.roundToInt

// MIKO --> F-11 (proposal 2.4.3, "Vista previa"): a small page with the indicator in the corner
// and at the opacity the user picked, so choosing them needs no trip to the reader. The pill and
// the panel are the reader's own UpscaleIndicatorContent with a sample count, drawn at thumbnail
// scale, so the preview can never drift from what the reader shows.

private val PreviewWidth = 96.dp
private val PreviewHeight = 136.dp

/** Thumbnail text is a picture of the reader, so it keeps its size at any font scale. */
@Composable
private fun thumbnailStyle(size: Dp): TextStyle {
    val sp = with(LocalDensity.current) { size.toSp() }
    return MaterialTheme.typography.labelSmall.copy(fontSize = sp, lineHeight = sp)
}

/**
 * @param style one of [UpscaleIndicatorStyle]; [UpscaleIndicatorStyle.OFF] draws the bare page.
 * @param position 0 bottom start, 1 bottom end, 2 top start, 3 top end (as the reader reads it).
 * @param opacityPct the indicator's background opacity, 10–100.
 */
@Composable
internal fun UpscaleIndicatorPreview(
    style: Int,
    position: Int,
    opacityPct: Int,
    modifier: Modifier = Modifier,
) {
    val alignment = when (position) {
        1 -> Alignment.BottomEnd
        2 -> Alignment.TopStart
        3 -> Alignment.TopEnd
        else -> Alignment.BottomStart
    }
    val atBottom = position == 0 || position == 1
    val detailed = style == UpscaleIndicatorStyle.DETAILED
    // The reader lifts the detailed panel above the page number; the thumbnail does the same.
    val bottomPadding = if (atBottom && detailed) 12.dp else 4.dp
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        // Decorative: the style, corner and opacity are said by the controls beside it.
        modifier = modifier
            .size(PreviewWidth, PreviewHeight)
            .clearAndSetSemantics {},
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            PageSketch()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = bottomPadding),
                contentAlignment = alignment,
            ) {
                ThumbnailScale(if (detailed) DETAILED_SCALE else COMPACT_SCALE) {
                    UpscaleIndicatorContent(state = SampleState, style = style, opacityPct = opacityPct)
                }
            }
            // The page number the indicator must never cover.
            Text(
                text = "12 / 40",
                style = thumbnailStyle(6.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp),
            )
        }
    }
}

/** A few panels of a manga page, so the opacity reads against something. */
@Composable
private fun PageSketch() {
    val ink = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(ink, RoundedCornerShape(2.dp)),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .background(ink, RoundedCornerShape(2.dp)),
            )
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .background(ink, RoundedCornerShape(2.dp)),
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(ink, RoundedCornerShape(2.dp)),
        )
    }
}

/**
 * Draws [content] at [scale] and tells the layout its scaled size, with font scale 1: the
 * thumbnail is a picture of the reader, so it keeps its size at any font scale.
 */
@Composable
private fun ThumbnailScale(scale: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1f)) {
        Box(
            modifier = Modifier.layout { measurable, _ ->
                val maxWidth = (PreviewWidth.toPx() / scale).roundToInt()
                val placeable = measurable.measure(Constraints(maxWidth = maxWidth))
                val width = (placeable.width * scale).roundToInt()
                val height = (placeable.height * scale).roundToInt()
                layout(width, height) {
                    placeable.placeWithLayer(0, 0) {
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
                }
            },
        ) {
            content()
        }
    }
}

/** "12 of 40", as the reader shows it mid-chapter. */
private val SampleState = IndicatorState.Processing(
    done = 12,
    total = 40,
    failed = 0,
    skipped = 0,
    etaMs = 90_000L,
)

private const val COMPACT_SCALE = 0.42f
private const val DETAILED_SCALE = 0.32f
// MIKO <--
