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
}
