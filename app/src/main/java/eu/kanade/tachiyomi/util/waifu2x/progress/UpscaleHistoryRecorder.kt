package eu.kanade.tachiyomi.util.waifu2x.progress

import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.UpscaleModels
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.upscale.model.NewUpscaleHistory
import tachiyomi.domain.upscale.model.UpscaleHistoryConfig
import tachiyomi.domain.upscale.model.UpscaleHistoryCounts
import tachiyomi.domain.upscale.model.UpscaleHistoryOrigin
import tachiyomi.domain.upscale.model.shouldContinueSession
import tachiyomi.domain.upscale.model.upscaleHistoryMinStartedAt
import tachiyomi.domain.upscale.repository.UpscaleHistoryRepository

// MIKO --> R2.4: writes `upscale_history` from the progress store (design 2.4.4, "Cuándo se escribe")

/** What makes two sessions of one chapter "the same configuration". */
data class HistorySessionKey(val origin: UpscaleOrigin, val mode: Int, val configHash: String)

fun ChapterUpscaleProgress.historyKey(): HistorySessionKey = HistorySessionKey(origin, mode, configHash)

fun ChapterUpscaleProgress.historyCounts(): UpscaleHistoryCounts = UpscaleHistoryCounts(
    total = total,
    done = count(PageState.DONE),
    failed = count(PageState.FAILED),
    skipped = count(PageState.SKIPPED),
    // F-34: real traffic of the remote requests
    bytesSent = bytesSent,
    bytesReceived = bytesReceived,
)

/** F-34: a continued row keeps the traffic it had and adds the new entry's on top. */
fun UpscaleHistoryCounts.plusTraffic(sent: Long, received: Long): UpscaleHistoryCounts =
    if (sent == 0L && received == 0L) {
        this
    } else {
        copy(bytesSent = bytesSent + sent, bytesReceived = bytesReceived + received)
    }

/**
 * A session starts with the first page event: something queued, running or failed. A chapter the
 * cache already holds whole never queues anything, so opening it again writes no row.
 */
fun ChapterUpscaleProgress.hasWorkEvidence(): Boolean =
    pages.any { it == PageState.QUEUED || it == PageState.WORKING || it == PageState.FAILED }

/** The cause of the latest failure, stored by name so the history can say it in any language. */
fun ChapterUpscaleProgress.historyError(): String? = failures.maxByOrNull { it.key }?.value?.cause?.name

/** Counts are written at most once per [UpscaleHistoryConfig.FLUSH_INTERVAL_MILLIS], and only when they moved. */
fun shouldFlushHistory(
    written: UpscaleHistoryCounts?,
    current: UpscaleHistoryCounts,
    writtenAt: Long,
    now: Long,
): Boolean =
    written != current && now - writtenAt >= UpscaleHistoryConfig.FLUSH_INTERVAL_MILLIS

/**
 * When the session's work last moved: [now] when a page settled (done, failed or skipped) or
 * lost its result since [previous], otherwise the earlier [settledAt]. A session ends at this
 * time, not when the reader closes: a chapter enhanced in 2 minutes and read for 20 used to be
 * stored as 20 minutes of work, which inflated the hub's time per page.
 */
fun historySettledAt(previous: UpscaleHistoryCounts, current: UpscaleHistoryCounts, settledAt: Long, now: Long): Long =
    if (current.done != previous.done || current.failed != previous.failed || current.skipped != previous.skipped) {
        now
    } else {
        settledAt
    }

/**
 * The active time of one history session: spans while the entry had pages queued or being
 * enhanced ([ChapterUpscaleProgress.hasActiveWork]). [closedMs] holds the finished spans (and
 * what a continued row already had); [since] is when the open span started, if one is open.
 * Reading, waiting for downloads and the gap before a row is continued are not in it: a row
 * continued after 20 minutes used to store those 20 minutes as work (26 s per page in the hub).
 */
data class HistoryActiveTime(val closedMs: Long = 0L, val since: Long? = null) {
    /** The entry has active work ([active]) at [now]: opens or closes the span. */
    fun advance(active: Boolean, now: Long): HistoryActiveTime = when {
        active && since == null -> copy(since = now)
        !active && since != null -> HistoryActiveTime(closedMs + (now - since).coerceAtLeast(0L), null)
        else -> this
    }

    /** The total so far, with the open span counted up to [now]: what a flush saves. */
    fun totalAt(now: Long): Long = closedMs + (since?.let { (now - it).coerceAtLeast(0L) } ?: 0L)

    /**
     * The total when the session ends: an open span counts up to [settledAt], since work after
     * the last page settled (cancelled when the reader closed) produced nothing.
     */
    fun endedAt(settledAt: Long): Long = closedMs + (since?.let { (settledAt - it).coerceAtLeast(0L) } ?: 0L)
}

fun UpscaleOrigin.toHistoryOrigin(): Int = when (this) {
    UpscaleOrigin.READER -> UpscaleHistoryOrigin.READER
    UpscaleOrigin.DOWNLOAD -> UpscaleHistoryOrigin.DOWNLOAD
}

/**
 * Follows [UpscaleProgressStore.snapshot] and keeps one history row per chapter session: inserted
 * (or continued, within 30 minutes and with the same settings) at the first page event, its
 * counts saved at most every 2 s, closed when the entry is evicted or its settings change, with
 * the time its last page settled as the end ([historySettledAt]) and only the time pages were
 * queued or enhanced as its duration ([HistoryActiveTime]). At start it closes the rows a dead
 * process left open and prunes to 100 rows / 30 days.
 *
 * Every database call runs on one collector coroutine, so [sessions] needs no lock. A failing
 * write is logged and never reaches the reader.
 */
