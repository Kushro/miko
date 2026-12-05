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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Pending
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.MikoSheetHandle
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.formatDecimal
import eu.kanade.presentation.util.formatFileSize
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsActivity
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.RemoteUpscaler
import eu.kanade.tachiyomi.util.waifu2x.UpscaleModels
import eu.kanade.tachiyomi.util.waifu2x.progress.ChapterUpscaleProgress
import eu.kanade.tachiyomi.util.waifu2x.progress.FailCause
import eu.kanade.tachiyomi.util.waifu2x.progress.HistoryRowKind
import eu.kanade.tachiyomi.util.waifu2x.progress.IndicatorState
import eu.kanade.tachiyomi.util.waifu2x.progress.PageFilter
import eu.kanade.tachiyomi.util.waifu2x.progress.PageState
import eu.kanade.tachiyomi.util.waifu2x.progress.PauseReason
import eu.kanade.tachiyomi.util.waifu2x.progress.ServerState
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleOrigin
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscalePageRow
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleProgressStore
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleStripState
import eu.kanade.tachiyomi.util.waifu2x.progress.canRetry
import eu.kanade.tachiyomi.util.waifu2x.progress.filterPageRows
import eu.kanade.tachiyomi.util.waifu2x.progress.groupHistoryByDay
import eu.kanade.tachiyomi.util.waifu2x.progress.historyRowKind
import eu.kanade.tachiyomi.util.waifu2x.progress.historySummaries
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
import tachiyomi.presentation.core.components.LocalSheetSide
import tachiyomi.presentation.core.components.SheetSideHeight
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.mikoColors
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.ZoneId
import java.util.concurrent.TimeUnit

// MIKO --> R2.4: "Enhancement progress" (design 2.4.4). One content, two hosts: a fixed-height
// sheet in the reader, a full screen from "Image enhancement". Two tabs with the same names in
// both: "In progress" and "History". F-03, F-09, F-10: laid out as mockups 09 and 10 (heading,
// actions with Pause / Resume and "More", mode footer; history by day with icons, "Retry", a
// summary and the retention line).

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
    val context = LocalContext.current
    // MIKO --> side sheets: full height on a side; the 75 % rule is the bottom placement's only
    AdaptiveSheet(onDismissRequest = onDismissRequest, sideHeight = SheetSideHeight.Fill) {
        val height = if (LocalSheetSide.current.isSide) {
            Modifier.fillMaxHeight()
        } else {
            Modifier.height((screenHeightDp * fraction).dp)
        }
        // MIKO <--
        // Batch K (mockup 09): the same handle as the reader sheet above the title
        Column(modifier = height) {
            MikoSheetHandle(onDismiss = onDismissRequest)
            UpscaleProgressContent(
                inReader = true,
                onRetryFailed = onRetryFailed,
                onReenhanceChapter = onReenhanceChapter,
                onConfigure = {
                    onDismissRequest()
                    context.startActivity(ReaderSettingsActivity.newIntent(context, enhancement = true))
                },
                showTitle = true,
                modifier = Modifier.weight(1f),
            )
        }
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
                // Opened from "Image enhancement": going back is configuring.
                onConfigure = navigator::pop,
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
    onConfigure: () -> Unit,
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
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
            )
        }
        // Batch K (mockups 09/10): on the sheet's own surface, primary when selected, the other
        // label onSurfaceVariant
        PrimaryTabRow(
            selectedTabIndex = tab,
            containerColor = if (showTitle) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surface
            },
        ) {
            Tab(
                selected = tab == UPSCALE_PROGRESS_TAB_CURRENT,
                onClick = { tab = UPSCALE_PROGRESS_TAB_CURRENT },
                text = { Text(stringResource(MKMR.strings.upscale_progress_tab_current)) },
                selectedContentColor = MaterialTheme.colorScheme.primary,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Tab(
                selected = tab == UPSCALE_PROGRESS_TAB_HISTORY,
                onClick = { tab = UPSCALE_PROGRESS_TAB_HISTORY },
                text = { Text(stringResource(MKMR.strings.upscale_progress_tab_history)) },
                selectedContentColor = MaterialTheme.colorScheme.primary,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            when (tab) {
                UPSCALE_PROGRESS_TAB_HISTORY -> HistoryTab(inReader, onRetryFailed)
                else -> CurrentTab(inReader, onRetryFailed, onReenhanceChapter, onConfigure)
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
    onConfigure: () -> Unit,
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
                if (filter == PageFilter.NEEDS_ATTENTION) {
                    item(key = "attention-${entry.chapterId}") {
                        SectionHeading(stringResource(MKMR.strings.upscale_progress_needs_attention))
                    }
                }
                items(rows, key = { "page-${entry.chapterId}-${it.index}" }) { row ->
                    PageRow(row, onRetry = onRetryFailed.takeIf { row.state == PageState.FAILED })
                }
            }
            item(key = "actions-${entry.chapterId}") {
                ChapterActions(
                    entry = entry,
                    onRetryFailed = onRetryFailed,
                    // Batch L (mockup 09): no "⋮" here; "Volver a mejorar este capítulo" lives in
                    // the reader sheet's Mejora tab (mockup 16)
                    onReenhance = null,
                )
            }
        }
        item(key = "footer") {
            HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
            ModeFooter(work.entries.first(), onConfigure)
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
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) {},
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
    }
}

