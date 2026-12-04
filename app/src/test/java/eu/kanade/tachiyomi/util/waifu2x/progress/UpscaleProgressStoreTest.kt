package eu.kanade.tachiyomi.util.waifu2x.progress

import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

/**
 * MIKO — the store's handling of a strategy change and of a page that finishes across a rebuild
 * (phone retest of the phase-2 fixes, bug 3). The scope is unconfined, so a rescan runs at once.
 */
class UpscaleProgressStoreTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    /** Pages the fake cache holds, whatever the configuration. */
    private var onDisk: Set<Int> = emptySet()

    private val probe = object : UpscaleCacheProbe {
        override fun scan(mangaId: Long, chapterId: Long, variants: List<String>, configHash: String) =
            UpscaleCacheScan(done = onDisk, skipped = emptySet())

        override fun watchInvalidation(listener: (chapterId: Long?) -> Unit) = Unit
    }

    private val store = UpscaleProgressStore(scope = scope, clock = { 0L }, cacheProbe = probe)

    @AfterEach
    fun tearDown() {
        scope.cancel()
    }

    private fun open(configHash: String = "hash-a", pacing: UpscalePacing = UpscalePacing.SINGLE) =
        store.onChapterOpened(
            chapterId = 7L,
            mangaId = 1L,
            mangaTitle = "Title",
            chapterName = "Ch. 1",
            origin = UpscaleOrigin.READER,
            mode = EnhancementMode.REMOTE,
            variants = List(4) { "" },
            configHash = configHash,
            pacing = pacing,
        )

    private fun pages() = store.snapshot.value.chapters.getValue(7L).pages

    @Test
    fun `a strategy change keeps the page in flight and it still counts`() {
        open()
        store.onPageResult(7L, 0, UpscaleResult.Done())
        store.onPageQueued(7L, 1)
        store.onPageStarted(7L, 1)

        store.onPacingChanged(UpscalePacing.BATCH)
        pages() shouldBe listOf(PageState.DONE, PageState.WORKING, PageState.NONE, PageState.NONE)
        store.snapshot.value.chapters.getValue(7L).pacing shouldBe UpscalePacing.BATCH

        store.onPageResult(7L, 1, UpscaleResult.Done())
        store.onPageSettled(7L, 1)
        pages().count { it == PageState.DONE } shouldBe 2
    }

    @Test
    fun `reopening with the same settings keeps what was done`() {
        open()
        store.onPageResult(7L, 2, UpscaleResult.Done())
        open(pacing = UpscalePacing.BATCH)
        pages()[2] shouldBe PageState.DONE
    }

    @Test
    fun `a page whose result went to a replaced entry is found on disk when its work settles`() {
        open()
        store.onPageQueued(7L, 1)
        store.onPageStarted(7L, 1)
        // The decoder reports the page before writing it; the entry is then rebuilt while the
        // file is still being written, so the rebuild's own scan doesn't see it.
        store.onPageResult(7L, 1, UpscaleResult.Done())
        store.onConfigChanged("hash-b")
        open(configHash = "hash-b")
        pages()[1] shouldBe PageState.NONE

        // The work ends once the file is written: the page is read from the disk again.
        onDisk = setOf(1)
        store.onPageSettled(7L, 1)
        pages()[1] shouldBe PageState.DONE
    }

    @Test
    fun `F-34 remote traffic adds up per chapter and reaches the history counts`() {
        open()
        store.onTraffic(7L, sent = 1_000L, received = 4_000L)
        store.onTraffic(7L, sent = 500L, received = 2_000L)
        // A chapter that is not open records nothing.
        store.onTraffic(99L, sent = 1L, received = 1L)

        val entry = store.snapshot.value.chapters.getValue(7L)
        entry.historyCounts().bytesSent shouldBe 1_500L
        entry.historyCounts().bytesReceived shouldBe 6_000L
        entry.historyCounts().plusTraffic(sent = 10L, received = 20L).bytesSent shouldBe 1_510L
        store.snapshot.value.chapters.containsKey(99L) shouldBe false
    }

    @Test
    fun `batch F an offline server is asked again and recovers without a page`() = runTest {
        val recovering = UpscaleProgressStore(
            scope = backgroundScope,
            clock = { 0L },
            cacheProbe = probe,
            serverProbe = { true },
        )
        recovering.onServerState(ServerState.Offline("192.168.1.43:8282", FailCause.TIMEOUT))

        advanceTimeBy(15_001L)
        runCurrent()

        recovering.snapshot.value.server shouldBe ServerState.Ok
    }

    @Test
    fun `batch F a server still down stays offline`() = runTest {
        val down = UpscaleProgressStore(
            scope = backgroundScope,
            clock = { 0L },
            cacheProbe = probe,
            serverProbe = { false },
        )
        val offline = ServerState.Offline("192.168.1.43:8282", FailCause.TIMEOUT)
        down.onServerState(offline)

        advanceTimeBy(30_001L)
        runCurrent()

        down.snapshot.value.server shouldBe offline
    }
}
