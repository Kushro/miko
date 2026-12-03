package eu.kanade.tachiyomi.util.waifu2x.progress

import androidx.compose.runtime.Immutable
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

// MIKO --> R2.2: the strip projection (design 2.4.2). Contiguous pages that share a state are one
// run, so a 200-page chapter draws a handful of shapes, not 200.

/** Consecutive pages `[start, start + length)` in the same [state]. */
@Immutable
data class StripRun(val start: Int, val length: Int, val state: PageState)

/** How the rail itself looks, beside the runs on it. */
enum class StripRail {
    /** Runs drawn on the rail's own background. */
    ACTIVE,

    /** Remote mode without a server: dashed rail, no runs. */
    NOT_CONFIGURED,

    /** The server can't be reached: rail dimmed to 38 % with a crossed-out cloud at the end. */
    OFFLINE,
}

/** Page counts the strip's legend chips and its spoken summary use. */
@Immutable
data class StripCounts(
    val done: Int,
    /** Queued plus in progress: the "Queued" chip. */
    val queued: Int,
    val working: Int,
    val failed: Int,
    val skipped: Int,
)

@Immutable
data class UpscaleStripState(
    val total: Int,
    val runs: ImmutableList<StripRun>,
    val rail: StripRail,
    val counts: StripCounts,
)

/** Pure: page states to runs. Empty input, empty output. */
fun buildStripRuns(pages: List<PageState>): ImmutableList<StripRun> {
    if (pages.isEmpty()) return persistentListOf()
    val runs = ArrayList<StripRun>()
    var start = 0
    for (i in 1..pages.size) {
        if (i == pages.size || pages[i] != pages[start]) {
            runs += StripRun(start, i - start, pages[start])
            start = i
        }
    }
    return runs.toImmutableList()
}

fun stripCounts(pages: List<PageState>): StripCounts {
    var done = 0
    var queued = 0
    var working = 0
    var failed = 0
    var skipped = 0
    pages.forEach {
        when (it) {
            PageState.DONE -> done++
            PageState.QUEUED -> queued++
            PageState.WORKING -> working++
            PageState.FAILED -> failed++
            PageState.SKIPPED -> skipped++
            PageState.NONE -> Unit
        }
    }
    return StripCounts(done = done, queued = queued + working, working = working, failed = failed, skipped = skipped)
}

/** Pure: one chapter entry plus the server state to what the strip draws; null hides it. */
fun ChapterUpscaleProgress?.toStripState(server: ServerState): UpscaleStripState? {
    val progress = this ?: return null
    if (progress.mode == EnhancementMode.NONE || progress.total == 0) return null
    val rail = when {
        progress.mode != EnhancementMode.REMOTE -> StripRail.ACTIVE
        server == ServerState.NotConfigured -> StripRail.NOT_CONFIGURED
        server is ServerState.Offline -> StripRail.OFFLINE
        else -> StripRail.ACTIVE
    }
    return UpscaleStripState(
        total = progress.total,
        runs = if (rail == StripRail.NOT_CONFIGURED) persistentListOf() else buildStripRuns(progress.pages),
        rail = rail,
        counts = stripCounts(progress.pages),
    )
}

/** R2.4: which pages the progress sheet lists; the count chips switch between them. */
enum class PageFilter {
    /** The default: failed and skipped pages, the ones a reader may want to act on. */
    NEEDS_ATTENTION,
    DONE,

    /** Queued and in progress. */
    QUEUED,
    FAILED,
    SKIPPED,
}

fun PageFilter.matches(state: PageState): Boolean = when (this) {
    PageFilter.NEEDS_ATTENTION -> state == PageState.FAILED || state == PageState.SKIPPED
    PageFilter.DONE -> state == PageState.DONE
    PageFilter.QUEUED -> state == PageState.QUEUED || state == PageState.WORKING
    PageFilter.FAILED -> state == PageState.FAILED
    PageFilter.SKIPPED -> state == PageState.SKIPPED
}

fun filterPageRows(rows: List<UpscalePageRow>, filter: PageFilter): ImmutableList<UpscalePageRow> =
    rows.filter { filter.matches(it.state) }.toImmutableList()

/** The strip of the chapter the reader shows now. */
fun UpscaleProgressStore.activeStrip(): Flow<UpscaleStripState?> =
    snapshot.map { s -> s.activeChapterId?.let { s.chapters[it] }.toStripState(s.server) }.distinctUntilChanged()

/** Whole active entry, for the progress sheet. */
fun UpscaleProgressStore.activeChapter(): Flow<ChapterUpscaleProgress?> =
    snapshot.map { s -> s.activeChapterId?.let { s.chapters[it] } }.distinctUntilChanged()
// MIKO <--