/**
 * "Pause" or "Resume", "Retry N failed" and, under "More", "Enhance the chapter again" (mockup
 * 09, proposal 2.4.4 (2)). Pausing is the user's pause on the chapter the reader shows: the
 * enhancer waits on it (`ImageEnhancer.awaitNotPaused`), and the indicator says "Tap to resume".
 */
@Composable
private fun ChapterActions(
    entry: ChapterUpscaleProgress,
    onRetryFailed: (() -> Unit)?,
    onReenhance: (() -> Unit)?,
) {
    val store = remember { Injekt.get<UpscaleProgressStore>() }
    val failed = entry.count(PageState.FAILED)
    val userPaused = entry.paused == PauseReason.USER
    val canPause = entry.origin == UpscaleOrigin.READER && (entry.awaitsWork || entry.paused != null)
    if (!canPause && (failed == 0 || onRetryFailed == null) && onReenhance == null) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (canPause) {
                OutlinedButton(
                    onClick = { store.setPaused(entry.chapterId, if (userPaused) null else PauseReason.USER) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(if (userPaused) MR.strings.action_resume else MR.strings.action_pause))
                }
            }
            if (failed > 0 && onRetryFailed != null) {
                Button(onClick = onRetryFailed, modifier = Modifier.heightIn(min = 48.dp)) {
                    // Batch F: "Reintentar 1 fallida", a plural
                    Text(pluralStringResource(MKMR.plurals.upscale_progress_retry_failed_n, failed, failed))
                }
            }
        }
        if (onReenhance != null) {
            var menu by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(MR.strings.label_more))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(MKMR.strings.upscale_progress_reenhance)) },
                        onClick = {
                            menu = false
                            onReenhance()
                        },
                    )
                }
            }
        }
    }
}

/**
 * "On a server · Real-ESRGAN Anime · 3.2 s per page" and "Configure" (mockup 09): where the work
 * runs, with what, and how fast; the model is asked of the server once, the time per page is the
 * chapter's moving average.
 */
@Composable
private fun ModeFooter(entry: ChapterUpscaleProgress, onConfigure: () -> Unit) {
    val preferences = remember { Injekt.get<ReaderPreferences>() }
    val remote = entry.mode == EnhancementMode.REMOTE
    val model by produceState<String?>(initialValue = null, remote) {
        value = if (remote) {
            val host = preferences.remoteUpscalerHost().get()
            if (host.isBlank()) {
                null
            } else {
                runCatching { RemoteUpscaler.checkStatus(host, preferences.remoteUpscalerPort().get()) }
                    .getOrNull()
                    ?.let { (it["model_display_name"] ?: it["model"]) as? String }
                    ?.takeIf(String::isNotBlank)
            }
        } else {
            UpscaleModels.displayName(preferences.realCuganModel().get())
        }
    }
    val perPage = entry.msPerPage?.let { secondsPerPage(it) }
    val line = listOfNotNull(
        stringResource(if (remote) MKMR.strings.upscale_history_on_server else MKMR.strings.upscale_history_on_device),
        model,
        perPage?.let { stringResource(MKMR.strings.upscale_progress_seconds_per_page, it) },
    ).joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_MIN_HEIGHT)
            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            imageVector = if (remote) Icons.Outlined.Dns else Icons.Outlined.PhoneAndroid,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = line,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onConfigure, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(MKMR.strings.upscale_progress_configure))
        }
    }
}

/** "3,2" in the locale's decimals, for "s per page". */
// Batch F/G: the app's language (per-app locale), not the device's, so Spanish reads "6,7 s"
private fun secondsPerPage(ms: Long): String = formatDecimal(ms / 1000.0)

