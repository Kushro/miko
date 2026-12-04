package eu.kanade.tachiyomi.util.waifu2x.progress

import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.RemoteUpscaleStrategy
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import kotlin.math.roundToLong

// MIKO --> R2.1
/**
 * Pure state transitions of [ChapterUpscaleProgress] (table 2.4.1 of the design). Every function
 * takes the current entry and the event's time on the monotonic clock and returns the next entry;
 * none of them reads a clock, the disk or a preference, so all of them are unit-tested.
 */
object UpscaleProgressReducer {

    /** The "no progress" threshold never drops under this. */
    const val MIN_STALL_MS = 30_000L

    /** Weight of the newest sample in the moving average of time per page. */
    private const val AVERAGE_WEIGHT = 0.3

    fun open(
        chapterId: Long,
        mangaId: Long,
        mangaTitle: String,
        chapterName: String,
        origin: UpscaleOrigin,
        mode: Int,
        variants: List<String>,
        configHash: String,
        pacing: UpscalePacing,
        now: Long,
    ): ChapterUpscaleProgress = ChapterUpscaleProgress(
        chapterId = chapterId,
        mangaId = mangaId,
        mangaTitle = mangaTitle,
        chapterName = chapterName,
        origin = origin,
        mode = mode,
        pages = List(variants.size) { PageState.NONE }.toImmutableList(),
        variants = variants.toImmutableList(),
        lastEventAt = now,
        configHash = configHash,
        pacing = pacing,
    )

    /**
     * MIKO: a chapter opened again while it still has an entry (the reader re-opens it after a
     * settings change). With the same origin, settings and pages it describes the same disk, so
     * [existing] is kept: pages finished or in flight keep their state, and a result still on its
     * way lands in it. Otherwise [fresh] replaces it, keeping the reading position.
     */
    fun reopen(existing: ChapterUpscaleProgress?, fresh: ChapterUpscaleProgress): ChapterUpscaleProgress {
        if (existing == null) return fresh
        val sameDisk = existing.origin == fresh.origin &&
            existing.configHash == fresh.configHash &&
            existing.variants == fresh.variants
        if (!sameDisk) return fresh.copy(focusPage = existing.focusPage)
        return existing.copy(
            mangaTitle = fresh.mangaTitle,
            chapterName = fresh.chapterName,
            mode = fresh.mode,
            pacing = fresh.pacing,
        )
    }

    /**
     * MIKO: the remote strategy changed. It sends the same pages to the same server and writes the
     * same cache, so only the pacing (the "no progress" threshold) moves; no page changes state.
     */
    fun paced(progress: ChapterUpscaleProgress, pacing: UpscalePacing): ChapterUpscaleProgress =
        if (progress.pacing == pacing) progress else progress.copy(pacing = pacing)

    /** The one disk read at open (and after an invalidation): only pages without a state move. */
    fun applyCacheScan(progress: ChapterUpscaleProgress, done: Set<Int>, skipped: Set<Int>): ChapterUpscaleProgress {
        if (done.isEmpty() && skipped.isEmpty()) return progress
        var skips = progress.skips
        val pages = progress.pages.mapIndexed { index, state ->
            when {
                state != PageState.NONE -> state
                index in done -> PageState.DONE
                index in skipped -> {
                    skips = skips.withEntry(index, SkipReason.TOO_LARGE)
                    PageState.SKIPPED
                }
                else -> state
            }
        }
        return progress.copy(pages = pages.toImmutableList(), skips = skips)
    }

    /** A page entered the queue. A finished page stays finished; a failed one is retried. */
    fun queued(progress: ChapterUpscaleProgress, page: Int, now: Long): ChapterUpscaleProgress {
        val state = progress.pages.getOrNull(page) ?: return progress
        if (state != PageState.NONE && state != PageState.FAILED) return progress
        return progress.copy(
            pages = progress.pages.replace(page, PageState.QUEUED),
            failures = progress.failures.without(page),
            lastEventAt = now,
            stalled = false,
        )
    }

    fun started(progress: ChapterUpscaleProgress, page: Int, now: Long): ChapterUpscaleProgress {
        val state = progress.pages.getOrNull(page) ?: return progress
        if (state == PageState.DONE || state == PageState.SKIPPED) return progress
        return progress.copy(
            pages = progress.pages.replace(page, PageState.WORKING),
            failures = progress.failures.without(page),
            startedAt = progress.startedAt.withEntry(page, now),
            lastEventAt = now,
            stalled = false,
        )
    }

