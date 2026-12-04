package eu.kanade.presentation.reader

import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.progress.ChapterUpscaleProgress
import eu.kanade.tachiyomi.util.waifu2x.progress.FailCause
import eu.kanade.tachiyomi.util.waifu2x.progress.IndicatorState
import eu.kanade.tachiyomi.util.waifu2x.progress.PageFilter
import eu.kanade.tachiyomi.util.waifu2x.progress.PageState
import eu.kanade.tachiyomi.util.waifu2x.progress.ServerState
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscalePageRow
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleProgressStore
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleStripState
import eu.kanade.tachiyomi.util.waifu2x.progress.filterPageRows
import eu.kanade.tachiyomi.util.waifu2x.progress.toIndicatorState
import eu.kanade.tachiyomi.util.waifu2x.progress.toRows
import eu.kanade.tachiyomi.util.waifu2x.progress.toStripState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import tachiyomi.domain.upscale.model.UpscaleHistoryConfig
import tachiyomi.domain.upscale.model.UpscaleHistoryEntry
import tachiyomi.domain.upscale.model.UpscaleHistoryOrigin
import tachiyomi.domain.upscale.repository.UpscaleHistoryRepository
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.Locale

// MIKO --> R2.4: "Enhancement progress" (design 2.4.4). One content, two hosts: a fixed-height
// sheet in the reader, a full screen from "Image enhancement". Two tabs with the same names in
// both: "In progress" and "History".

private const val SHEET_HEIGHT_FRACTION = 0.75f
private const val COMPACT_HEIGHT_DP = 480
private const val TICK_EVERY_PAGES = 10
private val ROW_MIN_HEIGHT = 56.dp
private val WIDE_STRIP_HEIGHT = 16.dp

const val UPSCALE_PROGRESS_TAB_CURRENT = 0
const val UPSCALE_PROGRESS_TAB_HISTORY = 1

/**
 * The reader's sheet, 75 % of the screen (the whole height on a short landscape screen).
 * [onRetryFailed] reloads the pages so the failed ones run again; [onReenhanceChapter] clears the
 * chapter's cache first. Either null hides its action.
 */
@Composable
fun UpscaleProgressSheet(
    onDismissRequest: () -> Unit,
    onRetryFailed: (() -> Unit)?,
    onReenhanceChapter: (() -> Unit)?,
) {
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val fraction = if (screenHeightDp < COMPACT_HEIGHT_DP) 1f else SHEET_HEIGHT_FRACTION
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        UpscaleProgressContent(
            inReader = true,
            onRetryFailed = onRetryFailed,
            onReenhanceChapter = onReenhanceChapter,
            showTitle = true,
            modifier = Modifier.height((screenHeightDp * fraction).dp),
        )
    }
}

/** The same content as a screen, opened from "Image enhancement" (4 taps from anywhere). */
class UpscaleProgressScreen(private val initialTab: Int = UPSCALE_PROGRESS_TAB_CURRENT) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(MKMR.strings.upscale_progress_title),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            UpscaleProgressContent(
                inReader = false,
                onRetryFailed = null,
                onReenhanceChapter = null,
                showTitle = false,
                initialTab = initialTab,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
            )
        }
    }
}

/** Active entries and the server they share, collected as one value. */
@Immutable
private data class CurrentWork(
    val entries: ImmutableList<ChapterUpscaleProgress>,
    val server: ServerState,
)