/** The navigator's strip at 16 dp, with a tick every 10 pages and their numbers under it. */
@Composable
private fun WideStrip(strip: UpscaleStripState) {
    val summary = upscaleStripSummary(strip)
    val tickColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { contentDescription = summary },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                // Room for the failure dots under the rail.
                .height(WIDE_STRIP_HEIGHT + 8.dp),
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
        PageScale(strip.total)
    }
}

/**
 * "1 10 20 30 40" under the strip (mockup 09): the first page, every tenth and the last, each
 * centred on its place along the strip and kept inside it. Decorative for TalkBack, which hears
 * the strip's summary.
 */
@Composable
private fun PageScale(total: Int) {
    if (total <= 1) return
    val marks = remember(total) {
        buildList {
            add(1)
            var page = TICK_EVERY_PAGES
            while (page < total) {
                // Leave out a tick too close to the last page: their numbers would touch.
                if (total - page >= TICK_EVERY_PAGES / 2) add(page)
                page += TICK_EVERY_PAGES
            }
            add(total)
        }
    }
    Layout(
        content = {
            marks.forEach { page ->
                Text(
                    text = page.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {},
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val width = constraints.maxWidth
        val height = placeables.maxOfOrNull { it.height } ?: 0
        layout(width, height) {
            placeables.forEachIndexed { i, placeable ->
                val page = marks[i]
                val along = if (page <= 1) 0f else page.toFloat() / total
                val maxX = (width - placeable.width).coerceAtLeast(0)
                val x = (width * along - placeable.width / 2f).toInt().coerceIn(0, maxX)
                // Mirrored in RTL like the strip.
                placeable.placeRelative(x, 0)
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
            // Batch L: the error chip is filled only while there are errors ("Error 0" stays plain)
            val highlighted = state == PageState.FAILED && c.failed > 0
            CountChip(state, label, selected = filter == chipFilter, highlighted = highlighted) {
                onFilter(chipFilter)
            }
        }
    }
}

@Composable
private fun CountChip(
    state: PageState,
    label: String,
    selected: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    // Batch K (mockup 09): the error chip is tonal error even when not selected, so the failures
    // stand out; the legend leads with dots (done, error) and a dash (queued)
    val colors = if (highlighted) {
        FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            labelColor = MaterialTheme.colorScheme.onErrorContainer,
        )
    } else {
        FilterChipDefaults.filterChipColors()
    }
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { ChipSwatch(state) },
        colors = colors,
        modifier = Modifier.heightIn(min = 48.dp),
    )
}

/** Batch K: the legend chips' marks, a dot for done and error, a dash for queued. */
@Composable
private fun ChipSwatch(state: PageState) {
    val colors = upscaleStateColors()
    when (state) {
        PageState.DONE, PageState.FAILED -> Canvas(modifier = Modifier.size(12.dp)) {
            drawCircle(if (state == PageState.DONE) colors.done else colors.failed, radius = 4.dp.toPx())
        }
        PageState.QUEUED -> Canvas(modifier = Modifier.size(width = 12.dp, height = 12.dp)) {
            drawRect(
                colors.queued,
                topLeft = Offset(1.dp.toPx(), size.height / 2f - 1.dp.toPx()),
                size = Size(size.width - 2.dp.toPx(), 2.dp.toPx()),
            )
        }
        else -> UpscaleStateSwatch(state)
    }
}

@Composable
private fun PageRow(row: UpscalePageRow, onRetry: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_MIN_HEIGHT)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // F-09: a page that needs attention leads with an icon (mockup 09); the rest keep the
        // strip's shape, which is the legend.
        when (row.state) {
            PageState.FAILED -> RowIcon(Icons.Filled.Error, MaterialTheme.colorScheme.error)
            PageState.SKIPPED -> RowIcon(Icons.Outlined.Block, MaterialTheme.colorScheme.onSurfaceVariant)
            else -> UpscaleStateSwatch(row.state)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) {},
        ) {
            Text(
                text = if (row.variant.isNotEmpty()) {
                    stringResource(MKMR.strings.upscaling_page_number_variant, row.index + 1, row.variant)
                } else {
                    stringResource(MKMR.strings.upscaling_page_number, row.index + 1)
                },
                style = MaterialTheme.typography.bodyLarge,
            )
            val (detail, _) = pageDetail(row)
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            val formatted = formatDecimal(scale.toDouble(), digits = 2)
            stringResource(MKMR.strings.upscale_progress_effective_scale, formatted) to false
        } else {
            stringResource(MKMR.strings.upscaling_status_done) to false
        }
    }
}

// --- History -------------------------------------------------------------------------------

