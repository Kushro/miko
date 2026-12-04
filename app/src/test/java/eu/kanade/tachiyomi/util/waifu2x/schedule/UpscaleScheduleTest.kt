package eu.kanade.tachiyomi.util.waifu2x.schedule

import eu.kanade.tachiyomi.util.waifu2x.progress.PageState
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R2.8: the order in which the enhancer works while the reader is open. */
class UpscaleScheduleTest {

    private val s = UpscaleSchedule

    private fun order(pages: IntRange, target: Int): List<Int> = pages.sortedBy { s.rank(it, target) }

    @Test
    fun `the current page comes first, then the pages ahead in reading order`() {
        order(0..9, target = 4) shouldBe listOf(4, 5, 6, 7, 8, 9, 3, 2, 1, 0)
    }

    @Test
    fun `a page far ahead still outranks the page just behind`() {
        (s.rank(page = 40, target = 4) < s.rank(page = 3, target = 4)) shouldBe true
    }

    @Test
    fun `behind the current page, the nearest comes first`() {
        (s.rank(page = 3, target = 4) < s.rank(page = 2, target = 4)) shouldBe true
    }

    @Test
    fun `at the first page the order is plain reading order`() {
        order(0..5, target = 0) shouldBe listOf(0, 1, 2, 3, 4, 5)
    }

    @Test
    fun `only pages more than two behind are cancelled`() {
        s.isFarBehind(page = 10, target = 10) shouldBe false
        s.isFarBehind(page = 12, target = 10) shouldBe false
        s.isFarBehind(page = 9, target = 10) shouldBe false
        s.isFarBehind(page = 8, target = 10) shouldBe false
        s.isFarBehind(page = 7, target = 10) shouldBe true
        s.isFarBehind(page = 0, target = 10) shouldBe true
    }

    @Test
    fun `nothing is cancelled near the start of a chapter`() {
        (0..5).none { s.isFarBehind(it, target = 1) } shouldBe true
    }

    @Test
    fun `only the focused page may send its own request`() {
        s.holderMayRequest(isFocused = true) shouldBe true
        s.holderMayRequest(isFocused = false) shouldBe false
    }

    // --- hardware bitmaps for enhanced pages ---

    private fun hw(
        width: Int = 1600,
        height: Int = 16_000,
        limit: Int = 16_384,
        userThreshold: Int = 2048,
        unsupported: Boolean = false,
    ) = s.enhancedMayUseHardware(
        width = width,
        height = height,
        deviceTextureLimit = limit,
        userThreshold = userThreshold,
        safeDefaultThreshold = 2048,
        hardwareUnsupported = unsupported,
    )

    @Test
    fun `an enhanced long-strip page within the texture limit becomes a hardware bitmap`() {
        hw() shouldBe true
    }

    @Test
    fun `a page over the texture limit stays a software bitmap`() {
        hw(height = 20_000) shouldBe false
        hw(width = 17_000, height = 800) shouldBe false
    }

    @Test
    fun `a user who lowered the threshold keeps software bitmaps`() {
        hw(userThreshold = 1024) shouldBe false
    }

    @Test
    fun `a user who raised the threshold still gets hardware bitmaps`() {
        hw(userThreshold = 8192) shouldBe true
    }

    @Test
    fun `finished or running pages are not queued again on a page change`() {
        s.shouldQueue(PageState.DONE) shouldBe false
        s.shouldQueue(PageState.SKIPPED) shouldBe false
        s.shouldQueue(PageState.WORKING) shouldBe false
    }

    @Test
    fun `pages without a state, failed ones and pages of a chapter without an entry are queued`() {
        s.shouldQueue(PageState.NONE) shouldBe true
        s.shouldQueue(PageState.FAILED) shouldBe true
        // Queued: the enhancer drops the duplicate, and a stale slot can't block the page.
        s.shouldQueue(PageState.QUEUED) shouldBe true
        s.shouldQueue(null) shouldBe true
    }

    @Test
    fun `devices without working hardware bitmaps never get one`() {
        hw(unsupported = true) shouldBe false
    }

    @Test
    fun `an empty bitmap never becomes a hardware one`() {
        hw(width = 0) shouldBe false
    }
}
