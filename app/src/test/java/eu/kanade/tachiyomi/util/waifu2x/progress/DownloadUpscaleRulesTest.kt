package eu.kanade.tachiyomi.util.waifu2x.progress

import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import org.junit.jupiter.api.Test

/** MIKO — R2.5: enhancement while downloading, made visible (design 2.4.6). */
class DownloadUpscaleRulesTest {

    private val r = UpscaleProgressReducer
    private val rules = DownloadUpscaleRules

    private fun entry(pages: Int = 4, origin: UpscaleOrigin = UpscaleOrigin.DOWNLOAD) = r.open(
        chapterId = 9L,
        mangaId = 1L,
        mangaTitle = "Title",
        chapterName = "Ch. 9",
        origin = origin,
        mode = EnhancementMode.REMOTE,
        variants = List(pages) { "" },
        configHash = "hash-a",
        pacing = UpscalePacing.SINGLE,
        now = 0L,
    )

    private fun ChapterUpscaleProgress.finish(page: Int, result: UpscaleResult) =
        r.result(r.started(this, page, 1), page, result, 2)

    // --- the queue row's phase ---

    @Test
    fun `no entry or a reader entry keeps the plain count`() {
        rules.phase(null) shouldBe null
        rules.phase(entry(origin = UpscaleOrigin.READER)) shouldBe null
    }

    @Test
    fun `pages still arriving read as downloading`() {
        var p = entry()
        p = r.started(p, 0, 1)
        p = p.finish(1, UpscaleResult.Done())
        rules.phase(p) shouldBe DownloadEnhancePhase.Downloading(downloaded = 2, total = 4)
    }

    @Test
    fun `once every page is on disk the phase is enhancing with its failures`() {
        var p = entry()
        p = p.finish(0, UpscaleResult.Done())
        p = p.finish(1, UpscaleResult.Failed(FailCause.TIMEOUT))
        p = r.started(p, 2, 1)
        p = r.queued(p, 3, 1)
        rules.phase(p) shouldBe DownloadEnhancePhase.Enhancing(finished = 2, total = 4, failed = 1)
    }

    @Test
    fun `skipped pages count as finished`() {
        var p = entry(pages = 2)
        p = p.finish(0, UpscaleResult.Skipped(SkipReason.TOO_LARGE))
        p = p.finish(1, UpscaleResult.Done())
        rules.phase(p) shouldBe DownloadEnhancePhase.Enhancing(finished = 2, total = 2, failed = 0)
    }

    // --- record and marker ---

    @Test
    fun `a clean download is fully enhanced and may be marked`() {
        var p = entry(pages = 3)
        p = p.finish(0, UpscaleResult.Done())
        p = p.finish(1, UpscaleResult.Skipped(SkipReason.TOO_LARGE))
        p = p.finish(2, UpscaleResult.Done())
        val record = rules.record(p, at = 5L)
        record shouldBe DownloadEnhancementRecord(
            chapterId = 9L,
            total = 3,
            done = 2,
            skipped = 1,
            failed = 0,
            cause = null,
            at = 5L,
        )
        record.isFullyEnhanced shouldBe true
        rules.mayWriteMarker(p) shouldBe true
    }

    @Test
    fun `a failed page blocks the marker and the record keeps the main cause`() {
        var p = entry()
        p = p.finish(0, UpscaleResult.Failed(FailCause.CONNECTION_REFUSED))
        p = p.finish(1, UpscaleResult.Failed(FailCause.CONNECTION_REFUSED))
        p = p.finish(2, UpscaleResult.Failed(FailCause.DECODE))
        p = p.finish(3, UpscaleResult.Done())
        rules.mayWriteMarker(p) shouldBe false
        val record = rules.record(p, at = 1L)
        record.failed shouldBe 3
        record.failCause shouldBe FailCause.CONNECTION_REFUSED
        record.isFullyEnhanced shouldBe false
    }

    @Test
    fun `a page that never reached the enhancer counts as not enhanced`() {
        var p = entry(pages = 2)
        p = p.finish(0, UpscaleResult.Done())
        rules.mayWriteMarker(p) shouldBe false
        rules.record(p, at = 1L).failed shouldBe 1
    }

    @Test
    fun `without an entry the marker is written as before`() {
        rules.mayWriteMarker(null) shouldBe true
    }

