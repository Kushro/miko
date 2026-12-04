package eu.kanade.tachiyomi.util.waifu2x.progress

import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.RemoteUpscaleStrategy
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import org.junit.jupiter.api.Test
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** MIKO — R2.1: the progress store's state transitions (design table 2.4.1). */
class UpscaleProgressReducerTest {

    private val r = UpscaleProgressReducer

    private fun entry(
        pages: Int = 4,
        mode: Int = EnhancementMode.REMOTE,
        pacing: UpscalePacing = UpscalePacing.SINGLE,
        now: Long = 0L,
    ) = r.open(
        chapterId = 7L,
        mangaId = 1L,
        mangaTitle = "Title",
        chapterName = "Ch. 1",
        origin = UpscaleOrigin.READER,
        mode = mode,
        variants = List(pages) { "" },
        configHash = "hash-a",
        pacing = pacing,
        now = now,
    )

    private fun ChapterUpscaleProgress.indicator(server: ServerState = ServerState.Ok) = toIndicatorState(server)

    // --- totals and the cache scan ---

    @Test
    fun `the total is the chapter's page count and never moves`() {
        var p = entry(pages = 40)
        p.total shouldBe 40
        p = r.queued(p, 0, 1)
        p = r.started(p, 0, 2)
        p = r.result(p, 0, UpscaleResult.Done(), 3)
        p.total shouldBe 40
        (p.indicator() as IndicatorState.Processing).total shouldBe 40
    }

    @Test
    fun `the cache scan only fills pages without a state`() {
        var p = entry()
        p = r.started(p, 1, 1)
        p = r.applyCacheScan(p, done = setOf(0, 1), skipped = setOf(2))
        p.pages shouldBe listOf(PageState.DONE, PageState.WORKING, PageState.SKIPPED, PageState.NONE)
        p.skips[2] shouldBe SkipReason.TOO_LARGE
    }

    @Test
    fun `events for pages outside the chapter are ignored`() {
        val p = entry(pages = 2)
        r.queued(p, 5, 1) shouldBeSameInstanceAs p
        r.result(p, -1, UpscaleResult.Done(), 1) shouldBeSameInstanceAs p
    }

    // --- page transitions ---

    @Test
    fun `queued, started, done`() {
        var p = entry()
        p = r.queued(p, 0, 1)
        p.pages[0] shouldBe PageState.QUEUED
        p = r.started(p, 0, 2)
        p.pages[0] shouldBe PageState.WORKING
        p = r.result(p, 0, UpscaleResult.Done(), 3)
        p.pages[0] shouldBe PageState.DONE
        p.startedAt.containsKey(0) shouldBe false
    }

    @Test
    fun `a finished page is not queued or started again`() {
        var p = entry()
        p = r.result(p, 0, UpscaleResult.Done(cacheHit = true), 1)
        r.queued(p, 0, 2).pages[0] shouldBe PageState.DONE
        r.started(p, 0, 2).pages[0] shouldBe PageState.DONE
    }

    @Test
    fun `a late failure never undoes a finished page`() {
        var p = entry()
        p = r.result(p, 0, UpscaleResult.Done(), 1)
        p = r.result(p, 0, UpscaleResult.Failed(FailCause.SERVER_ERROR), 2)
        p.pages[0] shouldBe PageState.DONE
        p.failures.isEmpty() shouldBe true
    }

    @Test
    fun `a failed page queued again is retried and loses its failure`() {
        var p = entry()
        p = r.result(p, 0, UpscaleResult.Failed(FailCause.TIMEOUT), 1)
        p.failures[0]?.cause shouldBe FailCause.TIMEOUT
        p = r.queued(p, 0, 2)
        p.pages[0] shouldBe PageState.QUEUED
        p.failures.containsKey(0) shouldBe false
    }

