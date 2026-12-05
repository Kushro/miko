package eu.kanade.tachiyomi.ui.download

import eu.kanade.tachiyomi.data.download.model.Download
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R4.4: what a queue row says, and where "Undo" puts cancelled downloads back. */
class DownloadQueueRulesTest {

    @Test
    fun `a stopped queue says paused on every row, with progress when known`() {
        downloadRowStatus(Download.State.QUEUE, isQueueRunning = false, downloaded = 0, total = null) shouldBe
            DownloadRowStatus.Paused(0, null)
        downloadRowStatus(Download.State.DOWNLOADING, isQueueRunning = false, downloaded = 3, total = 16) shouldBe
            DownloadRowStatus.Paused(3, 16)
    }

    @Test
    fun `a running queue tells waiting rows from the one downloading`() {
        downloadRowStatus(Download.State.QUEUE, isQueueRunning = true, downloaded = 0, total = null) shouldBe
            DownloadRowStatus.Waiting
        downloadRowStatus(Download.State.DOWNLOADING, isQueueRunning = true, downloaded = 9, total = 16) shouldBe
            DownloadRowStatus.Downloading(9, 16)
    }

    @Test
    fun `an error wins over the queue state`() {
        downloadRowStatus(Download.State.ERROR, isQueueRunning = false, downloaded = 2, total = 10) shouldBe
            DownloadRowStatus.Failed
    }

    @Test
    fun `undo puts a cancelled download back in its place`() {
        val before = listOf("a", "b", "c", "d")
        restoreQueueOrder(before, current = listOf("a", "c", "d"), cancelled = listOf("b")) shouldContainExactly
            before
    }

    @Test
    fun `undo of cancel all brings the whole queue back`() {
        val before = listOf("a", "b", "c")
        restoreQueueOrder(before, current = emptyList(), cancelled = before) shouldContainExactly before
    }

    @Test
    fun `downloads finished meanwhile stay out and new ones stay at the end`() {
        restoreQueueOrder(
            before = listOf("a", "b", "c"),
            current = listOf("c", "x"),
            cancelled = listOf("b"),
        ) shouldContainExactly listOf("b", "c", "x")
    }

    @Test
    fun `the chapter line carries the state after the chapter name`() {
        downloadRowSubtitle("Cap. 329", "Mejorando 4 de 16") shouldBe "Cap. 329 · Mejorando 4 de 16"
        downloadRowSubtitle("Cap. 331", "") shouldBe "Cap. 331"
    }

    @Test
    fun `while enhancing the bar follows the enhanced pages`() {
        enhanceBarProgress(finished = 13, total = 18, max = 1800) shouldBe 1300
        enhanceBarProgress(finished = 0, total = 18, max = 1800) shouldBe 0
        enhanceBarProgress(finished = 25, total = 18, max = 1800) shouldBe 1800
        enhanceBarProgress(finished = 3, total = 0, max = 1800) shouldBe 0
    }
}
