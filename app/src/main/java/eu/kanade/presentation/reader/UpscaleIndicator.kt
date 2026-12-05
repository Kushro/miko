package eu.kanade.presentation.reader

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.waifu2x.UpscaleIndicatorStyle
import eu.kanade.tachiyomi.util.waifu2x.progress.FailCause
import eu.kanade.tachiyomi.util.waifu2x.progress.IndicatorState
import eu.kanade.tachiyomi.util.waifu2x.progress.PauseReason
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleProgressStore
import eu.kanade.tachiyomi.util.waifu2x.progress.activeChapterName
import eu.kanade.tachiyomi.util.waifu2x.progress.activeIndicator
import eu.kanade.tachiyomi.util.waifu2x.progress.shortChapterNumber
import kotlinx.coroutines.delay
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.mikoColors
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> R2.3: the one image-enhancement indicator (design 2.4.3). It replaces the four overlay
// variants A–D and reads its own small state from UpscaleProgressStore, never the reader State.

private const val DONE_HIDE_MS = 4_000L
private val COMPACT_HEIGHT = 32.dp
private val COMPACT_MAX_WIDTH = 132.dp
private val DETAILED_HEIGHT = 64.dp
// Batch K: 300 dp, so the waiting line is not cut at font scale 1.0
private val DETAILED_MAX_WIDTH = 300.dp
private val TOUCH_TARGET = 48.dp

/**
 * Draws the indicator in the corner the user picked, or nothing. Hidden while the reader menu is
 * shown (the menu's slider takes over), when the style is off, and a few seconds after "done".
 *
 * @param onClick receives the state that was tapped: "not configured" should open the settings,
 *   everything else the chapter's progress.
 */
@Composable
fun UpscaleIndicator(
    menuVisible: Boolean,
    onClick: (IndicatorState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val preferences = remember { Injekt.get<ReaderPreferences>() }
    val store = remember { Injekt.get<UpscaleProgressStore>() }
    val style by preferences.upscaleIndicator().collectAsState()
    val position by preferences.enhancementOverlayPosition().collectAsState()
    val opacityPct by preferences.enhancementOverlayOpacity().collectAsState()
    val indicatorFlow = remember(store) { store.activeIndicator() }
    val state by indicatorFlow.collectAsState(IndicatorState.Hidden)
    // Batch K (mockup V18): the detailed panel names the chapter, "Cap. 333 · …"
    val chapterNameFlow = remember(store) { store.activeChapterName() }
    val chapterName by chapterNameFlow.collectAsState(null)
    val chapterLabel = chapterName?.let(::shortChapterNumber)
        ?.let { stringResource(MKMR.strings.activity_chapter_number, it) }

    // "Done" hides after the accessibility-recommended time; a new chapter's "Done" shows again.
    var dismissedDone by remember { mutableStateOf<IndicatorState?>(null) }
    val accessibilityManager = LocalAccessibilityManager.current
    LaunchedEffect(state) {
        if (state is IndicatorState.Done) {
            val timeout = accessibilityManager?.calculateRecommendedTimeoutMillis(
                DONE_HIDE_MS,
                containsIcons = true,
                containsText = true,
            ) ?: DONE_HIDE_MS
            delay(timeout)
            dismissedDone = state
        }
    }

    val current = state
    if (style == UpscaleIndicatorStyle.OFF || menuVisible || current == IndicatorState.Hidden || current == dismissedDone) {
        return
    }

    val alignment = when (position) {
        1 -> Alignment.BottomEnd
        2 -> Alignment.TopStart
        3 -> Alignment.TopEnd
        else -> Alignment.BottomStart
    }
    val atBottom = position == 0 || position == 1
    val detailed = style == UpscaleIndicatorStyle.DETAILED
    // The detailed panel sits above the page-number line so it never covers it.
    val bottomPadding = if (atBottom && detailed) 40.dp else 8.dp

    val text = indicatorText(current)
    Box(
        modifier = modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = bottomPadding),
        contentAlignment = alignment,
    ) {
        // A polite live region with the state's short phrase only, so a screen reader hears
        // "done" or "offline" once, not every page that finishes.
        Box(
            modifier = Modifier
                .size(1.dp)
                .clearAndSetSemantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = text.announce
                },
        )
        Box(
            modifier = Modifier
                .sizeIn(minWidth = TOUCH_TARGET, minHeight = TOUCH_TARGET)
                .clickable(onClick = { onClick(current) })
                .clearAndSetSemantics {
                    role = Role.Button
                    contentDescription = text.full
                },
            contentAlignment = Alignment.Center,
        ) {
            val containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = opacityPct.coerceIn(10, 100) / 100f)
            if (detailed) {
                DetailedPanel(current, text, containerColor, chapterLabel)
            } else {
                CompactPill(current, text, containerColor)
            }
        }
    }
}