@Composable
private fun UpscaleProgressContent(
    inReader: Boolean,
    onRetryFailed: (() -> Unit)?,
    onReenhanceChapter: (() -> Unit)?,
    showTitle: Boolean,
    modifier: Modifier = Modifier,
    initialTab: Int = UPSCALE_PROGRESS_TAB_CURRENT,
) {
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    Column(modifier = modifier) {
        if (showTitle) {
            Text(
                text = stringResource(MKMR.strings.upscale_progress_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
            )
        }
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(
                selected = tab == UPSCALE_PROGRESS_TAB_CURRENT,
                onClick = { tab = UPSCALE_PROGRESS_TAB_CURRENT },
                text = { Text(stringResource(MKMR.strings.upscale_progress_tab_current)) },
            )
            Tab(
                selected = tab == UPSCALE_PROGRESS_TAB_HISTORY,
                onClick = { tab = UPSCALE_PROGRESS_TAB_HISTORY },
                text = { Text(stringResource(MKMR.strings.upscale_progress_tab_history)) },
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            when (tab) {
                UPSCALE_PROGRESS_TAB_HISTORY -> HistoryTab()
                else -> CurrentTab(inReader, onRetryFailed, onReenhanceChapter)
            }
        }
    }
}

// --- In progress ---------------------------------------------------------------------------

@Composable
private fun CurrentTab(
    inReader: Boolean,
    onRetryFailed: (() -> Unit)?,
    onReenhanceChapter: (() -> Unit)?,
) {
    val store = remember { Injekt.get<UpscaleProgressStore>() }
    val flow = remember(store, inReader) {
        store.snapshot.map { s ->
            // In the reader, the chapter on screen; elsewhere, every active job (downloads too).
            val entries = if (inReader) {
                listOfNotNull(s.activeChapterId?.let { s.chapters[it] })
            } else {
                s.chapters.values.sortedBy { it.chapterId }
            }
            CurrentWork(entries.toImmutableList(), s.server)
        }.distinctUntilChanged()
    }
    val work by flow.collectAsState(CurrentWork(persistentListOf(), ServerState.Ok))
    var filter by rememberSaveable { mutableStateOf(PageFilter.NEEDS_ATTENTION) }
    var confirmReenhance by remember { mutableStateOf<ChapterUpscaleProgress?>(null) }

    if (work.entries.isEmpty()) {
        EmptyText(stringResource(MKMR.strings.upscale_progress_nothing))
        return
    }

    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
        work.entries.forEach { entry ->
            val strip = entry.toStripState(work.server)
            val rows = filterPageRows(entry.toRows(), filter)
            item(key = "header-${entry.chapterId}") {
                ChapterHeader(entry, entry.toIndicatorState(work.server))
            }
            val failed = entry.count(PageState.FAILED)
            if ((failed > 0 && onRetryFailed != null) || onReenhanceChapter != null) {
                item(key = "actions-${entry.chapterId}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (failed > 0 && onRetryFailed != null) {
                            OutlinedButton(onClick = onRetryFailed, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(stringResource(MKMR.strings.upscale_progress_retry_failed, failed))
                            }
                        }
                        if (onReenhanceChapter != null) {
                            TextButton(
                                onClick = { confirmReenhance = entry },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(MKMR.strings.upscale_progress_reenhance))
                            }
                        }
                    }
                }
            }
            if (strip != null) {
                item(key = "strip-${entry.chapterId}") { WideStrip(strip) }
                item(key = "chips-${entry.chapterId}") {
                    CountChips(
                        strip = strip,
                        filter = filter,
                        onFilter = { filter = if (filter == it) PageFilter.NEEDS_ATTENTION else it },
                    )
                }
            }
            if (rows.isEmpty()) {
                if (filter == PageFilter.NEEDS_ATTENTION) {
                    item(key = "none-${entry.chapterId}") {
                        EmptyText(stringResource(MKMR.strings.upscale_progress_no_problems))
                    }
                }
            } else {
                items(rows, key = { "page-${entry.chapterId}-${it.index}" }) { row ->
                    PageRow(row, onRetry = onRetryFailed.takeIf { row.state == PageState.FAILED })
                }
            }
        }
    }

    confirmReenhance?.let { entry ->
        AlertDialog(
            onDismissRequest = { confirmReenhance = null },
            title = { Text(stringResource(MKMR.strings.upscale_progress_reenhance)) },
            text = {
                // Says the consequence before it happens (C2-22).
                Text(stringResource(MKMR.strings.upscale_progress_reenhance_confirm, entry.total, entry.chapterName))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmReenhance = null
                        onReenhanceChapter?.invoke()
                    },
                ) {
                    Text(stringResource(MKMR.strings.upscale_progress_reenhance_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReenhance = null }) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun ChapterHeader(entry: ChapterUpscaleProgress, state: IndicatorState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(MKMR.strings.upscale_progress_chapter, entry.mangaTitle, entry.chapterName),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val problem = state is IndicatorState.Error ||
            state is IndicatorState.ServerOffline ||
            state is IndicatorState.NotConfigured ||
            state is IndicatorState.Stalled
        Text(
            text = statusLine(state),
            style = MaterialTheme.typography.bodyMedium,
            color = if (problem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val done = entry.count(PageState.DONE)
        LinearProgressIndicator(
            progress = { if (entry.total > 0) done.toFloat() / entry.total else 0f },
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            drawStopIndicator = {},
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
        )
    }
}

/** The navigator's strip at 16 dp, with a tick every 10 pages. */
@Composable
private fun WideStrip(strip: UpscaleStripState) {
    val summary = upscaleStripSummary(strip)
    val tickColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            // Room for the failure dots under the rail.
            .height(WIDE_STRIP_HEIGHT + 8.dp)
            .semantics { contentDescription = summary },
    ) {
        UpscaleStripRail(
            strip = strip,
            railHeight = WIDE_STRIP_HEIGHT,
            modifier = Modifier
                .fillMaxWidth()
                .height(WIDE_STRIP_HEIGHT),
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(WIDE_STRIP_HEIGHT),
        ) {
            if (strip.total <= TICK_EVERY_PAGES) return@Canvas
            val stroke = 1.dp.toPx()
            var page = TICK_EVERY_PAGES
            while (page < strip.total) {
                val along = page.toFloat() / strip.total
                val x = size.width * if (layoutDirection == LayoutDirection.Rtl) 1f - along else along
                drawLine(tickColor, Offset(x, 0f), Offset(x, size.height / 3f), stroke)
                page += TICK_EVERY_PAGES
            }
        }
    }
}

/**
 * "Enhanced 12 · Queued 3 · Error 2 · Skipped 1": the legend (each chip leads with its state's
 * shape on the strip) and the filter. Wraps onto a second line when the chips don't fit, so every
 * chip stays on screen at a large font (a sideways scroll left "Skipped" past the edge at 1.3).
 */
@Composable
private fun CountChips(strip: UpscaleStripState, filter: PageFilter, onFilter: (PageFilter) -> Unit) {
    val c = strip.counts
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val chips = listOf(
            Triple(PageState.DONE, PageFilter.DONE, stringResource(MKMR.strings.upscale_progress_chip_done, c.done)),
            Triple(PageState.QUEUED, PageFilter.QUEUED, stringResource(MKMR.strings.upscale_progress_chip_queued, c.queued)),
            Triple(PageState.FAILED, PageFilter.FAILED, stringResource(MKMR.strings.upscale_progress_chip_failed, c.failed)),
            Triple(PageState.SKIPPED, PageFilter.SKIPPED, stringResource(MKMR.strings.upscale_progress_chip_skipped, c.skipped)),
        ) + listOfNotNull(
            // Only when the chapter was opened past its first pages: those were never asked for.
            Triple(
                PageState.NONE,
                PageFilter.NOT_REQUESTED,
                stringResource(MKMR.strings.upscale_progress_chip_not_requested, c.notRequested),
            ).takeIf { c.notRequested > 0 },
        )
        chips.forEach { (state, chipFilter, label) ->
            CountChip(state, label, selected = filter == chipFilter) { onFilter(chipFilter) }
        }
    }
}

@Composable
private fun CountChip(state: PageState, label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { UpscaleStateSwatch(state) },
        modifier = Modifier.heightIn(min = 48.dp),
    )
}

