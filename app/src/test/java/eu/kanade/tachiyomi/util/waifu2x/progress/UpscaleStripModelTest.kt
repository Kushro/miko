package eu.kanade.tachiyomi.util.waifu2x.progress

import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.upscale.model.UpscaleHistoryCounts

/** MIKO — R2.2 strip runs and R2.4 page filter and history helpers. */
class UpscaleStripModelTest {

    private val r = UpscaleProgressReducer

    private fun entry(pages: Int = 6, mode: Int = EnhancementMode.REMOTE) = r.open(
        chapterId = 7L,
        mangaId = 1L,
        mangaTitle = "Title",
        chapterName = "Ch. 1",
        origin = UpscaleOrigin.READER,
        mode = mode,
        variants = List(pages) { "" },
        configHash = "hash-a",
        pacing = UpscalePacing.SINGLE,
        now = 0L,
    )

    // --- runs ---

    @Test
    fun `contiguous pages with one state are one run`() {
        val pages = listOf(
            PageState.DONE, PageState.DONE, PageState.DONE,
            PageState.WORKING,
            PageState.QUEUED, PageState.QUEUED,
            PageState.FAILED,
            PageState.NONE, PageState.NONE,
        )
        buildStripRuns(pages) shouldBe listOf(
            StripRun(0, 3, PageState.DONE),
            StripRun(3, 1, PageState.WORKING),
            StripRun(4, 2, PageState.QUEUED),
            StripRun(6, 1, PageState.FAILED),
            StripRun(7, 2, PageState.NONE),
        )
    }

    @Test
    fun `runs cover every page exactly once`() {
        val pages = List(200) { if (it % 7 == 0) PageState.FAILED else PageState.DONE }
        val runs = buildStripRuns(pages)
        runs.sumOf { it.length } shouldBe 200
        runs.zipWithNext().all { (a, b) -> a.start + a.length == b.start && a.state != b.state } shouldBe true
    }

    @Test
    fun `no pages, no runs`() {
        buildStripRuns(emptyList()) shouldBe emptyList()
        buildStripRuns(listOf(PageState.SKIPPED)) shouldBe listOf(StripRun(0, 1, PageState.SKIPPED))
    }

    @Test
    fun `counts put in-progress pages with the queued ones and never count skipped as done`() {
        val counts = stripCounts(
            listOf(
                PageState.DONE,
                PageState.SKIPPED,
                PageState.QUEUED,
                PageState.WORKING,
                PageState.FAILED,
                PageState.NONE,
            ),
        )
        counts shouldBe StripCounts(done = 1, queued = 2, working = 1, failed = 1, skipped = 1)
    }

    // --- rail state ---

    @Test
    fun `the rail follows the server only in remote mode`() {
        val offline = ServerState.Offline("10.0.0.2", FailCause.CONNECTION_REFUSED)
        entry().toStripState(ServerState.Ok)!!.rail shouldBe StripRail.ACTIVE
        entry().toStripState(offline)!!.rail shouldBe StripRail.OFFLINE
        entry(mode = EnhancementMode.LOCAL).toStripState(offline)!!.rail shouldBe StripRail.ACTIVE
        val notConfigured = entry().toStripState(ServerState.NotConfigured)!!
        notConfigured.rail shouldBe StripRail.NOT_CONFIGURED
        notConfigured.runs shouldBe emptyList()
    }

    @Test
    fun `no entry or no mode hides the strip`() {
        null.toStripState(ServerState.Ok) shouldBe null
        entry(mode = EnhancementMode.NONE).toStripState(ServerState.Ok) shouldBe null
        entry(pages = 0).toStripState(ServerState.Ok) shouldBe null
    }

    // --- page filter ---

    @Test
    fun `the default filter lists only pages that need attention`() {
        var p = entry(pages = 5)
        p = r.result(p, 0, UpscaleResult.Done(), 1)
        p = r.result(p, 1, UpscaleResult.Failed(FailCause.TIMEOUT), 2)
        p = r.result(p, 2, UpscaleResult.Skipped(SkipReason.TOO_LARGE), 3)
        p = r.queued(p, 3, 4)
        p = r.started(p, 4, 5)
        val rows = p.toRows()
        filterPageRows(rows, PageFilter.NEEDS_ATTENTION).map { it.index } shouldBe listOf(1, 2)
        filterPageRows(rows, PageFilter.DONE).map { it.index } shouldBe listOf(0)
        filterPageRows(rows, PageFilter.QUEUED).map { it.index } shouldBe listOf(3, 4)
        filterPageRows(rows, PageFilter.FAILED).single().failure?.cause shouldBe FailCause.TIMEOUT
        filterPageRows(rows, PageFilter.SKIPPED).map { it.index } shouldBe listOf(2)
    }

    @Test
    fun `a page shrunk by the device carries its effective scale until the settings change`() {
        var p = entry(pages = 2)
        p = r.result(p, 0, UpscaleResult.Done(), 1)
        p = r.limited(p, 0, 1.02f)
        p.toRows()[0].effectiveScale shouldBe 1.02f
        p.toRows()[1].effectiveScale shouldBe null
        r.limited(p, 9, 1.5f) shouldBe p
        r.configChanged(p, "hash-b", 2).limitedScales.isEmpty() shouldBe true
    }

    // --- history helpers ---

