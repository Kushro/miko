package eu.kanade.presentation.reader

import android.util.DisplayMetrics
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.waifu2x.progress.IndicatorState
import eu.kanade.tachiyomi.util.waifu2x.progress.PageState
import eu.kanade.tachiyomi.util.waifu2x.progress.StripRail
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleProgressStore
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleStripState
import eu.kanade.tachiyomi.util.waifu2x.progress.activeIndicator
import eu.kanade.tachiyomi.util.waifu2x.progress.activeStrip
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.mikoColors
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> R2.2: the enhancement strip that replaces the page-slider notch (design 2.4.2).

/**
 * Opens "Enhancement progress" from the strip's status row. Provided by the reader around its
 * bars; null (previews, other hosts) leaves the row as plain text.
 */
val LocalUpscaleProgressOpener = staticCompositionLocalOf<(() -> Unit)?> { null }

/**
 * L18: true while a reader sheet or dialog is open. The status row then draws nothing: it sat
 * right under the sheet in landscape (30 dp of overlap at font 1.3) and showed at its sides.
 */
val LocalReaderSheetOpen = compositionLocalOf { false }

/** The `upscale-state-*` tokens: one color per page state, all ≥ 3:1 on [rail]. */
@Immutable
data class UpscaleStateColors(
    val rail: Color,
    val done: Color,
    val working: Color,
    val queued: Color,
    val failed: Color,
    val skipped: Color,
)

@Composable
fun upscaleStateColors(): UpscaleStateColors {
    val scheme = MaterialTheme.colorScheme
    return UpscaleStateColors(
        rail = scheme.surfaceContainerHighest,
        // R4.1: the shared success role (4.97:1 / 7.30:1 on the rail in "Original").
        done = MaterialTheme.mikoColors.success,
        working = scheme.primary,
        queued = scheme.onSurfaceVariant,
        failed = scheme.error,
        skipped = scheme.onSurfaceVariant,
    )
}

/** 4 dp, or 6 dp when the system display size is "large" or more (acceptance 6). */
@Composable
fun upscaleRailHeight(): Dp {
    val densityDpi = LocalConfiguration.current.densityDpi
    return if (densityDpi > DisplayMetrics.DENSITY_DEVICE_STABLE * LARGE_DISPLAY_RATIO) 6.dp else 4.dp
}

private const val LARGE_DISPLAY_RATIO = 1.1f
private const val OFFLINE_ALPHA = 0.38f

/**
 * The strip of the chapter on screen, or null when there is none: no live enhancement, or the
 * user turned the slider marker off (the existing "Enhancement marker" switch keeps its meaning).
 */
@Composable
fun rememberActiveUpscaleStrip(): UpscaleStripState? {
    // Previews have no Injekt graph.
    if (LocalInspectionMode.current) return null
    val preferences = remember { Injekt.get<ReaderPreferences>() }
    val store = remember { Injekt.get<UpscaleProgressStore>() }
    val enabled by preferences.showUpscaleNotch().collectAsState()
    val flow = remember(store) { store.activeStrip() }
    val strip by flow.collectAsState(null)
    return strip.takeIf { enabled }
}

/**
 * The rail itself: runs of pages by state, drawn by shape as well as color. Lives inside the
 * slider's track slot, so the vertical slider's rotation applies to it as is; RTL is mirrored
 * here like the notches. Failed runs add a 6 dp dot under the rail, drawn past the canvas bounds.
 */