    fun result(progress: ChapterUpscaleProgress, page: Int, result: UpscaleResult, now: Long): ChapterUpscaleProgress {
        val state = progress.pages.getOrNull(page) ?: return progress
        val base = progress.copy(startedAt = progress.startedAt.without(page), lastEventAt = now, stalled = false)
        return when (result) {
            is UpscaleResult.Done -> {
                val startedAt = progress.startedAt[page]
                // Time between two pages finishing, capped by this page's own time: batches finish
                // pages together and an idle gap (waiting for downloads) is not work.
                val sample = when {
                    result.cacheHit || startedAt == null -> null
                    progress.lastDoneAt == null -> now - startedAt
                    else -> minOf(now - startedAt, now - progress.lastDoneAt)
                }?.coerceAtLeast(0L)
                base.copy(
                    pages = progress.pages.replace(page, PageState.DONE),
                    failures = progress.failures.without(page),
                    skips = progress.skips.without(page),
                    msPerPage = sample?.let { average(progress.msPerPage, it) } ?: progress.msPerPage,
                    lastDoneAt = if (sample != null) now else progress.lastDoneAt,
                )
            }
            is UpscaleResult.Skipped -> base.copy(
                pages = progress.pages.replace(page, PageState.SKIPPED),
                failures = progress.failures.without(page),
                skips = progress.skips.withEntry(page, result.reason),
            )
            is UpscaleResult.Failed -> {
                // A late failure (e.g. a duplicate holder request) never undoes a finished page.
                if (state == PageState.DONE || state == PageState.SKIPPED) return base
                base.copy(
                    pages = progress.pages.replace(page, PageState.FAILED),
                    failures = progress.failures.withEntry(page, result),
                )
            }
        }
    }

    /** One failed batch request marks every page it carried (C2-01, acceptance 7). */
    fun batchResult(progress: ChapterUpscaleProgress, pages: Collection<Int>, result: UpscaleResult, now: Long): ChapterUpscaleProgress =
        pages.fold(progress) { acc, page -> result(acc, page, result, now) }

    /** The work on a page ended without a result (cancelled, dropped): it goes back to no state. */
    fun settled(progress: ChapterUpscaleProgress, page: Int, now: Long): ChapterUpscaleProgress {
        val state = progress.pages.getOrNull(page) ?: return progress
        if (state != PageState.WORKING && state != PageState.QUEUED) return progress
        return progress.copy(
            pages = progress.pages.replace(page, PageState.NONE),
            startedAt = progress.startedAt.without(page),
            lastEventAt = now,
            stalled = false,
        )
    }

    /** R2.4: the device's texture limit shrank [page]'s result to [scale] (C2-23). */
    fun limited(progress: ChapterUpscaleProgress, page: Int, scale: Float): ChapterUpscaleProgress {
        if (page !in progress.pages.indices || progress.limitedScales[page] == scale) return progress
        return progress.copy(limitedScales = progress.limitedScales.withEntry(page, scale))
    }

    /** Everything still queued was dropped at once (the enhancer queue was reset or released). */
    fun queueDropped(progress: ChapterUpscaleProgress, now: Long): ChapterUpscaleProgress {
        if (!progress.hasActiveWork) return progress
        val pages = progress.pages.map { if (it == PageState.QUEUED || it == PageState.WORKING) PageState.NONE else it }
        return progress.copy(
            pages = pages.toImmutableList(),
            startedAt = persistentMapOf(),
            lastEventAt = now,
            stalled = false,
        )
    }

    /**
     * The reader moved to [page]. Not an event: it doesn't move [ChapterUpscaleProgress.lastEventAt].
     * A "no progress" that no longer applies (nothing owed from the new position) is cleared.
     */
    fun focused(progress: ChapterUpscaleProgress, page: Int): ChapterUpscaleProgress {
        if (progress.focusPage == page) return progress
        val next = progress.copy(focusPage = page)
        return if (next.stalled && !next.hasActiveWork) next.copy(stalled = false) else next
    }

    fun paused(progress: ChapterUpscaleProgress, reason: PauseReason?, now: Long): ChapterUpscaleProgress {
        if (progress.paused == reason) return progress
        return progress.copy(paused = reason, lastEventAt = now, stalled = false)
    }

