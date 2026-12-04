package tachiyomi.domain.upscale.model

import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

/**
 * MIKO — R2.4: one chapter's image-enhancement session, as stored in `upscale_history`.
 *
 * Times are wall-clock milliseconds. [finishedAt] is null while the session is still open; rows
 * left open by a process that died are closed at the next start with their last saved counts
 * ([UpscaleHistoryRepository.closeAbandoned]). No foreign keys: a row outlives its chapter.
 */
data class UpscaleHistoryEntry(
    val id: Long,
    val chapterId: Long,
    val mangaId: Long,
    val mangaTitle: String,
    val chapterName: String,
    /** [UpscaleHistoryOrigin.READER] or [UpscaleHistoryOrigin.DOWNLOAD]. */
    val origin: Int,
    /** The enhancement mode: 2 on the device, 3 on a server. */
    val mode: Int,
    /** What did the work: the local model's name, or the server's address. */
    val model: String?,
    val counts: UpscaleHistoryCounts,
    /**
     * Time pages were queued or being enhanced, summed over the session and the sessions it
     * continues. The idle time between them (reading, waiting for a download, the reader closed
     * before a continued row) is not in it.
     */
    val activeMs: Long,
    val startedAt: Long,
    val updatedAt: Long,
    val finishedAt: Long?,
    val lastError: String?,
) {
    /**
     * How long the enhancement worked. It used to be the wall time from the first page to the
     * end, so a row continued after 20 minutes of reading counted those 20 minutes as work.
     */
    val durationMs: Long get() = activeMs.coerceAtLeast(0L)
}

/** The page counters of one session. Skipped pages are never counted as done. */
data class UpscaleHistoryCounts(
    val total: Int,
    val done: Int,
    val failed: Int,
    val skipped: Int,
    val bytesSent: Long = 0L,
    val bytesReceived: Long = 0L,
)

/** A session about to be inserted. */
data class NewUpscaleHistory(
    val chapterId: Long,
    val mangaId: Long,
    val mangaTitle: String,
    val chapterName: String,
    val origin: Int,
    val mode: Int,
    val model: String?,
    val counts: UpscaleHistoryCounts,
    val startedAt: Long,
)

object UpscaleHistoryOrigin {
    const val READER = 0
    const val DOWNLOAD = 1
}

/** MIKO — retention and write pacing of `upscale_history`. Constants on purpose: no setting in v1. */
object UpscaleHistoryConfig {
    const val MAX_ENTRIES = 100L
    val MAX_AGE_MILLIS = 30.days.inWholeMilliseconds

    /** Reopening the same chapter with the same settings within this window continues its row. */
    val REUSE_WINDOW_MILLIS = 30.minutes.inWholeMilliseconds

    /** Count updates are grouped: at most one write per session in this interval. */
    const val FLUSH_INTERVAL_MILLIS = 2_000L
}

/**
 * Pure: whether a new session of [chapterId] should continue [previous] instead of inserting a
 * row. Same chapter, origin, mode and model, and [previous] ended less than
 * [UpscaleHistoryConfig.REUSE_WINDOW_MILLIS] before [now] (an open row is always continued).
 */
fun shouldContinueSession(
    previous: UpscaleHistoryEntry?,
    chapterId: Long,
    origin: Int,
    mode: Int,
    model: String?,
    now: Long,
): Boolean {
    if (previous == null) return false
    if (previous.chapterId != chapterId || previous.origin != origin) return false
    if (previous.mode != mode || previous.model != model) return false
    val endedAt = previous.finishedAt ?: return true
    return now - endedAt in 0..<UpscaleHistoryConfig.REUSE_WINDOW_MILLIS
}

/** Cut-off for [UpscaleHistoryRepository.prune]: rows started before this are deleted. */
fun upscaleHistoryMinStartedAt(now: Long): Long = now - UpscaleHistoryConfig.MAX_AGE_MILLIS

/**
 * Totals the "Image enhancement" screen shows. They come from the same rows the history lists,
 * so the two can never disagree (C2-15).
 */
data class UpscaleHistoryStats(
    val sessions: Int,
    val pagesDone: Int,
    val pagesFailed: Int,
    val pagesSkipped: Int,
    val pagesOnDevice: Int,
    val pagesOnServer: Int,
    val bytesSent: Long,
    val bytesReceived: Long,
    /** Average active time per finished page over finished sessions, or null with no data. */
    val avgMsPerPage: Long?,
) {
    companion object {
        val EMPTY = UpscaleHistoryStats(0, 0, 0, 0, 0, 0, 0L, 0L, null)

        fun from(entries: List<UpscaleHistoryEntry>): UpscaleHistoryStats {
            if (entries.isEmpty()) return EMPTY
            var timedMs = 0L
            var timedPages = 0
            entries.forEach { entry ->
                // A row with no active time recorded says nothing about the time per page.
                if (entry.finishedAt != null && entry.counts.done > 0 && entry.activeMs > 0) {
                    timedMs += entry.durationMs
                    timedPages += entry.counts.done
                }
            }
            return UpscaleHistoryStats(
                sessions = entries.size,
                pagesDone = entries.sumOf { it.counts.done },
                pagesFailed = entries.sumOf { it.counts.failed },
                pagesSkipped = entries.sumOf { it.counts.skipped },
                pagesOnDevice = entries.filter { it.mode == MODE_LOCAL }.sumOf { it.counts.done },
                pagesOnServer = entries.filter { it.mode == MODE_REMOTE }.sumOf { it.counts.done },
                bytesSent = entries.sumOf { it.counts.bytesSent },
                bytesReceived = entries.sumOf { it.counts.bytesReceived },
                avgMsPerPage = if (timedPages > 0) timedMs / timedPages else null,
            )
        }

        private const val MODE_LOCAL = 2
        private const val MODE_REMOTE = 3
    }
}