    @Test
    fun `skipped is its own state and never counts as done`() {
        var p = entry(pages = 2)
        p = r.result(p, 0, UpscaleResult.Skipped(SkipReason.TOO_LARGE), 1)
        p.pages[0] shouldBe PageState.SKIPPED
        p.count(PageState.DONE) shouldBe 0
        val state = p.indicator() as IndicatorState.Processing
        state.done shouldBe 0
        state.skipped shouldBe 1
    }

    @Test
    fun `work dropped without a result goes back to no state`() {
        var p = entry()
        p = r.started(p, 0, 1)
        p = r.settled(p, 0, 2)
        p.pages[0] shouldBe PageState.NONE
        // A page that already has its result is left alone.
        p = r.result(p, 1, UpscaleResult.Done(), 3)
        r.settled(p, 1, 4) shouldBeSameInstanceAs p
    }

    @Test
    fun `a dropped queue clears queued and running pages only`() {
        var p = entry()
        p = r.queued(p, 0, 1)
        p = r.started(p, 1, 1)
        p = r.result(p, 2, UpscaleResult.Done(), 1)
        p = r.queueDropped(p, 2)
        p.pages shouldBe listOf(PageState.NONE, PageState.NONE, PageState.DONE, PageState.NONE)
    }

    // --- failed batch (acceptance 7) ---

    @Test
    fun `a failed batch marks every page it carried`() {
        var p = entry(pages = 6, pacing = UpscalePacing.BATCH)
        listOf(0, 1, 2, 3).forEach { p = r.started(p, it, 1) }
        p = r.result(p, 0, UpscaleResult.Done(), 2)
        p = r.batchResult(p, listOf(1, 2, 3), UpscaleResult.Failed(FailCause.CONNECTION_REFUSED, "10.0.0.2:8283"), 3)
        p.pages.take(4) shouldBe listOf(PageState.DONE, PageState.FAILED, PageState.FAILED, PageState.FAILED)
        p.failures.keys shouldBe setOf(1, 2, 3)
    }

    // --- indicator states ---

    @Test
    fun `nothing started yet is queued`() {
        entry(pages = 40).indicator() shouldBe IndicatorState.Queued(40, remote = true)
    }

    @Test
    fun `a failure with work left keeps the count and adds the error badge`() {
        var p = entry(pages = 40)
        repeat(12) { p = r.result(p, it, UpscaleResult.Done(), it.toLong()) }
        p = r.result(p, 12, UpscaleResult.Failed(FailCause.SERVER_ERROR), 20)
        p = r.result(p, 13, UpscaleResult.Failed(FailCause.SERVER_ERROR), 21)
        p = r.queued(p, 14, 22)
        val state = p.indicator()
        state.shouldBeInstanceOf<IndicatorState.Processing>()
        state.done shouldBe 12
        state.total shouldBe 40
        state.failed shouldBe 2
    }

    @Test
    fun `failures with no work left are an error with the most common cause`() {
        var p = entry(pages = 3)
        p = r.result(p, 0, UpscaleResult.Done(), 1)
        p = r.result(p, 1, UpscaleResult.Failed(FailCause.DECODE), 2)
        p = r.result(p, 2, UpscaleResult.Failed(FailCause.DECODE), 3)
        p.indicator() shouldBe IndicatorState.Error(failed = 2, total = 3, cause = FailCause.DECODE)
    }

    @Test
    fun `every page finished without failures is done, skipped ones included`() {
        var p = entry(pages = 3)
        p = r.result(p, 0, UpscaleResult.Done(), 1)
        p = r.result(p, 1, UpscaleResult.Done(cacheHit = true), 2)
        p = r.result(p, 2, UpscaleResult.Skipped(SkipReason.TOO_LARGE), 3)
        p.indicator() shouldBe IndicatorState.Done(done = 2, total = 3, skipped = 1)
    }

    @Test
    fun `an unreachable server shows offline in remote mode only`() {
        val server = r.serverAfter(ServerState.Ok, UpscaleResult.Failed(FailCause.CONNECTION_REFUSED, "192.168.1.20:8283"))
        server shouldBe ServerState.Offline("192.168.1.20:8283", FailCause.CONNECTION_REFUSED)
        entry().indicator(server) shouldBe IndicatorState.ServerOffline("192.168.1.20:8283")
        entry(mode = EnhancementMode.LOCAL).indicator(server).shouldBeInstanceOf<IndicatorState.Queued>()
    }