@Composable
fun UpscaleStripRail(
    strip: UpscaleStripState,
    modifier: Modifier = Modifier,
    railHeight: Dp = upscaleRailHeight(),
) {
    val colors = upscaleStateColors()
    val cloud = rememberVectorPainter(Icons.Outlined.CloudOff)
    Canvas(modifier = modifier) {
        val alpha = if (strip.rail == StripRail.OFFLINE) OFFLINE_ALPHA else 1f
        val h = railHeight.toPx()
        val rtl = layoutDirection == LayoutDirection.Rtl
        val width = size.width
        val corner = CornerRadius(h / 2f)

        if (strip.rail == StripRail.NOT_CONFIGURED) {
            drawLine(
                color = colors.queued,
                start = Offset(0f, h / 2f),
                end = Offset(width, h / 2f),
                strokeWidth = h / 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
            )
            return@Canvas
        }

        drawRoundRect(color = colors.rail, size = Size(width, h), cornerRadius = corner, alpha = alpha)
        if (strip.total <= 0) return@Canvas
        val perPage = width / strip.total
        val minFailWidth = 3.dp.toPx()
        strip.runs.forEach { run ->
            if (run.state == PageState.NONE) return@forEach
            var left = run.start * perPage
            var runWidth = run.length * perPage
            if (run.state == PageState.FAILED && runWidth < minFailWidth) {
                left = (left + runWidth / 2f - minFailWidth / 2f).coerceIn(0f, (width - minFailWidth).coerceAtLeast(0f))
                runWidth = minFailWidth
            }
            if (rtl) left = width - left - runWidth
            when (run.state) {
                PageState.DONE -> drawRect(colors.done, Offset(left, 0f), Size(runWidth, h), alpha)
                PageState.WORKING -> drawRect(colors.working, Offset(left, 0f), Size(runWidth, h), alpha)
                // Queued is thinner: the height tells it apart without the color.
                PageState.QUEUED -> drawRect(colors.queued, Offset(left, h / 4f), Size(runWidth, h / 2f), alpha)
                PageState.SKIPPED -> dashed(colors.skipped, left, runWidth, h, alpha)
                PageState.FAILED -> {
                    drawRect(colors.failed, Offset(left, 0f), Size(runWidth, h), alpha)
                    // The dot under the rail: failure reads by shape, not only by color.
                    val dot = 6.dp.toPx()
                    drawCircle(colors.failed, dot / 2f, Offset(left + runWidth / 2f, h + 1.dp.toPx() + dot / 2f), alpha)
                }
                PageState.NONE -> Unit
            }
        }

        if (strip.rail == StripRail.OFFLINE) {
            val icon = 12.dp.toPx()
            val x = if (rtl) 0f else width - icon
            translate(left = x, top = h / 2f - icon / 2f) {
                with(cloud) { draw(Size(icon, icon), colorFilter = ColorFilter.tint(colors.failed)) }
            }
        }
    }
}

private fun DrawScope.dashed(color: Color, left: Float, width: Float, h: Float, alpha: Float) {
    val dash = 3.dp.toPx()
    val gap = 2.dp.toPx()
    var x = left
    val end = left + width
    while (x < end) {
        drawRect(color, Offset(x, 0f), Size(minOf(dash, end - x), h), alpha)
        x += dash + gap
    }
}

/**
 * The shape a state has on the strip, for the legend chips: the chips are the legend
 * (design 2.4.2, "Leyenda").
 */
@Composable
fun UpscaleStateSwatch(state: PageState, modifier: Modifier = Modifier) {
    val colors = upscaleStateColors()
    Canvas(modifier = modifier.size(width = 16.dp, height = 12.dp)) {
        val h = 6.dp.toPx()
        val top = (size.height - h) / 2f
        when (state) {
            PageState.DONE -> drawRect(colors.done, Offset(0f, top), Size(size.width, h))
            PageState.WORKING -> drawRect(colors.working, Offset(0f, top), Size(size.width, h))
            PageState.QUEUED -> drawRect(colors.queued, Offset(0f, top + h / 4f), Size(size.width, h / 2f))
            PageState.SKIPPED -> translate(top = top) { dashed(colors.skipped, 0f, size.width, h, 1f) }
            PageState.FAILED -> {
                drawRect(colors.failed, Offset(size.width / 2f - 2.dp.toPx(), 0f), Size(4.dp.toPx(), h))
                drawCircle(colors.failed, 2.5.dp.toPx(), Offset(size.width / 2f, size.height - 2.5.dp.toPx()))
            }
            PageState.NONE -> drawRect(colors.rail, Offset(0f, top), Size(size.width, h))
        }
    }
}

/** The slider's state description: "Page 2 of 40. 12 pages enhanced, 3 queued, 1 with errors". */
@Composable
fun upscaleSliderDescription(currentPage: Int, totalPages: Int, strip: UpscaleStripState): String =
    stringResource(MKMR.strings.upscale_strip_state_description, currentPage, totalPages, upscaleStripSummary(strip))

/** "12 pages enhanced, 3 queued, 1 with errors": what TalkBack says about the strip. */
@Composable
fun upscaleStripSummary(strip: UpscaleStripState): String {
    val c = strip.counts
    val parts = buildList {
        add(pluralStringResource(MKMR.plurals.upscale_strip_pages_enhanced, c.done, c.done))
        if (c.queued > 0) add(stringResource(MKMR.strings.upscale_strip_queued, c.queued))
        if (c.failed > 0) add(stringResource(MKMR.strings.upscale_indicator_with_errors, c.failed))
        if (c.skipped > 0) add(stringResource(MKMR.strings.upscale_indicator_skipped, c.skipped))
        when (strip.rail) {
            StripRail.NOT_CONFIGURED -> add(stringResource(MKMR.strings.upscale_indicator_not_configured))
            StripRail.OFFLINE -> add(stringResource(MKMR.strings.upscale_indicator_offline_title))
            StripRail.ACTIVE -> Unit
        }
    }
    return parts.joinToString(", ")
}