@Composable
private fun PageRow(row: UpscalePageRow, onRetry: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_MIN_HEIGHT)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        UpscaleStateSwatch(row.state)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (row.variant.isNotEmpty()) {
                    stringResource(MKMR.strings.upscaling_page_number_variant, row.index + 1, row.variant)
                } else {
                    stringResource(MKMR.strings.upscaling_page_number, row.index + 1)
                },
                style = MaterialTheme.typography.bodyLarge,
            )
            val (detail, isError) = pageDetail(row)
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onRetry != null) {
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(MKMR.strings.upscale_progress_retry))
            }
        }
    }
}

/** Text first: every state reads without its color. */
@Composable
private fun pageDetail(row: UpscalePageRow): Pair<String, Boolean> = when (row.state) {
    PageState.NONE -> if (row.notRequested) {
        stringResource(MKMR.strings.upscale_page_not_requested) to false
    } else {
        stringResource(MKMR.strings.upscale_page_not_started) to false
    }
    PageState.QUEUED -> stringResource(MKMR.strings.upscaling_status_queued) to false
    PageState.WORKING -> stringResource(MKMR.strings.upscaling_status_processing) to false
    PageState.SKIPPED -> stringResource(MKMR.strings.upscale_page_skipped) to false
    PageState.FAILED -> {
        val cause = row.failure?.cause
        (if (cause != null) causeText(cause) else stringResource(MKMR.strings.upscaling_status_failed)) to true
    }
    PageState.DONE -> {
        val scale = row.effectiveScale
        if (scale != null) {
            val formatted = String.format(Locale.getDefault(), "%.2f", scale)
            stringResource(MKMR.strings.upscale_progress_effective_scale, formatted) to false
        } else {
            stringResource(MKMR.strings.upscaling_status_done) to false
        }
    }
}