    @Test
    fun `a timeout is offline too and a fresh result brings the server back`() {
        val offline = r.serverAfter(ServerState.Ok, UpscaleResult.Failed(FailCause.TIMEOUT, "h:1"))
        offline.shouldBeInstanceOf<ServerState.Offline>()
        // A cache hit proves nothing about the server; a page it enhanced does.
        r.serverAfter(offline, UpscaleResult.Done(cacheHit = true)) shouldBe offline
        r.serverAfter(offline, UpscaleResult.Done()) shouldBe ServerState.Ok
        // A server that answers with an error is reachable: the page fails, the server stays.
        r.serverAfter(ServerState.Ok, UpscaleResult.Failed(FailCause.SERVER_ERROR)) shouldBe ServerState.Ok
    }

    @Test
    fun `no server address is not configured`() {
        val server = r.serverAfter(ServerState.Ok, UpscaleResult.Failed(FailCause.NOT_CONFIGURED))
        server shouldBe ServerState.NotConfigured
        entry().indicator(server) shouldBe IndicatorState.NotConfigured
    }

    @Test
    fun `paused keeps the count`() {
        var p = entry(pages = 4)
        p = r.result(p, 0, UpscaleResult.Done(), 1)
        p = r.paused(p, PauseReason.INPUT_PROTECTION, 2)
        p.indicator() shouldBe IndicatorState.Paused(PauseReason.INPUT_PROTECTION, done = 1, total = 4)
        r.paused(p, null, 3).indicator().shouldBeInstanceOf<IndicatorState.Processing>()
    }

    @Test
    fun `local mode and an empty chapter are hidden`() {
        entry(mode = EnhancementMode.NONE).indicator() shouldBe IndicatorState.Hidden
        entry(pages = 0).indicator() shouldBe IndicatorState.Hidden
        (null as ChapterUpscaleProgress?).toIndicatorState(ServerState.Ok) shouldBe IndicatorState.Hidden
    }

    @Test
    fun `time left comes from the moving average and is rounded up to 10 s`() {
        var p = entry(pages = 10)
        p = r.started(p, 0, 0)
        p = r.result(p, 0, UpscaleResult.Done(), 3_000)
        p.msPerPage shouldBe 3_000L
        (1..9).forEach { p = r.queued(p, it, 3_000) }
        // 9 pages left at 3 s each = 27 s, shown as 30 s.
        (p.indicator() as IndicatorState.Processing).etaMs shouldBe 30_000L
    }

    @Test
    fun `time left counts only the pages the queue still owes`() {
        var p = entry(pages = 10)
        p = r.started(p, 6, 0)
        p = r.result(p, 6, UpscaleResult.Done(), 3_000)
        // Reading page 6: pages 0-5 are behind and never queued; 7, 8 and 9 are owed (9 s).
        p = r.focused(p, 6)
        (7..9).forEach { p = r.queued(p, it, 3_000) }
        (p.indicator() as IndicatorState.Processing).etaMs shouldBe 10_000L
        // Everything from the reading position done: the pages behind were never requested, so
        // the chapter is finished instead of waiting on them.
        (7..9).forEach { p = r.result(p, it, UpscaleResult.Done(cacheHit = true), 4_000) }
        p.indicator() shouldBe IndicatorState.Done(done = 4, total = 10, skipped = 0, notRequested = 6)
    }

    @Test
    fun `pages finishing together in a batch average the gap between them, not their wait`() {
        var p = entry(pages = 10, pacing = UpscalePacing.BATCH)
        listOf(0, 1, 2, 3).forEach { p = r.started(p, it, 0) }
        p = r.result(p, 0, UpscaleResult.Done(), 3_000)
        p = r.result(p, 1, UpscaleResult.Done(), 6_000)
        // The second sample is 3 s (since the previous page), not 6 s (since the batch started).
        p.msPerPage shouldBe 3_000L
    }