    // --- the reader's notice ---

    private fun record(failed: Int = 0, cause: FailCause? = null) = DownloadEnhancementRecord(
        chapterId = 9L,
        total = 4,
        done = 4 - failed,
        skipped = 0,
        failed = failed,
        cause = cause?.name,
        at = 0L,
    )

    // --- split tall pages (phone test 8: only __001 of each page was enhanced) ---

    @Test
    fun `every part of a split page is enhanced, in order`() {
        val listing = listOf("002.jpg", "001__003.jpg", "001__001.jpg", "0010.jpg", "001.tmp", "001__002.jpg", "001__004.jpg")
        rules.pageFiles(listing, "001") shouldBe listOf("001__001.jpg", "001__002.jpg", "001__003.jpg", "001__004.jpg")
        rules.pageFiles(listing, "002") shouldBe listOf("002.jpg")
        rules.pageFiles(listing, "003") shouldBe emptyList()
    }

    @Test
    fun `enhance now counts pages like the download, not files`() {
        val files = listOf("001__001.jpg", "001__002.jpg", "002.jpg", "003__001.webp", "003__002.webp", "credits.png")
        rules.groupByPage(files) shouldBe listOf(
            listOf("001__001.jpg", "001__002.jpg"),
            listOf("002.jpg"),
            listOf("003__001.webp", "003__002.webp"),
            listOf("credits.png"),
        )
    }

    @Test
    fun `a page is enhanced only when every part is`() {
        val done = UpscaleResult.Done()
        val tooLarge = UpscaleResult.Skipped(SkipReason.TOO_LARGE)
        val timeout = UpscaleResult.Failed(FailCause.TIMEOUT)
        rules.pageResult(listOf(done, done, done, done)) shouldBe UpscaleResult.Done()
        rules.pageResult(listOf(done, timeout)) shouldBe timeout
        rules.pageResult(listOf(done, tooLarge, timeout)) shouldBe timeout
        // A part left as it was (too large) never makes the page "enhanced"
        rules.pageResult(listOf(done, tooLarge)) shouldBe tooLarge
        rules.pageResult(emptyList()).shouldBeInstanceOf<UpscaleResult.Failed>()
    }

    @Test
    fun `a split page with one part failed blocks the marker and the badge`() {
        var p = entry(pages = 2)
        p = p.finish(0, rules.pageResult(listOf(UpscaleResult.Done(), UpscaleResult.Done())))
        p = p.finish(1, rules.pageResult(listOf(UpscaleResult.Done(), UpscaleResult.Failed(FailCause.SERVER_ERROR))))
        rules.mayWriteMarker(p) shouldBe false
        val record = rules.record(p, at = 1L)
        record.done shouldBe 1
        record.failed shouldBe 1
        record.isFullyEnhanced shouldBe false
    }

    @Test
    fun `a split page with a part skipped by the size limit may be marked but is not counted as done`() {
        var p = entry(pages = 1)
        p = p.finish(0, rules.pageResult(listOf(UpscaleResult.Done(), UpscaleResult.Skipped(SkipReason.TOO_LARGE))))
        rules.mayWriteMarker(p) shouldBe true
        val record = rules.record(p, at = 1L)
        record.done shouldBe 0
        record.skipped shouldBe 1
        record.isFullyEnhanced shouldBe true
    }

    // --- the reader's notice ---

    @Test
    fun `the notice never shares the indicator's corner or the page number`() {
        // Indicator at the bottom (0 start, 1 end): the notice goes to the top.
        rules.noticeAtTop(0) shouldBe true
        rules.noticeAtTop(1) shouldBe true
        // Indicator at the top: the notice goes to the bottom, above the page number.
        rules.noticeAtTop(2) shouldBe false
        rules.noticeAtTop(3) shouldBe false
    }

    @Test
    fun `no notice unless only-when-downloading is on with a mode`() {
        rules.notice(false, true, downloaded = true, record = null, hasMarker = false) shouldBe null
        rules.notice(true, false, downloaded = true, record = null, hasMarker = false) shouldBe null
    }

    @Test
    fun `a chapter read from the source says only downloads are enhanced`() {
        rules.notice(true, true, downloaded = false, record = null, hasMarker = false) shouldBe
            DownloadEnhanceNotice.NotDownloaded
    }

