package eu.kanade.tachiyomi.util.waifu2x

import eu.kanade.tachiyomi.util.waifu2x.LocalUpscaleSizing.Plan
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — the scale each on-device model really runs at, and the reader's "Final size" rule. */
class LocalUpscaleRulesTest {

    @Test
    fun `models with only 2x networks always run at 2x`() {
        for (model in listOf(UpscaleModels.REAL_CUGAN_NOSE, UpscaleModels.WAIFU2X, UpscaleModels.WAIFU2X_FAST)) {
            for (stored in 1..4) UpscaleModels.effectiveScale(model, stored) shouldBe 2
        }
    }

    @Test
    fun `Real-CUGAN Pro has no 4x`() {
        UpscaleModels.effectiveScale(UpscaleModels.REAL_CUGAN_PRO, 2) shouldBe 2
        UpscaleModels.effectiveScale(UpscaleModels.REAL_CUGAN_PRO, 3) shouldBe 3
        UpscaleModels.effectiveScale(UpscaleModels.REAL_CUGAN_PRO, 4) shouldBe 3
    }

    @Test
    fun `Real-CUGAN SE and Real-ESRGAN keep 2x to 4x`() {
        for (model in listOf(UpscaleModels.REAL_CUGAN_SE, UpscaleModels.REAL_ESRGAN)) {
            UpscaleModels.effectiveScale(model, 2) shouldBe 2
            UpscaleModels.effectiveScale(model, 3) shouldBe 3
            UpscaleModels.effectiveScale(model, 4) shouldBe 4
            UpscaleModels.effectiveScale(model, 1) shouldBe 2
        }
    }

    @Test
    fun `an unknown model index falls back like Real-CUGAN SE`() {
        UpscaleModels.effectiveScale(99, 4) shouldBe 4
    }

    @Test
    fun `no final size means the page runs as it is`() {
        LocalUpscaleSizing.plan(700, 12000, 2, 0, 0) shouldBe Plan.AsIs
    }

    @Test
    fun `a page that fits after upscaling runs as it is`() {
        LocalUpscaleSizing.plan(800, 800, 2, 1600, 1600) shouldBe Plan.AsIs
    }

    @Test
    fun `a page whose result would overflow the box is shrunk first`() {
        // The test cover: 883 x 1280 at 2x would be 1766 x 2560.
        LocalUpscaleSizing.plan(883, 1280, 2, 1600, 1600) shouldBe Plan.Prescale(552, 800)
    }

    @Test
    fun `a long-strip page taller than the box is skipped`() {
        // What the final retest's reader chapter was made of: 0 of 16 enhanced.
        LocalUpscaleSizing.plan(720, 8000, 2, 1600, 1600) shouldBe Plan.TooLarge
    }

    @Test
    fun `a zero side means no limit on that side`() {
        LocalUpscaleSizing.plan(720, 8000, 2, 1600, 0) shouldBe Plan.AsIs
        LocalUpscaleSizing.plan(900, 8000, 2, 1600, 0) shouldBe Plan.Prescale(800, 7111)
        LocalUpscaleSizing.plan(1700, 800, 2, 1600, 0) shouldBe Plan.TooLarge
    }

    @Test
    fun `a page exactly at the box edge is not skipped`() {
        LocalUpscaleSizing.plan(1600, 1600, 2, 1600, 1600) shouldBe Plan.Prescale(800, 800)
    }
}