class UpscaleHistoryRecorder(
    private val repository: UpscaleHistoryRepository,
    private val preferences: ReaderPreferences,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val wallClock: () -> Long = System::currentTimeMillis,
) {
    private class Session(
        val key: HistorySessionKey,
        val rowId: Long,
        var seen: UpscaleHistoryCounts,
        var seenError: String?,
        var written: UpscaleHistoryCounts?,
        var writtenAt: Long,
        /** See [historySettledAt]; the session's end time. */
        var settledAt: Long,
        /** See [HistoryActiveTime]; the session's duration. */
        var active: HistoryActiveTime,
        /** F-34: traffic a continued row already had. */
        val sentBefore: Long = 0L,
        val receivedBefore: Long = 0L,
    )

    private val sessions = mutableMapOf<Long, Session>()

    @Volatile
    private var attached = false

    fun attach(store: UpscaleProgressStore) {
        if (attached) return
        attached = true
        scope.launch {
            safely("close and prune") {
                repository.closeAbandoned()
                repository.prune(upscaleHistoryMinStartedAt(wallClock()), UpscaleHistoryConfig.MAX_ENTRIES)
            }
            val chapters = store.snapshot.map { it.chapters }.distinctUntilChanged()
            // The debounced copy re-delivers the last value once things go quiet, so the final
            // counts of a burst get written without waiting for the next event.
            merge(chapters, chapters.debounce(UpscaleHistoryConfig.FLUSH_INTERVAL_MILLIS))
                .collect { onChapters(it) }
        }
    }

    private suspend fun onChapters(chapters: Map<Long, ChapterUpscaleProgress>) {
        val now = wallClock()
        // Evicted, or rebuilt with other settings: the session ends with its last counts.
        sessions.entries.toList().forEach { (chapterId, session) ->
            val entry = chapters[chapterId]
            if (entry == null || entry.historyKey() != session.key) {
                sessions.remove(chapterId)
                safely("finish") {
                    repository.update(
                        session.rowId,
                        session.seen,
                        activeMs = session.active.endedAt(session.settledAt),
                        updatedAt = now,
                        finishedAt = session.settledAt,
                        lastError = session.seenError,
                    )
                }
            }
        }
        chapters.values.forEach { entry ->
            val session = sessions[entry.chapterId]
            if (session == null) {
                if (entry.hasWorkEvidence()) start(entry, now)?.let { sessions[entry.chapterId] = it }
                return@forEach
            }
            val counts = entry.historyCounts().plusTraffic(session.sentBefore, session.receivedBefore)
            session.active = session.active.advance(entry.hasActiveWork, now)
            session.settledAt = historySettledAt(session.seen, counts, session.settledAt, now)
            session.seen = counts
            session.seenError = entry.historyError() ?: session.seenError
            if (shouldFlushHistory(session.written, session.seen, session.writtenAt, now)) {
                safely("update") {
                    repository.update(
                        session.rowId,
                        session.seen,
                        activeMs = session.active.totalAt(now),
                        updatedAt = now,
                        finishedAt = null,
                        lastError = session.seenError,
                    )
                }
                session.written = session.seen
                session.writtenAt = now
            }
        }
    }

    private suspend fun start(entry: ChapterUpscaleProgress, now: Long): Session? = safely("start") {
        val origin = entry.origin.toHistoryOrigin()
        val model = modelLabel(entry.mode)
        val error = entry.historyError()
        val previous = repository.getLatest(entry.chapterId, origin)
        val continued = shouldContinueSession(previous, entry.chapterId, origin, entry.mode, model, now)
        val sentBefore = if (continued) previous?.counts?.bytesSent ?: 0L else 0L
        val receivedBefore = if (continued) previous?.counts?.bytesReceived ?: 0L else 0L
        val counts = entry.historyCounts().plusTraffic(sentBefore, receivedBefore)
        val rowId = if (continued) {
            // Continue the earlier row: reopen it with what the chapter has now.
            repository.update(
                previous!!.id,
                counts,
                activeMs = previous.activeMs,
                updatedAt = now,
                finishedAt = null,
                lastError = error ?: previous.lastError,
            )
            previous.id
        } else {
            repository.insert(
                NewUpscaleHistory(
                    chapterId = entry.chapterId,
                    mangaId = entry.mangaId,
                    mangaTitle = entry.mangaTitle,
                    chapterName = entry.chapterName,
                    origin = origin,
                    mode = entry.mode,
                    model = model,
                    counts = counts,
                    startedAt = now,
                ),
            )
        }
        // A continued row that gets no new page keeps the end it had.
        val settledAt = if (continued) previous?.finishedAt ?: now else now
        // A continued row keeps the active time it had; the gap since then is not added.
        val active = HistoryActiveTime(closedMs = if (continued) previous?.activeMs ?: 0L else 0L)
            .advance(entry.hasActiveWork, now)
        Session(
            entry.historyKey(),
            rowId,
            counts,
            error,
            written = counts,
            writtenAt = now,
            settledAt = settledAt,
            active = active,
            sentBefore = sentBefore,
            receivedBefore = receivedBefore,
        )
    }

    private fun modelLabel(mode: Int): String? = when (mode) {
        EnhancementMode.LOCAL -> UpscaleModels.displayName(preferences.realCuganModel().get())
        EnhancementMode.REMOTE -> {
            val host = preferences.remoteUpscalerHost().get()
            if (host.isBlank()) null else "$host:${preferences.remoteUpscalerPort().get()}"
        }
        else -> null
    }

    private suspend fun <T> safely(what: String, block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logcat(LogPriority.WARN, e) { "Upscale history: could not $what" }
        null
    }
}
// MIKO <--