    @Test
    fun `a session starts only once something is queued, running or failed`() {
        var p = entry(pages = 3)
        p.hasWorkEvidence() shouldBe false
        // A chapter the cache holds whole writes no row.
        p = r.applyCacheScan(p, done = setOf(0, 1, 2), skipped = emptySet())
        p.hasWorkEvidence() shouldBe false
        r.queued(entry(), 0, 1).hasWorkEvidence() shouldBe true
        r.result(entry(), 0, UpscaleResult.Failed(FailCause.DECODE), 1).hasWorkEvidence() shouldBe true
    }

    @Test
    fun `history counts and the stored error name`() {
        var p = entry(pages = 4)
        p = r.result(p, 0, UpscaleResult.Done(), 1)
        p = r.result(p, 1, UpscaleResult.Skipped(SkipReason.TOO_LARGE), 2)
        p = r.result(p, 2, UpscaleResult.Failed(FailCause.DECODE), 3)
        p = r.result(p, 3, UpscaleResult.Failed(FailCause.TIMEOUT), 4)
        p.historyCounts() shouldBe UpscaleHistoryCounts(total = 4, done = 1, failed = 2, skipped = 1)
        // The latest page's cause, by name.
        p.historyError() shouldBe "TIMEOUT"
        entry().historyError() shouldBe null
    }

    @Test
    fun `counts are written at most every 2 s and only when they moved`() {
        val a = UpscaleHistoryCounts(total = 40, done = 1, failed = 0, skipped = 0)
        val b = a.copy(done = 2)
        shouldFlushHistory(written = a, current = b, writtenAt = 0L, now = 1_999L) shouldBe false
        shouldFlushHistory(written = a, current = b, writtenAt = 0L, now = 2_000L) shouldBe true
        shouldFlushHistory(written = b, current = b, writtenAt = 0L, now = 60_000L) shouldBe false
        shouldFlushHistory(written = null, current = b, writtenAt = 0L, now = 5_000L) shouldBe true
    }

    @Test
    fun `a session ends when its last page settled, not when the reader closed`() {
        val a = UpscaleHistoryCounts(total = 18, done = 17, failed = 0, skipped = 0)
        val b = a.copy(done = 18)
        // The last page finished at 120 s: that is the end.
        val settled = historySettledAt(previous = a, current = b, settledAt = 100_000L, now = 120_000L)
        settled shouldBe 120_000L
        // Reading on for 20 minutes moves nothing: the end stays.
        historySettledAt(previous = b, current = b, settledAt = settled, now = 1_320_000L) shouldBe 120_000L
        // A page that failed or was skipped settles too; a cleared cache moves the counts back.
        historySettledAt(a, a.copy(failed = 1), 0L, 5L) shouldBe 5L
        historySettledAt(a, a.copy(skipped = 1), 0L, 6L) shouldBe 6L
        historySettledAt(b, b.copy(done = 0), 0L, 7L) shouldBe 7L
    }

    @Test
    fun `a settings change is a new session key`() {
        val p = entry()
        p.historyKey() shouldBe HistorySessionKey(UpscaleOrigin.READER, EnhancementMode.REMOTE, "hash-a")
        (r.configChanged(p, "hash-b", 1).historyKey() == p.historyKey()) shouldBe false
    }

    // --- pages never requested (phone retest, bug 4) ---

    @Test
    fun `pages before the reading position with no state are counted and listed as not requested`() {
        var p = r.focused(entry(pages = 6), 3)
        p = r.result(p, 1, UpscaleResult.Done(), 1)
        p = r.result(p, 3, UpscaleResult.Done(), 2)
        val strip = p.toStripState(ServerState.Ok)!!
        // Pages 0 and 2: behind page 3, never asked for. Pages 4 and 5 are still owed.
        strip.counts.notRequested shouldBe 2
        filterPageRows(p.toRows(), PageFilter.NOT_REQUESTED).map { it.index } shouldBe listOf(0, 2)
        // Neither failed nor waiting: the default list leaves them out.
        filterPageRows(p.toRows(), PageFilter.NEEDS_ATTENTION) shouldBe emptyList()
        stripCounts(p.pages) shouldBe stripCounts(p.pages, notRequestedBefore = 0)
        stripCounts(p.pages).notRequested shouldBe 0
    }

    // --- active time of a history row (phone retest, bug 5) ---

    @Test
    fun `active time counts only the spans with work, not the idle gaps`() {
        var t = HistoryActiveTime()
        t = t.advance(active = true, now = 1_000L)
        t = t.advance(active = true, now = 50_000L)
        t = t.advance(active = false, now = 151_000L)
        t.totalAt(1_000_000L) shouldBe 150_000L
        // Twenty minutes of reading later, two more pages.
        t = t.advance(active = true, now = 1_351_000L)
        t.totalAt(1_371_000L) shouldBe 170_000L
        t = t.advance(active = false, now = 1_381_000L)
        t shouldBe HistoryActiveTime(closedMs = 180_000L, since = null)
    }

    @Test
    fun `a session closed while work was open ends its time at the last settled page`() {
        val t = HistoryActiveTime(closedMs = 10_000L).advance(active = true, now = 100_000L)
        t.endedAt(settledAt = 130_000L) shouldBe 40_000L
        // Nothing settled since the span opened: the open span adds nothing.
        t.endedAt(settledAt = 90_000L) shouldBe 10_000L
        HistoryActiveTime(closedMs = 5L).endedAt(settledAt = 99L) shouldBe 5L
    }
}