/**
 * Mockup 10: rows grouped by day ("Today", "Yesterday"), each with its state icon, "12 of 16 ·
 * 51 s · When downloading" and the time or "Retry"; then "Summary" and how long rows are kept.
 * A row opens its details. "Retry" runs the failed pages again: in the reader for the chapter on
 * screen, elsewhere by opening the chapter.
 */
@Composable
private fun HistoryTab(inReader: Boolean, onRetryFailed: (() -> Unit)?) {
    val repository = remember { Injekt.get<UpscaleHistoryRepository>() }
    val store = remember { Injekt.get<UpscaleProgressStore>() }
    val flow = remember(repository) { repository.subscribeRecent(UpscaleHistoryConfig.MAX_ENTRIES) }
    val entries by flow.collectAsState(null)
    val list = entries ?: return
    if (list.isEmpty()) {
        Column {
            EmptyText(stringResource(MKMR.strings.upscale_history_empty))
            RetentionLine()
        }
        return
    }
    val context = LocalContext.current
    val days = remember(list) { groupHistoryByDay(list, System.currentTimeMillis(), ZoneId.systemDefault()) }
    // Batch G: the summary adds up the rows the list shows
    val summaries = remember(days) { historySummaries(days.flatMap { it.entries }) }
    var details by remember { mutableStateOf<UpscaleHistoryEntry?>(null) }

    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
        days.forEach { day ->
            item(key = "day-${day.date}") {
                SectionHeading(
                    when (day.daysAgo) {
                        0L -> stringResource(MKMR.strings.activity_today)
                        1L -> stringResource(MKMR.strings.activity_yesterday)
                        else -> remember(day.date) {
                            DateUtils.formatDateTime(
                                context,
                                day.entries.first().let { it.finishedAt ?: it.startedAt },
                                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or
                                    DateUtils.FORMAT_ABBREV_ALL,
                            )
                        }
                    },
                )
            }
            items(day.entries, key = { it.id }) { entry ->
                val retry: (() -> Unit)? = when {
                    !historyRowKind(entry).canRetry() -> null
                    inReader -> onRetryFailed.takeIf { store.snapshot.value.activeChapterId == entry.chapterId }
                    else -> (
                        {
                            context.startActivity(ReaderActivity.newIntent(context, entry.mangaId, entry.chapterId))
                        }
                        )
                }
                HistoryRow(entry, onRetry = retry, onOpen = { details = entry })
            }
        }
        if (summaries.isNotEmpty()) {
            item(key = "summary") {
                HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
                SectionHeading(stringResource(MKMR.strings.upscale_history_summary))
                summaries.forEach { summary ->
                    val remote = summary.mode == EnhancementMode.REMOTE
                    SummaryRow(
                        title = pluralStringResource(
                            if (remote) {
                                MKMR.plurals.upscale_history_summary_pages_server
                            } else {
                                MKMR.plurals.upscale_history_summary_pages_device
                            },
                            summary.pages,
                            summary.pages,
                        ),
                        detail = summary.avgMsPerPage?.let {
                            stringResource(MKMR.strings.upscale_history_summary_average, secondsPerPage(it))
                        },
                    )
                }
            }
        }
        item(key = "retention") { RetentionLine() }
    }

    details?.let { entry ->
        HistoryDetailsDialog(entry, onDismissRequest = { details = null })
    }
}

