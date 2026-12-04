package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.util.waifu2x.UpscaleIndicatorStyle
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource

// MIKO --> F-11 (proposal 2.4.3, "Vista previa"): a small page with the indicator in the corner
// and at the opacity the user picked, so choosing them needs no trip to the reader. It mirrors
// UpscaleIndicator's pill and panel at thumbnail scale with a sample count; the real composables
// are private to the reader, which this screen does not reach into.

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
    val container = MaterialTheme.colorScheme.surfaceContainerHigh
        .copy(alpha = opacityPct.coerceIn(10, 100) / 100f)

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
                when (style) {
                    UpscaleIndicatorStyle.COMPACT -> CompactSketch(container)
                    UpscaleIndicatorStyle.DETAILED -> DetailedSketch(container)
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

@Composable
private fun CompactSketch(container: Color) {
    Surface(shape = RoundedCornerShape(50), color = container, modifier = Modifier.height(14.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            CircularProgressIndicator(
                progress = { 0.3f },
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeWidth = 1.5.dp,
                modifier = Modifier.size(8.dp),
            )
            Text(
                text = stringResource(MKMR.strings.upscale_indicator_count, 12, 40),
                style = thumbnailStyle(7.dp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DetailedSketch(container: Color) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = container,
        modifier = Modifier
            .height(24.dp)
            .widthIn(max = 84.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(MKMR.strings.upscale_indicator_processing_title, 12, 40),
                style = thumbnailStyle(7.dp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            LinearProgressIndicator(
                progress = { 0.3f },
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                drawStopIndicator = {},
                modifier = Modifier
                    .width(76.dp)
                    .height(2.dp),
            )
        }
    }
}
// MIKO <--