    @Test
    fun `a download without record or marker was not enhanced`() {
        rules.notice(true, true, downloaded = true, record = null, hasMarker = false) shouldBe
            DownloadEnhanceNotice.NotEnhanced
    }

    @Test
    fun `a marker from an older build counts as enhanced`() {
        rules.notice(true, true, downloaded = true, record = null, hasMarker = true) shouldBe null
    }

    @Test
    fun `a record with failures explains how many and why`() {
        val notice = rules.notice(true, true, true, record(failed = 2, cause = FailCause.TIMEOUT), hasMarker = false)
        notice.shouldBeInstanceOf<DownloadEnhanceNotice.Partial>()
        notice shouldBe DownloadEnhanceNotice.Partial(failed = 2, total = 4, cause = FailCause.TIMEOUT)
    }

    @Test
    fun `a fully enhanced record says nothing`() {
        rules.notice(true, true, true, record(), hasMarker = false) shouldBe null
    }

    // --- the persisted records ---

    @Test
    fun `records survive a round trip and garbage decodes to nothing`() {
        val records = mapOf(9L to record(failed = 1, cause = FailCause.DECODE))
        rules.decode(rules.encode(records)) shouldBe records
        rules.decode("") shouldBe emptyMap()
        rules.decode("{not json") shouldBe emptyMap()
    }

    @Test
    fun `an unknown cause name reads as no cause`() {
        record().copy(cause = "SOMETHING_NEW").failCause shouldBe null
    }

    @Test
    fun `put replaces a chapter and drops the oldest past the limit`() {
        val a = record().copy(chapterId = 1L, at = 1L)
        val b = record().copy(chapterId = 2L, at = 2L)
        val c = record().copy(chapterId = 3L, at = 3L)
        var map = rules.put(emptyMap(), a, max = 2)
        map = rules.put(map, b, max = 2)
        map = rules.put(map, a.copy(at = 4L), max = 2)
        map.keys shouldBe setOf(1L, 2L)
        map = rules.put(map, c, max = 2)
        map.keys shouldBe setOf(1L, 3L)
    }

    // --- the store keeps reader and download entries apart ---

    private class CountingProbe : UpscaleCacheProbe {
        var scans = 0
        override fun scan(
            mangaId: Long,
            chapterId: Long,
            variants: List<String>,
            configHash: String,
        ): UpscaleCacheScan {
            scans++
            return UpscaleCacheScan(done = variants.indices.toSet(), skipped = emptySet())
        }

        override fun watchInvalidation(listener: (chapterId: Long?) -> Unit) = Unit
    }

    private fun withStore(block: (UpscaleProgressStore, CountingProbe) -> Unit) {
        val scope = CoroutineScope(Job() + Dispatchers.Unconfined)
        val probe = CountingProbe()
        try {
            block(UpscaleProgressStore(scope = scope, clock = { 0L }, cacheProbe = probe), probe)
        } finally {
            scope.cancel()
        }
    }

    private fun UpscaleProgressStore.openDownload(chapterId: Long = 9L) = onChapterOpened(
        chapterId = chapterId,
        mangaId = 1L,
        mangaTitle = "Title",
        chapterName = "Ch. 9",
        origin = UpscaleOrigin.DOWNLOAD,
        mode = EnhancementMode.REMOTE,
        variants = List(3) { "" },
        configHash = "hash-a",
        pacing = UpscalePacing.SINGLE,
    )

    @Test
    fun `a download entry is not filled from the reader's cache`() = withStore { store, probe ->
        store.openDownload()
        probe.scans shouldBe 0
        store.snapshot.value.chapters.getValue(9L).pages shouldBe List(3) { PageState.NONE }
        store.snapshot.value.activeChapterId shouldBe null
    }

    @Test
    fun `the reader cannot evict a download entry`() = withStore { store, _ ->
        store.openDownload()
        store.onChapterClosed(9L, UpscaleOrigin.READER)
        (9L in store.snapshot.value.chapters) shouldBe true
        store.onChapterClosed(9L, UpscaleOrigin.DOWNLOAD)
        (9L in store.snapshot.value.chapters) shouldBe false
    }

