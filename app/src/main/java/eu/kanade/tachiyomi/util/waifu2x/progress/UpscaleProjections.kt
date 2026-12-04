package eu.kanade.tachiyomi.util.waifu2x.progress

import androidx.compose.runtime.Immutable
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

// MIKO --> R2.1 projections: each surface collects only its own small, deduplicated value.

/** What the reader's indicator says (table 2.4.1, columns "Compacto" and "Detallado"). */
@Immutable
sealed interface IndicatorState {
    data object Hidden : IndicatorState
    data object NotConfigured : IndicatorState
    /** MIKO batch K: [remote] says "waiting for the server" (mockups V10/V17). */
    data class Queued(val total: Int, val remote: Boolean = false) : IndicatorState

    /** [failed] > 0 is "enhancing with errors": the count stays, a badge adds the failures. */
    data class Processing(
        val done: Int,
        val total: Int,
        val failed: Int,
        val skipped: Int,
        /** Rounded to 10 s so the value doesn't change between two page events. */
        val etaMs: Long?,
        /**
         * Nothing queued or running: every loaded page is done and the rest waits for the reader
         * to load it. Shown calm ("waiting for the next pages"), with no time left.
         */
        val waiting: Boolean = false,
    ) : IndicatorState

    /** [notRequested]: pages behind where the reader started, never asked for (not a failure). */
    data class Done(val done: Int, val total: Int, val skipped: Int, val notRequested: Int = 0) : IndicatorState
    data class Error(val failed: Int, val total: Int, val cause: FailCause) : IndicatorState
    data class ServerOffline(val host: String) : IndicatorState
    data class Paused(val reason: PauseReason, val done: Int, val total: Int) : IndicatorState

    /** [lastEventAt] is on the monotonic clock; the UI shows the real time since then. */
    data class Stalled(val lastEventAt: Long, val done: Int, val total: Int) : IndicatorState
}

private const val ETA_STEP_MS = 10_000L

/** Pure: one chapter entry plus the server state to the indicator's state. */
fun ChapterUpscaleProgress?.toIndicatorState(server: ServerState): IndicatorState {
    val progress = this ?: return IndicatorState.Hidden
    if (progress.mode == EnhancementMode.NONE || progress.total == 0) return IndicatorState.Hidden
    if (progress.mode == EnhancementMode.REMOTE) {
        when (server) {
            ServerState.NotConfigured -> return IndicatorState.NotConfigured
            is ServerState.Offline -> return IndicatorState.ServerOffline(server.host)
            ServerState.Ok -> Unit
        }
    }

    val done = progress.count(PageState.DONE)
    val skipped = progress.count(PageState.SKIPPED)
    val failed = progress.count(PageState.FAILED)
    val total = progress.total

    progress.paused?.let { return IndicatorState.Paused(it, done, total) }
    // Pages behind the reading position that were never asked for are settled too: a chapter
    // opened at a saved page and read to the end used to stay "Working" forever.
    val notRequested = progress.notRequested
    val settled = done + skipped + failed + notRequested
    if (failed == 0 && settled == total) return IndicatorState.Done(done, total, skipped, notRequested)
    // No work left means nothing queued, running or still waiting for its download.
    val workLeft = settled < total
    if (failed > 0 && !workLeft) return IndicatorState.Error(failed, total, progress.dominantCause())
    if (progress.stalled) return IndicatorState.Stalled(progress.lastEventAt, done, total)
    val working = progress.count(PageState.WORKING)
    if (done + skipped + failed == 0 && working == 0) {
        return IndicatorState.Queued(total, remote = progress.mode == EnhancementMode.REMOTE)
    }

    // Nothing queued or running: the pages left are not loaded yet, so there is no time left to
    // tell and nothing is working.
    if (!progress.hasActiveWork) {
        return IndicatorState.Processing(done, total, failed, skipped, etaMs = null, waiting = true)
    }
    // Only the pages the queue still owes: pages behind the reader are never queued.
    val remaining = progress.owedPages()
    val eta = progress.msPerPage?.takeIf { remaining > 0 }?.let { perPage ->
        val raw = perPage * remaining
        ((raw + ETA_STEP_MS - 1) / ETA_STEP_MS) * ETA_STEP_MS
    }
    return IndicatorState.Processing(done, total, failed, skipped, eta)
}

