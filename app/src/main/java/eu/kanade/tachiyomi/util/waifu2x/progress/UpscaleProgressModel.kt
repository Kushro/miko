package eu.kanade.tachiyomi.util.waifu2x.progress

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf

// MIKO --> R2.1: the one model every image-enhancement surface reads (see docs/features/reader)

/** Where one page of a chapter stands. Skipped pages are never counted as done. */
enum class PageState { NONE, QUEUED, WORKING, DONE, SKIPPED, FAILED }

/** Why a page could not be enhanced. The first three describe the server, not the page. */
enum class FailCause {
    NOT_CONFIGURED,
    CONNECTION_REFUSED,
    TIMEOUT,
    SERVER_ERROR,
    WRONG_SERVICE,
    DECODE,
    ;

    /** True when the failure says the server can't be reached at all. */
    val isServerUnreachable: Boolean get() = this == CONNECTION_REFUSED || this == TIMEOUT
}

enum class SkipReason { TOO_LARGE, ALREADY_SHARP, UNSUPPORTED_FORMAT }

/** Who opened the entry: the reader evicts its own entries; downloads (R2.5) will add theirs. */
enum class UpscaleOrigin { READER, DOWNLOAD }

/** Who paused the work: the user (R2.4 sheet) or the input-blocking protection (R2.8). */
enum class PauseReason { USER, INPUT_PROTECTION }

/** The result of enhancing one page, built where the work happens (decoder, batch worker, holder). */
sealed interface UpscaleResult {
    data class Done(val cacheHit: Boolean = false) : UpscaleResult
    data class Skipped(val reason: SkipReason) : UpscaleResult
    data class Failed(val cause: FailCause, val detail: String? = null) : UpscaleResult
}

/** The one server the remote mode talks to. Local mode stays [Ok]. */
sealed interface ServerState {
    data object Ok : ServerState
    data object NotConfigured : ServerState
    data class Offline(val host: String, val cause: FailCause) : ServerState
}

/**
 * How work is paced, which sets the "no progress" threshold: batch strategies send [batchSize]
 * pages per request and page holders wait up to [holderTimeoutMs] for the queue's result.
 */
data class UpscalePacing(val batchSize: Int, val holderTimeoutMs: Long) {
    companion object {
        val SINGLE = UpscalePacing(batchSize = 1, holderTimeoutMs = 45_000L)
        val BATCH = UpscalePacing(batchSize = 4, holderTimeoutMs = 120_000L)
    }
}

/**
 * One chapter's progress. [pages] has one slot per page of the chapter, so the total never moves
 * while the chapter is open (C2-03).
 *
 * Hooks for later items: the strip (R2.2) reads [pages] and [failures]; the progress sheet and
 * its history (R2.4) read the whole entry plus [mangaTitle]/[chapterName], and write a history
 * row before [UpscaleProgressStore.onChapterClosed] evicts it; download-time enhancement (R2.5)
 * opens entries with [UpscaleOrigin.DOWNLOAD]; pause (R2.4/R2.8) sets [paused].
 */