/**
 * The indicator's look for [state] alone, with no position, tap or live region: what the
 * "Image enhancement" screen's preview draws, so it always matches the reader.
 */
@Composable
fun UpscaleIndicatorContent(state: IndicatorState, style: Int, opacityPct: Int) {
    if (state == IndicatorState.Hidden || style == UpscaleIndicatorStyle.OFF) return
    val text = indicatorText(state)
    val alpha = opacityPct.coerceIn(10, 100) / 100f
    val containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)
    if (style == UpscaleIndicatorStyle.DETAILED) {
        DetailedPanel(state, text, containerColor)
    } else {
        CompactPill(state, text, containerColor)
    }
}

@Composable
private fun CompactPill(state: IndicatorState, text: IndicatorText, containerColor: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = problemOutline(state),
        modifier = Modifier
            .height(COMPACT_HEIGHT)
            .widthIn(max = COMPACT_MAX_WIDTH),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StateGlyph(state)
            Text(
                text = text.short,
                style = MaterialTheme.typography.labelMedium,
                color = text.color(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // Enhancing with errors: the count stays, a badge adds the failures.
            if (state is IndicatorState.Processing && state.failed > 0) {
                Badge(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ) {
                    // Batch K (mockup V19): "! 2", the mark and the count
                    Icon(Icons.Filled.Error, contentDescription = null, modifier = Modifier.size(12.dp))
                    Text(state.failed.toString(), modifier = Modifier.padding(start = 2.dp))
                }
            }
        }
    }
}