// --- History -------------------------------------------------------------------------------

@Composable
private fun HistoryTab() {
    val repository = remember { Injekt.get<UpscaleHistoryRepository>() }
    val flow = remember(repository) { repository.subscribeRecent(UpscaleHistoryConfig.MAX_ENTRIES) }
    val entries by flow.collectAsState(null)
    val list = entries ?: return
    if (list.isEmpty()) {
        EmptyText(stringResource(MKMR.strings.upscale_history_empty))
        return
    }
    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
        items(list, key = { it.id }) { entry -> HistoryRow(entry) }
    }
}

@Composable
private fun HistoryRow(entry: UpscaleHistoryEntry) {
    var expanded by rememberSaveable(entry.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val counts = entry.counts
    val mode = stringResource(
        if (entry.mode == EnhancementMode.REMOTE) {
            MKMR.strings.upscale_history_on_server
        } else {
            MKMR.strings.upscale_history_on_device
        },
    )
    val time = remember(entry.startedAt, entry.finishedAt) {
        DateUtils.formatDateTime(
            context,
            entry.finishedAt ?: entry.startedAt,
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
        )
    }
    val line = stringResource(
        MKMR.strings.upscale_history_line,
        counts.done,
        counts.total,
        durationText(entry.durationMs),
        mode,
        time,
    )
    val toggleLabel = stringResource(
        if (expanded) MKMR.strings.upscale_history_hide_details else MKMR.strings.upscale_history_show_details,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = toggleLabel) { expanded = !expanded }
            .heightIn(min = ROW_MIN_HEIGHT)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(MKMR.strings.upscale_progress_chapter, entry.mangaTitle, entry.chapterName),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (entry.finishedAt == null) {
                    Tag(stringResource(MKMR.strings.upscale_history_in_progress), MaterialTheme.colorScheme.primary)
                }
                if (entry.origin == UpscaleHistoryOrigin.DOWNLOAD) {
                    Tag(
                        stringResource(MKMR.strings.upscale_history_at_download),
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (counts.failed > 0) {
                    Tag(
                        stringResource(MKMR.strings.upscale_indicator_failed_short, counts.failed),
                        MaterialTheme.colorScheme.error,
                    )
                }
            }
            if (expanded) {
                entry.model?.let {
                    Text(
                        text = stringResource(MKMR.strings.upscale_history_model, it),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (counts.skipped > 0) {
                    Text(
                        text = stringResource(MKMR.strings.upscale_indicator_skipped, counts.skipped),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                entry.lastError?.let { error ->
                    val cause = remember(error) { FailCause.entries.firstOrNull { it.name == error } }
                    val reason = if (cause != null) causeText(cause) else error
                    Text(
                        text = stringResource(MKMR.strings.upscale_history_last_error, reason),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        // Says it expands, so a tap is never a surprise (C2-13).
        Icon(
            imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Tag(text: String, color: Color) {
    Text(text = text, style = MaterialTheme.typography.labelMedium, color = color)
}

@Composable
private fun EmptyText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
    )
}

@Composable
internal fun durationText(ms: Long): String {
    val totalSeconds = (ms / 1000L).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return if (minutes > 0) {
        stringResource(MKMR.strings.upscale_duration_min_sec, minutes, seconds)
    } else {
        stringResource(MKMR.strings.upscale_duration_sec, seconds)
    }
}
// MIKO <--
