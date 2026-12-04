package eu.kanade.tachiyomi.util.waifu2x

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — L19: the output-limit rule for the enhancement server, at the scales it may report. */
class RemoteUpscaleSizingTest {

    private val limit = 16383

    @Test
    fun `the 900 x 16000 page of the phone retest is skipped once the server says 2x or more`() {
        for (scale in 2..4) RemoteUpscaleSizing.isWorthEnhancing(900, 16000, scale, limit) shouldBe false
    }

    @Test
    fun `a 1x server still gets the same page, which fits as it is`() {
        RemoteUpscaleSizing.isWorthEnhancing(900, 16000, 1, limit) shouldBe true
    }

    @Test
    fun `without the server's scale only what no scale can help is skipped`() {
        RemoteUpscaleSizing.isWorthEnhancing(900, 16000, null, limit) shouldBe true
        RemoteUpscaleSizing.isWorthEnhancing(900, 20000, null, limit) shouldBe false
        RemoteUpscaleSizing.isWorthEnhancing(900, 20000, 1, limit) shouldBe false
    }

    @Test
    fun `the 1_5x minimum decides at every upscaling scale`() {
        // 16383 / 10000 = 1.64x is kept; 16383 / 11000 = 1.49x is not
        for (scale in 2..4) {
            RemoteUpscaleSizing.isWorthEnhancing(900, 10000, scale, limit) shouldBe true
            RemoteUpscaleSizing.isWorthEnhancing(900, 11000, scale, limit) shouldBe false
        }
    }

    @Test
    fun `ordinary pages and pages of unknown size are always sent`() {
        for (scale in listOf(null, 1, 2, 4)) {
            RemoteUpscaleSizing.isWorthEnhancing(900, 1300, scale, limit) shouldBe true
            RemoteUpscaleSizing.isWorthEnhancing(0, 0, scale, limit) shouldBe true
        }
        RemoteUpscaleSizing.isWorthEnhancing(900, 16000, 0, limit) shouldBe true
    }

    @Test
    fun `status is asked only when the answer depends on the scale`() {
        RemoteUpscaleSizing.dependsOnScale(900, 1300, limit) shouldBe false
        RemoteUpscaleSizing.dependsOnScale(900, 16000, limit) shouldBe true
        RemoteUpscaleSizing.dependsOnScale(900, 20000, limit) shouldBe false
        RemoteUpscaleSizing.dependsOnScale(0, 0, limit) shouldBe false
    }

    @Test
    fun `the status scale is read as a whole factor`() {
        RemoteUpscaleSizing.parseServerScale(2) shouldBe 2
        RemoteUpscaleSizing.parseServerScale(4.0) shouldBe 4
        RemoteUpscaleSizing.parseServerScale("2") shouldBe 2
        RemoteUpscaleSizing.parseServerScale("4x") shouldBe 4
        RemoteUpscaleSizing.parseServerScale(" x3 ") shouldBe 3
    }

    @Test
    fun `an absent or odd status scale counts as unknown`() {
        RemoteUpscaleSizing.parseServerScale(null) shouldBe null
        RemoteUpscaleSizing.parseServerScale("auto") shouldBe null
        RemoteUpscaleSizing.parseServerScale(0) shouldBe null
        RemoteUpscaleSizing.parseServerScale(0.5) shouldBe null
        RemoteUpscaleSizing.parseServerScale(100) shouldBe null
        RemoteUpscaleSizing.parseServerScale(true) shouldBe null
    }
}