    // --- stalled (acceptance 8) ---

    @Test
    fun `the stall threshold follows the strategy`() {
        // No average yet: the holder's own wait.
        r.stallThresholdMs(UpscalePacing.SINGLE, null) shouldBe 45_000L
        r.stallThresholdMs(UpscalePacing.BATCH, null) shouldBe 120_000L
        // Fast single pages: never under 30 s.
        r.stallThresholdMs(UpscalePacing.SINGLE, 2_000L) shouldBe 30_000L
        // Slow single pages: three pages' worth.
        r.stallThresholdMs(UpscalePacing.SINGLE, 20_000L) shouldBe 60_000L
        // Batches: 3 × per page × batch size, never under the holder's wait (3.2 s × 4 × 3 = 38.4 s).
        r.stallThresholdMs(UpscalePacing.BATCH, 3_200L) shouldBe 120_000L
        r.stallThresholdMs(UpscalePacing.BATCH, 15_000L) shouldBe 180_000L
    }

    @Test
    fun `a slow but live batch server is not stalled before the threshold`() {
        var p = entry(pages = 10, pacing = UpscalePacing.BATCH, now = 0)
        p = r.started(p, 0, 0)
        r.checkStalled(p, 119_999).stalled shouldBe false
        val stalled = r.checkStalled(p, 120_000)
        stalled.stalled shouldBe true
        stalled.indicator() shouldBe IndicatorState.Stalled(lastEventAt = 0, done = 0, total = 10)
        // Any event clears it.
        r.result(stalled, 0, UpscaleResult.Done(), 130_000).stalled shouldBe false
    }

    @Test
    fun `nothing owed or paused work is never stalled`() {
        var finished = entry()
        (0..3).forEach { finished = r.result(finished, it, UpscaleResult.Done(), 1) }
        r.checkStalled(finished, 10_000_000).stalled shouldBe false
        var paused = r.started(entry(), 0, 0)
        paused = r.paused(paused, PauseReason.USER, 0)
        r.checkStalled(paused, 10_000_000).stalled shouldBe false
    }

    @Test
    fun `pages ahead that are not loaded yet are waited for, never stalled`() {
        // Opened at page 1 (phone retest 2, bug 2): the loaded pages are done and the rest are
        // past the preload window, so nothing is queued. That is waiting for the reader.
        var p = entry(pages = 16, now = 0)
        (0..11).forEach { p = r.result(p, it, UpscaleResult.Done(), 1_000) }
        p.hasActiveWork shouldBe false
        p.awaitsWork shouldBe true
        r.checkStalled(p, 10_000_000).stalled shouldBe false
        p.indicator() shouldBe IndicatorState.Processing(
            done = 12,
            total = 16,
            failed = 0,
            skipped = 0,
            etaMs = null,
            waiting = true,
        )
        // Once the reader queues the next page, the time left and the stall rule are back.
        p = r.queued(p, 12, 2_000)
        (p.indicator() as IndicatorState.Processing).waiting shouldBe false
        r.checkStalled(p, 2_000 + 45_000).stalled shouldBe true
    }

    @Test
    fun `pages behind the reading position are not owed`() {
        var p = entry(pages = 6, now = 0)
        p = r.focused(p, 3)
        (3..5).forEach { p = r.result(p, it, UpscaleResult.Done(), 1) }
        p.awaitsWork shouldBe false
        r.checkStalled(p, 10_000_000).stalled shouldBe false
    }

    @Test
    fun `moving the reading position is not an event and clears a stall that no longer applies`() {
        var p = entry(pages = 4, now = 0)
        p = r.started(p, 1, 0)
        p = r.checkStalled(p, 60_000)
        p.stalled shouldBe true
        // Work still running: the stall stays wherever the reader goes.
        val moved = r.focused(p, 2)
        moved.lastEventAt shouldBe p.lastEventAt
        moved.stalled shouldBe true
        r.focused(p, p.focusPage) shouldBeSameInstanceAs p
        // A stall left over with nothing queued or running is cleared by the next move.
        val idle = r.settled(p, 1, 60_000).copy(stalled = true)
        r.focused(idle, 3).stalled shouldBe false
    }