    /**
     * The enhancement settings changed: what was computed with the previous settings no longer
     * describes the disk. Finished, skipped and failed pages go back to no state (a new scan
     * against the cache follows); queued and running work carries on under the new settings.
     */
    fun configChanged(progress: ChapterUpscaleProgress, newHash: String, now: Long): ChapterUpscaleProgress {
        if (progress.configHash == newHash) return progress
        val pages = progress.pages.map { if (it == PageState.QUEUED || it == PageState.WORKING) it else PageState.NONE }
        return progress.copy(
            pages = pages.toImmutableList(),
            failures = persistentMapOf(),
            skips = persistentMapOf(),
            limitedScales = persistentMapOf(),
            msPerPage = null,
            lastDoneAt = null,
            configHash = newHash,
            lastEventAt = now,
            stalled = false,
        )
    }

    /**
     * Cache files were deleted (trim, clear, per-chapter clear). The old model trusted the disk;
     * this one has to hear about each deletion, so finished pages stop counting until a new scan
     * finds them again (acceptance 9).
     */
    fun cacheInvalidated(progress: ChapterUpscaleProgress, now: Long): ChapterUpscaleProgress {
        if (progress.pages.none { it == PageState.DONE || it == PageState.SKIPPED }) return progress
        val pages = progress.pages.map { if (it == PageState.DONE || it == PageState.SKIPPED) PageState.NONE else it }
        return progress.copy(
            pages = pages.toImmutableList(),
            skips = persistentMapOf(),
            limitedScales = persistentMapOf(),
            lastEventAt = now,
        )
    }

    /**
     * How long pending work may go without any event before it counts as stalled:
     * `max(30 s, 3 × time per page × batch size)`, never under the holder's wait with batch
     * strategies, and the holder's wait itself while there is no average yet.
     */
    fun stallThresholdMs(pacing: UpscalePacing, msPerPage: Long?): Long {
        if (msPerPage == null) return pacing.holderTimeoutMs
        val computed = maxOf(MIN_STALL_MS, 3 * msPerPage * pacing.batchSize)
        return if (pacing.batchSize > 1) maxOf(computed, pacing.holderTimeoutMs) else computed
    }

    /**
     * "No progress": pages are queued or running ([ChapterUpscaleProgress.hasActiveWork]) and no
     * event came for the threshold. Pages ahead of the reader with no state don't count: the
     * reader queues a page once it has loaded, so those are waiting for the reader (the preload
     * window), not stuck. They used to, and opening a chapter at page 1 said "No progress" ~45 s
     * later, once the loaded pages were done. An unreachable server shows as offline instead.
     */
    fun checkStalled(progress: ChapterUpscaleProgress, now: Long): ChapterUpscaleProgress {
        val stalled = progress.paused == null &&
            progress.hasActiveWork &&
            now - progress.lastEventAt >= stallThresholdMs(progress.pacing, progress.msPerPage)
        return if (stalled == progress.stalled) progress else progress.copy(stalled = stalled)
    }

    /** What one page's result says about the server the remote mode uses. */
    fun serverAfter(server: ServerState, result: UpscaleResult): ServerState = when (result) {
        is UpscaleResult.Done -> if (result.cacheHit) server else ServerState.Ok
        is UpscaleResult.Skipped -> server
        is UpscaleResult.Failed -> when {
            result.cause == FailCause.NOT_CONFIGURED -> ServerState.NotConfigured
            result.cause.isServerUnreachable -> ServerState.Offline(result.detail.orEmpty(), result.cause)
            else -> server
        }
    }

    /** Pacing of a mode and remote strategy, as the enhancer and the page holders run them. */
    fun pacingFor(mode: Int, strategy: Int): UpscalePacing =
        if (mode == EnhancementMode.REMOTE &&
            (strategy == RemoteUpscaleStrategy.BATCH_IMAGE || strategy == RemoteUpscaleStrategy.BATCH_URL)
        ) {
            UpscalePacing.BATCH
        } else {
            UpscalePacing.SINGLE
        }

    private fun average(previous: Long?, sample: Long): Long =
        if (previous == null) sample else (previous * (1 - AVERAGE_WEIGHT) + sample * AVERAGE_WEIGHT).roundToLong()

    private fun <K, V> ImmutableMap<K, V>.withEntry(key: K, value: V): ImmutableMap<K, V> = toPersistentMap().put(key, value)

    private fun <K, V> ImmutableMap<K, V>.without(key: K): ImmutableMap<K, V> =
        if (containsKey(key)) toPersistentMap().remove(key) else this

    private fun <T> ImmutableList<T>.replace(index: Int, value: T): ImmutableList<T> = toPersistentList().set(index, value)
}
// MIKO <--