    @Test
    fun `settings, cache and queue events of the reader leave a download alone`() = withStore { store, probe ->
        store.openDownload()
        store.onPageStarted(9L, 0)
        store.onPageResult(9L, 0, UpscaleResult.Done())
        store.onPageQueued(9L, 1)
        store.onConfigChanged("hash-b")
        store.onCacheInvalidated(null)
        store.onQueueDropped()
        val entry = store.snapshot.value.chapters.getValue(9L)
        entry.pages shouldBe listOf(PageState.DONE, PageState.QUEUED, PageState.NONE)
        entry.configHash shouldBe "hash-a"
        probe.scans shouldBe 0
    }

    // --- "Enhance now" on a partly enhanced download (phone retest, bug 2) ---

    private fun record(done: Int, failed: Int, total: Int = 16) = DownloadEnhancementRecord(
        chapterId = 9L,
        total = total,
        done = done,
        skipped = 0,
        failed = failed,
        cause = if (failed > 0) FailCause.TIMEOUT.name else null,
        at = 1L,
    )

    private val names = listOf("001__001.jpg", "001__002.jpg", "002.jpg", "003.jpg")

    @Test
    fun `the list of enhanced files decides, part by part`() {
        val enhanced = rules.alreadyEnhanced(
            names = names,
            manifest = setOf("001__001.jpg", "003.jpg", "gone.jpg"),
            hasMarker = false,
            record = record(done = 1, failed = 2),
            widthOf = { error("the list is enough") },
        )
        enhanced shouldBe setOf("001__001.jpg", "003.jpg")
        // What "Enhance now" still sends: part 2 of page 1, and page 2.
        names.filterNot { it in enhanced } shouldBe listOf("001__002.jpg", "002.jpg")
    }

    @Test
    fun `the marker means every file is enhanced`() {
        rules.alreadyEnhanced(names, manifest = null, hasMarker = true, record = null) { null } shouldBe names.toSet()
    }

    @Test
    fun `without a list or a record, or with nothing enhanced, every file is an original`() {
        rules.alreadyEnhanced(names, manifest = null, hasMarker = false, record = null) { 1800 } shouldBe emptySet()
        rules.alreadyEnhanced(names, null, false, record(done = 0, failed = 16)) { 1800 } shouldBe emptySet()
    }

    @Test
    fun `a record enhanced in full whose marker went missing keeps every file`() {
        rules.alreadyEnhanced(names, null, false, record(done = 16, failed = 0)) { 900 } shouldBe names.toSet()
    }

    @Test
    fun `a partial download without a list is decided by width, never upscaling a file twice`() {
        // Ch. 333 as the phone left it: parts at 900 (original) and 1800 (2×), the credits page
        // 1532 wide as an original.
        val widths = mapOf(
            "001__001.jpg" to 1800,
            "001__002.jpg" to 900,
            "002.jpg" to 1800,
            "016.jpg" to 1532,
            "017.jpg" to null,
        )
        val enhanced = rules.alreadyEnhanced(widths.keys.toList(), null, false, record(done = 13, failed = 3)) { widths[it] }
        // The credits page and an unreadable file stay as they are: the safe side.
        enhanced shouldBe setOf("001__001.jpg", "002.jpg", "016.jpg", "017.jpg")
        rules.enhancedByWidth(mapOf("a.jpg" to null)) shouldBe setOf("a.jpg")
        rules.enhancedByWidth(emptyMap()) shouldBe emptySet()
    }

    @Test
    fun `the list of enhanced files reads back what was written`() {
        val text = rules.encodeEnhancedFiles(setOf("002.jpg", "001__001.jpg"))
        text shouldBe "001__001.jpg\n002.jpg\n"
        rules.parseEnhancedFiles(text) shouldBe setOf("001__001.jpg", "002.jpg")
        rules.parseEnhancedFiles(" 003.jpg \r\n\n") shouldBe setOf("003.jpg")
        rules.parseEnhancedFiles("") shouldBe emptySet()
    }

    @Test
    fun `a page whose parts were all enhanced before is a cache hit`() {
        val before = UpscaleResult.Done(cacheHit = true)
        rules.pageResult(listOf(before, before)) shouldBe UpscaleResult.Done(cacheHit = true)
        rules.pageResult(listOf(before, UpscaleResult.Done())) shouldBe UpscaleResult.Done(cacheHit = false)
    }
}