@Immutable
data class ChapterUpscaleProgress(
    val chapterId: Long,
    val mangaId: Long,
    val mangaTitle: String,
    val chapterName: String,
    val origin: UpscaleOrigin,
    /** `EnhancementMode` the entry was opened with. */
    val mode: Int,
    val pages: ImmutableList<PageState>,
    /** Cache-key suffix of each page (split halves), aligned with [pages]. */
    val variants: ImmutableList<String>,
    val failures: ImmutableMap<Int, UpscaleResult.Failed> = persistentMapOf(),
    val skips: ImmutableMap<Int, SkipReason> = persistentMapOf(),
    /** When each page in [PageState.WORKING] started, on the monotonic clock. */
    val startedAt: ImmutableMap<Int, Long> = persistentMapOf(),
    /** Moving average of the time one page takes, for the time left and the stall threshold. */
    val msPerPage: Long? = null,
    val lastDoneAt: Long? = null,
    /** Last event of any kind, on the monotonic clock (`elapsedRealtime`). */
    val lastEventAt: Long,
    val configHash: String,
    val pacing: UpscalePacing = UpscalePacing.SINGLE,
    val paused: PauseReason? = null,
    /** Set by the store's timer when work is pending and nothing happened for the threshold. */
    val stalled: Boolean = false,
    /**
     * R2.4: scale a page really got when the device's texture limit shrank the result (C2-23),
     * e.g. 1.02 for a "2×" run. Only limited pages have an entry.
     */
    val limitedScales: ImmutableMap<Int, Float> = persistentMapOf(),
    /**
     * Page the reader shows. Pages from here on that have no state are still owed by the queue;
     * pages behind it are not (the queue drops work the reader left behind).
     */
    val focusPage: Int = 0,
    /** F-34: bytes the remote requests of this entry sent and received ([UpscaleEvents.traffic]). */
    val bytesSent: Long = 0L,
    val bytesReceived: Long = 0L,
) {
    val total: Int get() = pages.size
    fun count(state: PageState): Int = pages.count { it == state }
    val hasActiveWork: Boolean get() = pages.any { it == PageState.QUEUED || it == PageState.WORKING }

    /**
     * Pages from [focusPage] on with no state: the reader's queue owes them, even while nothing is
     * queued (their download is still running, or nothing re-queued them). Downloads have no
     * reading position and queue every page themselves.
     */
    val hasPendingAhead: Boolean
        get() = origin == UpscaleOrigin.READER &&
            (focusPage.coerceAtLeast(0) until pages.size).any { pages[it] == PageState.NONE }

    /**
     * Work is due: something queued or running, or pages ahead still waiting for it. Only the
     * first can stall (see [UpscaleProgressReducer.checkStalled]): pages ahead with no state are
     * not loaded yet, and the reader queues them as they load.
     */
    val awaitsWork: Boolean get() = hasActiveWork || hasPendingAhead

    /**
     * Pages behind the reading position that nothing ever asked for (no state): a chapter opened
     * at a saved page never queues the pages before it. They are not owed, so they don't keep the
     * chapter "in progress"; reading back into them makes them owed again ([focusPage] moves).
     */
    val notRequested: Int
        get() = if (origin != UpscaleOrigin.READER) {
            0
        } else {
            (0 until focusPage.coerceIn(0, pages.size)).count { pages[it] == PageState.NONE }
        }

    /** See [notRequested]. */
    fun isNotRequested(page: Int): Boolean =
        origin == UpscaleOrigin.READER && page < focusPage && pages.getOrNull(page) == PageState.NONE
}

/** Everything the store knows, emitted as one value so projections stay consistent. */
@Immutable
data class UpscaleProgressSnapshot(
    val chapters: ImmutableMap<Long, ChapterUpscaleProgress> = persistentMapOf(),
    val server: ServerState = ServerState.Ok,
    /** The chapter the reader shows now; the hub and the reader sheet follow it. */
    val activeChapterId: Long? = null,
)

/** One row of the per-page list (reader sheet today, progress sheet in R2.4). */
@Immutable
data class UpscalePageRow(
    val index: Int,
    val variant: String,
    val state: PageState,
    val failure: UpscaleResult.Failed?,
    val skip: SkipReason?,
    /** R2.4: set when the device's texture limit shrank this page's result. */
    val effectiveScale: Float? = null,
    /** No state and behind the reading position: never requested (see [ChapterUpscaleProgress.notRequested]). */
    val notRequested: Boolean = false,
)

/** Chapter summary for screens that show counts (hub, reader sheet header). */
@Immutable
data class UpscaleChapterSummary(
    val chapterId: Long,
    val total: Int,
    val done: Int,
    val skipped: Int,
    val failed: Int,
    val queued: Int,
    val working: Int,
    val lastFailure: UpscaleResult.Failed?,
)
// MIKO <--