    @Test
    fun `a download entry waiting in the queue is not stalled`() {
        val download = r.open(
            chapterId = 8L,
            mangaId = 1L,
            mangaTitle = "Title",
            chapterName = "Ch. 2",
            origin = UpscaleOrigin.DOWNLOAD,
            mode = EnhancementMode.REMOTE,
            variants = List(4) { "" },
            configHash = "hash-a",
            pacing = UpscalePacing.SINGLE,
            now = 0,
        )
        download.awaitsWork shouldBe false
        r.checkStalled(download, 10_000_000).stalled shouldBe false
    }

    @Test
    fun `pacing comes from the mode and remote strategy`() {
        r.pacingFor(EnhancementMode.REMOTE, RemoteUpscaleStrategy.BATCH_IMAGE) shouldBe UpscalePacing.BATCH
        r.pacingFor(EnhancementMode.REMOTE, RemoteUpscaleStrategy.BATCH_URL) shouldBe UpscalePacing.BATCH
        r.pacingFor(EnhancementMode.REMOTE, RemoteUpscaleStrategy.IMAGE) shouldBe UpscalePacing.SINGLE
        r.pacingFor(EnhancementMode.LOCAL, RemoteUpscaleStrategy.BATCH_IMAGE) shouldBe UpscalePacing.SINGLE
    }

    // --- invalidation (acceptance 9) ---

    @Test
    fun `a config change clears results but keeps running work`() {
        var p = entry()
        p = r.result(p, 0, UpscaleResult.Done(), 1)
        p = r.result(p, 1, UpscaleResult.Failed(FailCause.DECODE), 1)
        p = r.started(p, 2, 1)
        p = r.configChanged(p, "hash-b", 2)
        p.pages shouldBe listOf(PageState.NONE, PageState.NONE, PageState.WORKING, PageState.NONE)
        p.failures.isEmpty() shouldBe true
        p.configHash shouldBe "hash-b"
        p.msPerPage shouldBe null
        r.configChanged(p, "hash-b", 3) shouldBeSameInstanceAs p
    }

    @Test
    fun `a cache trim stops counting finished pages until the next scan`() {
        var p = entry()
        p = r.result(p, 0, UpscaleResult.Done(), 1)
        p = r.result(p, 1, UpscaleResult.Skipped(SkipReason.TOO_LARGE), 1)
        p = r.result(p, 2, UpscaleResult.Failed(FailCause.DECODE), 1)
        p = r.cacheInvalidated(p, 2)
        p.pages shouldBe listOf(PageState.NONE, PageState.NONE, PageState.FAILED, PageState.NONE)
        p = r.applyCacheScan(p, done = setOf(0), skipped = emptySet())
        p.count(PageState.DONE) shouldBe 1
    }

    // --- failure causes (C2-01) ---

    @Test
    fun `transport errors map to their cause`() {
        classifyUpscaleFailure(ConnectException()) shouldBe FailCause.CONNECTION_REFUSED
        classifyUpscaleFailure(UnknownHostException()) shouldBe FailCause.CONNECTION_REFUSED
        classifyUpscaleFailure(SocketTimeoutException()) shouldBe FailCause.TIMEOUT
        classifyUpscaleFailure(IllegalStateException()) shouldBe FailCause.SERVER_ERROR
        failCauseForHttpStatus(404) shouldBe FailCause.WRONG_SERVICE
        failCauseForHttpStatus(500) shouldBe FailCause.SERVER_ERROR
    }

    // --- pages behind where the reader started (phone retest, bug 4) ---

