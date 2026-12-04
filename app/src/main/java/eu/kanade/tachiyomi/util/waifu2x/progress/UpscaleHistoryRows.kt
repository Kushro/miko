package eu.kanade.tachiyomi.util.waifu2x.progress

import tachiyomi.domain.upscale.model.UpscaleHistoryEntry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

// MIKO --> F-10: what the "History" tab of "Enhancement progress" shows per row and per day
// (mockup 10). Pure, so the rules are unit-tested; the sheet only turns them into words.

/** The state a history row leads with: an icon and, for the last two, "Retry". */
enum class HistoryRowKind {
    /** Still open: the chapter is being enhanced now. */
    IN_PROGRESS,

    /** Every page was enhanced or skipped. */
    DONE,

    /** Ended with pages left and no failure: the reader was closed before the end. */
    PARTIAL,

    /** Ended with failed pages. */
    FAILED,

    /** Nothing was enhanced because the server could not be reached. */
    OFFLINE,
}

private val OFFLINE_CAUSES = setOf(
    FailCause.CONNECTION_REFUSED.name,
    FailCause.TIMEOUT.name,
    FailCause.NOT_CONFIGURED.name,
)

fun historyRowKind(entry: UpscaleHistoryEntry): HistoryRowKind {
    val counts = entry.counts
    val complete = counts.total > 0 && counts.done + counts.skipped >= counts.total
    return when {
        // Batch K: every page handled is done, even while the session is still open
        // ("20 de 20 · En curso" with a red bar before)
        complete && counts.failed == 0 -> HistoryRowKind.DONE
        entry.finishedAt == null -> HistoryRowKind.IN_PROGRESS
        // Batch K (mockup 10): pages that failed because the server could not be reached say so,
        // even after a few pages were done ("1 de 19 · 10 con error" before)
        entry.lastError in OFFLINE_CAUSES && (counts.failed > 0 || counts.done == 0) -> HistoryRowKind.OFFLINE
        counts.failed > 0 -> HistoryRowKind.FAILED
        complete -> HistoryRowKind.DONE
        else -> HistoryRowKind.PARTIAL
    }
}

/** "Retry" is offered on rows that ended with failures or without a server. */
fun HistoryRowKind.canRetry(): Boolean = this == HistoryRowKind.FAILED || this == HistoryRowKind.OFFLINE

/**
 * A day of the history. [daysAgo] is 0 for today and 1 for yesterday ("Today", "Yesterday");
 * older days are named by [date].
 */
data class HistoryDay(val date: LocalDate, val daysAgo: Long, val entries: List<UpscaleHistoryEntry>)

/**
 * Groups [entries] (newest first, as the repository returns them) by the local day they ended,
 * or started while still open, keeping their order. Batch F (mockup 10): one row per chapter and
 * origin in a day, its newest session; a chapter read in four sittings used to fill four rows.
 */
fun groupHistoryByDay(entries: List<UpscaleHistoryEntry>, now: Long, zone: ZoneId): List<HistoryDay> {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return entries
        .groupBy { Instant.ofEpochMilli(it.finishedAt ?: it.startedAt).atZone(zone).toLocalDate() }
        .map { (date, dayEntries) ->
            HistoryDay(
                date = date,
                daysAgo = ChronoUnit.DAYS.between(date, today),
                entries = dayEntries.distinctBy { it.chapterId to it.origin },
            )
        }
}

/**
 * Batch G: the rows the History list shows (one per chapter and origin a day), so the summary and
 * the hub's counts add up the same rows instead of every session (54 pages over 28 shown).
 */
fun visibleHistoryRows(entries: List<UpscaleHistoryEntry>, now: Long, zone: ZoneId): List<UpscaleHistoryEntry> =
    groupHistoryByDay(entries, now, zone).flatMap { it.entries }

/** One "Summary" line: pages enhanced in one mode and the average time per page, when known. */
data class HistoryModeSummary(val mode: Int, val pages: Int, val avgMsPerPage: Long?)

/**
 * Per mode (device, server), the pages enhanced and the average active time per page over the
 * finished sessions that recorded time, the same rule as the screen's statistics
 * ([tachiyomi.domain.upscale.model.UpscaleHistoryStats]). Modes with no page are left out.
 */
fun historySummaries(entries: List<UpscaleHistoryEntry>): List<HistoryModeSummary> =
    entries.groupBy { it.mode }
        .map { (mode, modeEntries) ->
            val timed = modeEntries.filter { it.finishedAt != null && it.counts.done > 0 && it.activeMs > 0 }
            val timedPages = timed.sumOf { it.counts.done }
            HistoryModeSummary(
                mode = mode,
                pages = modeEntries.sumOf { it.counts.done },
                avgMsPerPage = if (timedPages > 0) timed.sumOf { it.durationMs } / timedPages else null,
            )
        }
        .filter { it.pages > 0 }
        .sortedByDescending { it.pages }
// MIKO <--