/**
 * The one-line status row above the navigator while the menu shows (the floating indicator hides
 * then): the indicator's state in words, 48 dp tall. Tapping it opens "Enhancement progress",
 * where the strip's legend lives.
 */
@Composable
fun UpscaleStatusRow(modifier: Modifier = Modifier) {
    val store = remember { Injekt.get<UpscaleProgressStore>() }
    val flow = remember(store) { store.activeIndicator() }
    val state by flow.collectAsState(IndicatorState.Hidden)
    val current = state
    if (current == IndicatorState.Hidden || LocalReaderSheetOpen.current) return
    val text = statusLine(current)
    val opener = LocalUpscaleProgressOpener.current
    val a11y = stringResource(MKMR.strings.upscale_indicator_a11y, text)

    // Batch G (mockup 07): a full-width band in the bars' tone with the state glyph and two lines,
    // "Mejorando · 12 de 40" over "2 con error · falta 1 min 30 s aprox.", instead of a pill.
    val lines = indicatorText(current)
    val band = MaterialTheme.colorScheme
        .surfaceColorAtElevation(3.dp)
        .copy(alpha = if (isSystemInDarkTheme()) BAND_ALPHA_DARK else BAND_ALPHA_LIGHT)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(band)
            .heightIn(min = 56.dp)
            .let { m -> if (opener != null) m.clickable(onClick = opener) else m }
            .clearAndSetSemantics {
                contentDescription = a11y
                if (opener != null) role = Role.Button
            }
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StateGlyph(current)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = lines.title.ifBlank { text },
                style = MaterialTheme.typography.bodyMedium,
                // Batch L (mockup V14): the glyph carries the problem's colour, the title stays onSurface
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // Batch L (mockup V14): the row says what to do, "… no responde · Revisar"
            val detail = if (current is IndicatorState.ServerOffline && lines.detail.isNotBlank()) {
                lines.detail + " · " + stringResource(MKMR.strings.upscale_indicator_check)
            } else {
                lines.detail
            }
            if (detail.isNotBlank()) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (opener != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private const val BAND_ALPHA_DARK = 0.9f
private const val BAND_ALPHA_LIGHT = 0.95f

/** "Enhancing · 12 of 40 · about 1 min 30 s left" and its siblings, one line each. */
@Composable
internal fun statusLine(state: IndicatorState): String = when (state) {
    IndicatorState.Hidden -> ""
    IndicatorState.NotConfigured -> stringResource(MKMR.strings.upscale_indicator_not_configured_hint)
    is IndicatorState.Queued -> stringResource(MKMR.strings.upscale_indicator_queued_title, state.total)
    is IndicatorState.Processing -> buildList {
        // Waiting for pages to load reads calm, not "Enhancing".
        if (state.waiting) {
            add(stringResource(MKMR.strings.upscale_indicator_waiting_title, state.done, state.total))
        } else {
            add(stringResource(MKMR.strings.upscale_indicator_processing_title, state.done, state.total))
        }
        if (state.failed > 0) add(stringResource(MKMR.strings.upscale_indicator_with_errors, state.failed))
        state.etaMs?.let { add(etaLine(it)) }
        if (state.waiting && state.failed == 0) add(stringResource(MKMR.strings.upscale_indicator_waiting_pages))
    }.joinToString(" · ")
    is IndicatorState.Done -> "${stringResource(MKMR.strings.upscale_indicator_done_title)} · " +
        stringResource(MKMR.strings.upscale_indicator_done_detail, state.done, state.total)
    is IndicatorState.Error -> "${stringResource(MKMR.strings.upscale_indicator_error_title, state.failed)} · " +
        causeText(state.cause)
    is IndicatorState.ServerOffline -> stringResource(MKMR.strings.upscale_indicator_offline_title)
    // Batch G: "Mejora en pausa · 14 de 20", not "… · Mejorando · 14 de 20"
    is IndicatorState.Paused -> "${stringResource(MKMR.strings.upscale_indicator_paused_title)} · " +
        stringResource(MKMR.strings.upscale_history_count, state.done, state.total)
    is IndicatorState.Stalled -> "${stringResource(MKMR.strings.upscale_indicator_stalled)} · " +
        stringResource(MKMR.strings.upscale_indicator_stalled_hint)
}

@Composable
internal fun etaLine(etaMs: Long): String {
    val totalSeconds = (etaMs / 1000L).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return if (minutes > 0 && seconds == 0) {
        // Batch G: "falta 1 min aprox.", not "falta 1 min 0 s aprox."
        stringResource(MKMR.strings.upscale_indicator_eta_min_only, minutes)
    } else if (minutes > 0) {
        stringResource(MKMR.strings.upscale_indicator_eta_min, minutes, seconds)
    } else {
        stringResource(MKMR.strings.upscale_indicator_eta_sec, seconds)
    }
}
// MIKO <--