    /** Opened at page [from] and enhanced from there to the end. */
    private fun openedAt(from: Int, pages: Int = 18): ChapterUpscaleProgress {
        var p = r.focused(entry(pages = pages), from)
        for (page in from until pages) {
            p = r.queued(p, page, 1)
            p = r.started(p, page, 2)
            p = r.result(p, page, UpscaleResult.Done(), 3)
        }
        return p
    }

    @Test
    fun `a chapter opened at a saved page and finished is done, the pages before not requested`() {
        val p = r.focused(openedAt(from = 5), 17)
        p.notRequested shouldBe 5
        p.awaitsWork shouldBe false
        p.indicator() shouldBe IndicatorState.Done(done = 13, total = 18, skipped = 0, notRequested = 5)
        // Nothing owed: never "No progress".
        r.checkStalled(p, 10_000_000).stalled shouldBe false
    }

    @Test
    fun `reading back into pages never requested makes them owed again`() {
        val p = r.focused(openedAt(from = 5), 3)
        p.notRequested shouldBe 3
        p.awaitsWork shouldBe true
        p.indicator().shouldBeInstanceOf<IndicatorState.Processing>()
    }

    @Test
    fun `failures with only pages never requested left are an error, not work in progress`() {
        var p = r.focused(entry(pages = 8), 5)
        p = r.result(p, 5, UpscaleResult.Done(), 1)
        p = r.result(p, 6, UpscaleResult.Done(), 2)
        p = r.started(p, 7, 3)
        p = r.result(p, 7, UpscaleResult.Failed(FailCause.TIMEOUT), 4)
        p.indicator().shouldBeInstanceOf<IndicatorState.Error>()
    }

    @Test
    fun `a download has no reading position, so nothing is "not requested"`() {
        val download = r.open(
            chapterId = 8L,
            mangaId = 1L,
            mangaTitle = "Title",
            chapterName = "Ch. 2",
            origin = UpscaleOrigin.DOWNLOAD,
            mode = EnhancementMode.REMOTE,
            variants = List(4) { "" },
            configHash = "hash-a",
            pacing = UpscalePacing.SINGLE,
            now = 0,
        )
        r.focused(download, 3).notRequested shouldBe 0
        r.focused(download, 3).isNotRequested(0) shouldBe false
    }

    // --- strategy change and rebuilds (phone retest, bug 3) ---

    @Test
    fun `a strategy change only moves the pacing`() {
        var p = entry()
        p = r.result(p, 0, UpscaleResult.Done(), 1)
        p = r.started(p, 1, 2)
        val paced = r.paced(p, UpscalePacing.BATCH)
        paced.pages shouldBe p.pages
        paced.pacing shouldBe UpscalePacing.BATCH
        r.paced(paced, UpscalePacing.BATCH) shouldBeSameInstanceAs paced
    }

    @Test
    fun `reopening with the same settings keeps the pages, finished and in flight`() {
        var p = r.focused(entry(), 1)
        p = r.result(p, 1, UpscaleResult.Done(), 1)
        p = r.started(p, 2, 2)
        val fresh = entry().copy(pacing = UpscalePacing.BATCH)
        val reopened = r.reopen(p, fresh)
        reopened.pages shouldBe listOf(PageState.NONE, PageState.DONE, PageState.WORKING, PageState.NONE)
        reopened.pacing shouldBe UpscalePacing.BATCH
        reopened.focusPage shouldBe 1
        // The page in flight still lands in it.
        r.result(reopened, 2, UpscaleResult.Done(), 3).count(PageState.DONE) shouldBe 2
    }

    @Test
    fun `reopening with other settings starts over and keeps the reading position`() {
        var p = r.focused(entry(), 2)
        p = r.result(p, 2, UpscaleResult.Done(), 1)
        val fresh = entry().copy(configHash = "hash-b")
        val reopened = r.reopen(p, fresh)
        reopened.pages.all { it == PageState.NONE } shouldBe true
        reopened.focusPage shouldBe 2
        r.reopen(null, fresh) shouldBeSameInstanceAs fresh
    }
}