@Composable
private fun HistoryRow(entry: UpscaleHistoryEntry, onRetry: (() -> Unit)?, onOpen: () -> Unit) {
    val context = LocalContext.current
    val kind = historyRowKind(entry)
    val counts = entry.counts
    val line = buildList {
        add(stringResource(MKMR.strings.upscale_history_count, counts.done, counts.total))
        when (kind) {
            HistoryRowKind.OFFLINE -> add(stringResource(MKMR.strings.upscale_indicator_offline_title))
            HistoryRowKind.FAILED -> {
                add(stringResource(MKMR.strings.upscale_indicator_with_errors, counts.failed))
                if (counts.skipped > 0) {
                    add(pluralStringResource(MKMR.plurals.upscale_history_skipped, counts.skipped, counts.skipped))
                }
            }
            HistoryRowKind.IN_PROGRESS -> add(stringResource(MKMR.strings.upscale_history_in_progress))
            HistoryRowKind.DONE, HistoryRowKind.PARTIAL -> {
                if (entry.durationMs > 0) add(durationText(entry.durationMs))
                add(
                    stringResource(
                        if (entry.origin == UpscaleHistoryOrigin.DOWNLOAD) {
                            MKMR.strings.upscale_history_at_download
                        } else {
                            MKMR.strings.upscale_history_in_reader
                        },
                    ),
                )
            }
        }
    }.joinToString(" · ")
    val time = remember(entry.finishedAt, entry.startedAt) {
        DateUtils.formatDateTime(context, entry.finishedAt ?: entry.startedAt, DateUtils.FORMAT_SHOW_TIME)
    }
    val openLabel = stringResource(MKMR.strings.upscale_history_show_details)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = openLabel, onClick = onOpen)
            .heightIn(min = ROW_MIN_HEIGHT)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when (kind) {
            HistoryRowKind.DONE -> RowIcon(Icons.Filled.CheckCircle, MaterialTheme.mikoColors.success)
            HistoryRowKind.FAILED -> RowIcon(Icons.Filled.Error, MaterialTheme.colorScheme.error)
            HistoryRowKind.OFFLINE -> RowIcon(Icons.Outlined.CloudOff, MaterialTheme.colorScheme.error)
            HistoryRowKind.IN_PROGRESS -> RowIcon(Icons.Outlined.Sync, MaterialTheme.colorScheme.primary)
            HistoryRowKind.PARTIAL -> RowIcon(Icons.Outlined.Pending, MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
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
            HistoryBar(entry, kind)
        }
        if (onRetry != null) {
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(MKMR.strings.upscale_progress_retry))
            }
        } else {
            Text(
                text = time,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The pages done over the chapter, in the state's colour; a failed row's bar is in `error`. */
@Composable
private fun HistoryBar(entry: UpscaleHistoryEntry, kind: HistoryRowKind) {
    val total = entry.counts.total
    if (total <= 0) return
    val color = when (kind) {
        HistoryRowKind.DONE -> MaterialTheme.mikoColors.success
        HistoryRowKind.FAILED, HistoryRowKind.OFFLINE -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    LinearProgressIndicator(
        progress = { entry.counts.done.toFloat() / total },
        color = color,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        drawStopIndicator = {},
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .height(3.dp),
    )
}

/** A history row's details: what did the work, what was left, the last error and the traffic. */
@Composable
private fun HistoryDetailsDialog(entry: UpscaleHistoryEntry, onDismissRequest: () -> Unit) {
    val counts = entry.counts
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(MKMR.strings.upscale_progress_chapter, entry.mangaTitle, entry.chapterName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = listOfNotNull(
                        stringResource(MKMR.strings.upscale_history_count, counts.done, counts.total),
                        durationText(entry.durationMs).takeIf { entry.durationMs > 0 },
                        stringResource(
                            if (entry.mode == EnhancementMode.REMOTE) {
                                MKMR.strings.upscale_history_on_server
                            } else {
                                MKMR.strings.upscale_history_on_device
                            },
                        ),
                    ).joinToString(" · "),
                )
                entry.model?.let { Text(stringResource(MKMR.strings.upscale_history_model, it)) }
                if (counts.failed > 0) {
                    Text(
                        text = stringResource(MKMR.strings.upscale_indicator_with_errors, counts.failed),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (counts.skipped > 0) Text(stringResource(MKMR.strings.upscale_indicator_skipped, counts.skipped))
                entry.lastError?.let { error ->
                    val cause = remember(error) { FailCause.entries.firstOrNull { it.name == error } }
                    val reason = if (cause != null) causeText(cause) else error
                    Text(
                        text = stringResource(MKMR.strings.upscale_history_last_error, reason),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                // Real traffic of a server session (F-34); older rows and on-device ones have none.
                if (counts.bytesSent > 0L || counts.bytesReceived > 0L) {
                    val context = LocalContext.current
                    Text(
                        stringResource(
                            MKMR.strings.upscale_history_traffic,
                            formatFileSize(counts.bytesSent),
                            formatFileSize(counts.bytesReceived),
                        ),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(MR.strings.action_close))
            }
        },
    )
}

@Composable
private fun SummaryRow(title: String, detail: String?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_MIN_HEIGHT)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(Icons.Outlined.Insights, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** "The last 100 chapters are kept for 30 days." */
@Composable
private fun RetentionLine() {
    Text(
        text = stringResource(
            MKMR.strings.upscale_history_retention,
            UpscaleHistoryConfig.MAX_ENTRIES.toInt(),
            TimeUnit.MILLISECONDS.toDays(UpscaleHistoryConfig.MAX_AGE_MILLIS).toInt(),
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

@Composable
private fun RowIcon(icon: ImageVector, tint: Color) {
    // Decorative: the row's text says the state.
    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
}

/** "Needs attention", "Today", "Summary": a heading in the primary colour (mockups 09, 10). */
@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
            .semantics { heading() },
    )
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