@Composable
private fun DetailedPanel(
    state: IndicatorState,
    text: IndicatorText,
    containerColor: Color,
    chapterLabel: String? = null,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = problemOutline(state),
        modifier = Modifier
            .height(DETAILED_HEIGHT)
            .widthIn(max = DETAILED_MAX_WIDTH),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StateGlyph(state)
                Column {
                    Text(
                        text = text.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = text.color(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = detailedLine(state, text.detail, chapterLabel),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            // Space for the bar is always reserved, so the panel's height never changes.
            val fraction = state.fraction()
            if (fraction != null) {
                LinearProgressIndicator(
                    progress = { fraction },
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    drawStopIndicator = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                )
            } else {
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

/** Batch L (mockups V21, V22): an error or offline indicator is outlined in `error`. */
@Composable
private fun problemOutline(state: IndicatorState): BorderStroke? =
    if (state is IndicatorState.Error || state is IndicatorState.ServerOffline) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.error)
    } else {
        null
    }

/**
 * Batch K (mockups V18, V19): while enhancing without failures the second line starts with the
 * chapter ("Cap. 333 · falta 1 min 30 s aprox."); with failures their count leads instead.
 */
internal fun detailedLine(state: IndicatorState, detail: String, chapterLabel: String?): String =
    if (chapterLabel != null && state is IndicatorState.Processing && state.failed == 0) {
        "$chapterLabel · $detail"
    } else {
        detail
    }

/**
 * The icon of each state; the ring carries the progress itself. Never color alone. Also the
 * leading glyph of the reader sheet's status card (F-02).
 */
@Composable
internal fun StateGlyph(state: IndicatorState) {
    val fraction = state.fraction()
    if (state is IndicatorState.Processing && fraction != null) {
        CircularProgressIndicator(
            progress = { fraction },
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeWidth = 3.dp,
            modifier = Modifier.size(20.dp),
        )
        return
    }
    val (icon, tint) = when (state) {
        IndicatorState.NotConfigured -> Icons.Outlined.Settings to MaterialTheme.colorScheme.onSurface
        is IndicatorState.Queued -> Icons.Filled.HourglassEmpty to MaterialTheme.colorScheme.onSurface
        is IndicatorState.Done -> Icons.Filled.CheckCircle to MaterialTheme.mikoColors.success
        // Batch K (mockups V13-V15, V21-V23): filled error mark, amber pause circle
        is IndicatorState.Error -> Icons.Filled.Error to MaterialTheme.colorScheme.error
        is IndicatorState.ServerOffline -> Icons.Outlined.CloudOff to MaterialTheme.colorScheme.error
        is IndicatorState.Paused -> Icons.Outlined.PauseCircle to MaterialTheme.mikoColors.warning
        is IndicatorState.Stalled -> Icons.Outlined.Warning to MaterialTheme.mikoColors.warning
        else -> null to Color.Unspecified
    }
    if (icon != null) Glyph(icon, tint)
}

@Composable
private fun Glyph(icon: ImageVector, tint: Color) {
    // Decorative: the state is always said in the text next to it and in the button's name.
    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
}

private fun IndicatorState.fraction(): Float? = when (this) {
    is IndicatorState.Processing -> if (total > 0) done.toFloat() / total else 0f
    is IndicatorState.Queued -> 0f
    is IndicatorState.Paused -> if (total > 0) done.toFloat() / total else 0f
    is IndicatorState.Stalled -> if (total > 0) done.toFloat() / total else 0f
    else -> null
}

/** Every string the indicator shows or says for one state; the sheet's status card reads it too. */
internal data class IndicatorText(
    val short: String,
    val title: String,
    val detail: String,
    val full: String,
    val isProblem: Boolean,
    /** What the live region says: the state, never the page count. */
    val announce: String = short,
) {
    // Batch K (mockups V13, V14, V22): the glyph carries the problem's colour; the title stays
    // onSurface so it reads on the dark chrome
    @Composable
    fun color(): Color = MaterialTheme.colorScheme.onSurface
}

@Composable
internal fun indicatorText(state: IndicatorState): IndicatorText {
    val text = when (state) {
        IndicatorState.Hidden -> IndicatorText("", "", "", "", false)
        IndicatorState.NotConfigured -> {
            val title = stringResource(MKMR.strings.upscale_indicator_not_configured)
            IndicatorText(title, title, stringResource(MKMR.strings.upscale_indicator_not_configured_hint), title, true)
        }
        is IndicatorState.Queued -> IndicatorText(
            short = stringResource(MKMR.strings.upscale_indicator_queued),
            title = stringResource(MKMR.strings.upscale_indicator_queued_title, state.total),
            detail = if (state.remote) {
                stringResource(MKMR.strings.upscale_indicator_queued_server)
            } else {
                stringResource(MKMR.strings.upscale_indicator_queued_hint)
            },
            full = stringResource(MKMR.strings.upscale_indicator_queued_title, state.total),
            isProblem = false,
        )
        is IndicatorState.Processing -> {
            val parts = buildList {
                if (state.failed > 0) add(stringResource(MKMR.strings.upscale_indicator_with_errors, state.failed))
                if (state.skipped > 0) add(stringResource(MKMR.strings.upscale_indicator_skipped, state.skipped))
                state.etaMs?.let { add(etaText(it)) }
            }
            // Waiting for pages to load: calm, not "Working" (and never "No progress").
            val title = if (state.waiting) {
                stringResource(MKMR.strings.upscale_indicator_waiting_title, state.done, state.total)
            } else {
                stringResource(MKMR.strings.upscale_indicator_processing_title, state.done, state.total)
            }
            val idle = if (state.waiting) {
                stringResource(MKMR.strings.upscale_indicator_waiting_pages)
            } else {
                stringResource(MKMR.strings.upscale_indicator_working)
            }
            val detail = parts.joinToString(" · ").ifEmpty { idle }
            IndicatorText(
                short = stringResource(MKMR.strings.upscale_indicator_count, state.done, state.total),
                title = title,
                detail = detail,
                full = "$title. $detail",
                isProblem = false,
                announce = if (state.failed > 0) {
                    stringResource(MKMR.strings.upscale_indicator_with_errors, state.failed)
                } else {
                    idle
                },
            )
        }
        is IndicatorState.Done -> {
            val title = stringResource(MKMR.strings.upscale_indicator_done_title)
            val detail = if (state.notRequested > 0) {
                stringResource(MKMR.strings.upscale_indicator_done_not_requested, state.done, state.notRequested)
            } else if (state.skipped > 0) {
                stringResource(MKMR.strings.upscale_indicator_done_skipped, state.done, state.skipped)
            } else {
                stringResource(MKMR.strings.upscale_indicator_done_detail, state.done, state.total)
            }
            IndicatorText(stringResource(MKMR.strings.upscale_indicator_done), title, detail, "$title. $detail", false)
        }
        is IndicatorState.Error -> {
            // Batch K (mockup V13): "2 páginas no se mejoraron" / "Error del servidor · Reintentar"
            val title = pluralStringResource(MKMR.plurals.upscale_indicator_pages_failed, state.failed, state.failed)
            val detail = "${causeText(state.cause)} · ${stringResource(MKMR.strings.upscale_progress_retry)}"
            IndicatorText(
                short = stringResource(MKMR.strings.upscale_indicator_failed_short, state.failed),
                title = title,
                detail = detail,
                full = "$title. ${causeText(state.cause)}",
                isProblem = true,
            )
        }
        is IndicatorState.ServerOffline -> {
            val title = stringResource(MKMR.strings.upscale_indicator_offline_title)
            val detail = if (state.host.isNotBlank()) {
                // Batch L (mockup V22): the indicator says only "192.168.1.20:8283 no responde";
                // the status row adds "· Revisar" (UpscaleStrip)
                stringResource(MKMR.strings.upscale_indicator_offline_detail, state.host)
            } else {
                causeText(FailCause.CONNECTION_REFUSED)
            }
            IndicatorText(stringResource(MKMR.strings.upscale_indicator_offline), title, detail, "$title. $detail", true)
        }
        is IndicatorState.Paused -> {
            val title = stringResource(MKMR.strings.upscale_indicator_paused_title)
            val detail = when (state.reason) {
                PauseReason.USER -> stringResource(MKMR.strings.upscale_indicator_paused_user)
                PauseReason.INPUT_PROTECTION -> stringResource(MKMR.strings.upscale_indicator_paused_protection)
            }
            IndicatorText(stringResource(MKMR.strings.upscale_indicator_paused), title, detail, "$title. $detail", false)
        }
        is IndicatorState.Stalled -> {
            // The real time since the last event, refreshed while this state shows.
            val seconds by produceState(initialValue = secondsSince(state.lastEventAt), state.lastEventAt) {
                while (true) {
                    value = secondsSince(state.lastEventAt)
                    delay(5_000L)
                }
            }
            val title = stringResource(MKMR.strings.upscale_indicator_stalled_title, seconds)
            val detail = stringResource(MKMR.strings.upscale_indicator_stalled_hint)
            IndicatorText(stringResource(MKMR.strings.upscale_indicator_stalled), title, detail, "$title. $detail", true)
        }
    }
    return text.copy(full = stringResource(MKMR.strings.upscale_indicator_a11y, text.full))
}

private fun secondsSince(elapsedRealtime: Long): Int =
    ((SystemClock.elapsedRealtime() - elapsedRealtime) / 1000L).toInt().coerceAtLeast(0)

/** Batch H: the strip's wording, so whole minutes read "falta 1 min aprox." here too. */
@Composable
private fun etaText(etaMs: Long): String = etaLine(etaMs)

/** Short reason of a failure; also used by the reader sheet's page rows. */
@Composable
fun causeText(cause: FailCause): String = stringResource(
    when (cause) {
        FailCause.NOT_CONFIGURED -> MKMR.strings.upscale_cause_not_configured
        FailCause.CONNECTION_REFUSED -> MKMR.strings.upscale_cause_connection_refused
        FailCause.TIMEOUT -> MKMR.strings.upscale_cause_timeout
        FailCause.SERVER_ERROR -> MKMR.strings.upscale_cause_server_error
        FailCause.WRONG_SERVICE -> MKMR.strings.upscale_cause_wrong_service
        FailCause.DECODE -> MKMR.strings.upscale_cause_decode
    },
)
/** F-03: "Tap to resume" on the indicator ends the user's pause of the chapter on screen. */
fun resumeUpscaleUserPause() {
    val store = Injekt.get<UpscaleProgressStore>()
    val chapterId = store.snapshot.value.activeChapterId ?: return
    store.setPaused(chapterId, null)
}
// MIKO <--
