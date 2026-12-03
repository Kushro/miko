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
)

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

fun UpscaleOrigin.toHistoryOrigin(): Int = when (this) {
    UpscaleOrigin.READER -> UpscaleHistoryOrigin.READER
    UpscaleOrigin.DOWNLOAD -> UpscaleHistoryOrigin.DOWNLOAD
}

/**
 * Follows [UpscaleProgressStore.snapshot] and keeps one history row per chapter session: inserted
 * (or continued, within 30 minutes and with the same settings) at the first page event, its
 * counts saved at most every 2 s, closed when the entry is evicted or its settings change, with
 * the time its last page settled as the end ([historySettledAt]). At
 * start it closes the rows a dead process left open and prunes to 100 rows / 30 days.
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
                        now,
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
            val counts = entry.historyCounts()
            session.settledAt = historySettledAt(session.seen, counts, session.settledAt, now)
            session.seen = counts
            session.seenError = entry.historyError() ?: session.seenError
            if (shouldFlushHistory(session.written, session.seen, session.writtenAt, now)) {
                safely("update") {
                    repository.update(
                        session.rowId,
                        session.seen,
                        now,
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
        val counts = entry.historyCounts()
        val error = entry.historyError()
        val previous = repository.getLatest(entry.chapterId, origin)
        val continued = shouldContinueSession(previous, entry.chapterId, origin, entry.mode, model, now)
        val rowId = if (continued) {
            // Continue the earlier row: reopen it with what the chapter has now.
            repository.update(previous!!.id, counts, now, finishedAt = null, lastError = error ?: previous.lastError)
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
        Session(entry.historyKey(), rowId, counts, error, written = counts, writtenAt = now, settledAt = settledAt)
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