/**
 * Pages still to do that the queue will get to: queued, running, or without a state. For the
 * reader, only from the reading position on (see [ChapterUpscaleProgress.focusPage]).
 */
internal fun ChapterUpscaleProgress.owedPages(): Int {
    val from = if (origin == UpscaleOrigin.READER) focusPage else 0
    return pages.withIndex().count { (index, state) ->
        state == PageState.QUEUED || state == PageState.WORKING || (state == PageState.NONE && index >= from)
    }
}

/** The cause most failed pages share; the latest page wins a tie. */
private fun ChapterUpscaleProgress.dominantCause(): FailCause {
    val pagesByCause = failures.entries.groupBy({ it.value.cause }, { it.key })
    return pagesByCause.entries
        .maxWithOrNull(compareBy<Map.Entry<FailCause, List<Int>>>({ it.value.size }, { it.value.max() }))
        ?.key
        ?: FailCause.SERVER_ERROR
}

fun ChapterUpscaleProgress.toSummary(): UpscaleChapterSummary = UpscaleChapterSummary(
    chapterId = chapterId,
    total = total,
    done = count(PageState.DONE),
    skipped = count(PageState.SKIPPED),
    failed = count(PageState.FAILED),
    queued = count(PageState.QUEUED),
    working = count(PageState.WORKING),
    lastFailure = failures.maxByOrNull { it.key }?.value,
)

fun ChapterUpscaleProgress.toRows(): ImmutableList<UpscalePageRow> =
    pages.mapIndexed { index, state ->
        UpscalePageRow(
            index = index,
            variant = variants.getOrElse(index) { "" },
            state = state,
            failure = failures[index],
            skip = skips[index],
            effectiveScale = limitedScales[index],
            notRequested = isNotRequested(index),
        )
    }.toImmutableList()

fun UpscaleProgressStore.indicator(chapterId: Long): Flow<IndicatorState> =
    snapshot.map { it.chapters[chapterId].toIndicatorState(it.server) }.distinctUntilChanged()

/** The indicator of the chapter the reader shows now. */
fun UpscaleProgressStore.activeIndicator(): Flow<IndicatorState> =
    snapshot.map { s -> s.activeChapterId?.let { s.chapters[it] }.toIndicatorState(s.server) }.distinctUntilChanged()

/** Batch K: the name of the chapter the reader shows now (the detailed indicator's "Cap. 333"). */
fun UpscaleProgressStore.activeChapterName(): Flow<String?> =
    snapshot.map { s -> s.activeChapterId?.let { s.chapters[it] }?.chapterName }.distinctUntilChanged()

/**
 * Batch K (mockup V18): "Chapter 333", "Ch. 333", "Capítulo 333" → "333", so the indicator can say
 * "Cap. 333"; null when the name does not start with a chapter word and a number.
 */
fun shortChapterNumber(chapterName: String): String? =
    CHAPTER_PREFIX.find(chapterName.trim())?.groupValues?.get(1)

private val CHAPTER_PREFIX = Regex(
    """^(?:chapter|ch\.?|cap(?:[íi]tulo)?\.?|episode|ep\.?)\s*(\d+(?:[.,]\d+)?)""",
    RegexOption.IGNORE_CASE,
)

fun UpscaleProgressStore.activeSummary(): Flow<UpscaleChapterSummary?> =
    snapshot.map { s -> s.activeChapterId?.let { s.chapters[it] }?.toSummary() }.distinctUntilChanged()

/** Per-page rows of the active chapter; the strip (R2.2) and the sheet (R2.4) build on this. */
fun UpscaleProgressStore.activeRows(): Flow<ImmutableList<UpscalePageRow>> =
    snapshot.map { s -> s.activeChapterId?.let { s.chapters[it] }?.toRows() ?: persistentListOf() }.distinctUntilChanged()

/** Page states of one chapter, for the page-slider notch. */
fun UpscaleProgressStore.pageStates(chapterId: Long): Flow<ImmutableList<PageState>?> =
    snapshot.map { it.chapters[chapterId]?.pages }.distinctUntilChanged()
// MIKO <--
