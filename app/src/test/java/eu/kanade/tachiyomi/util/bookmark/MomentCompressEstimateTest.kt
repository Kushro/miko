package eu.kanade.tachiyomi.util.bookmark

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — F-30: the savings estimate of "Compress captures" (see `MomentCompressEstimate.kt`). */
class MomentCompressEstimateTest {

    @Test
    fun `sample indices spread over the list`() {
        momentCompressSampleIndices(count = 0) shouldBe emptyList()
        momentCompressSampleIndices(count = 3) shouldBe listOf(0, 1, 2)
        momentCompressSampleIndices(count = 9, maxSamples = 5) shouldBe listOf(0, 2, 4, 6, 8)
        momentCompressSampleIndices(count = 100, maxSamples = 1) shouldBe listOf(0)
    }

    @Test
    fun `the sampled ratio is applied to the whole store`() {
        val estimate = estimateMomentCompress(
            totalBytes = 30_000_000,
            samples = listOf(1_000_000L to 600_000L, 3_000_000L to 1_800_000L),
        )!!

        estimate.afterBytes shouldBe 18_000_000L
        estimate.savedBytes shouldBe 12_000_000L
        estimate.isNegligible shouldBe false
    }

    @Test
    fun `a capture that would grow keeps its size`() {
        val estimate = estimateMomentCompress(
            totalBytes = 2_000_000,
            samples = listOf(1_000_000L to 1_200_000L, 1_000_000L to 1_000_000L),
        )!!

        estimate.afterBytes shouldBe 2_000_000L
        estimate.savedBytes shouldBe 0L
        estimate.isNegligible shouldBe true
    }

    @Test
    fun `small savings are negligible`() {
        MomentCompressEstimate(beforeBytes = 10_000_000, afterBytes = 9_800_000).isNegligible shouldBe true
        MomentCompressEstimate(beforeBytes = 500_000, afterBytes = 450_000).isNegligible shouldBe true
    }

    @Test
    fun `nothing sampled gives no estimate`() {
        estimateMomentCompress(totalBytes = 1_000, samples = emptyList()) shouldBe null
        estimateMomentCompress(totalBytes = 0, samples = listOf(10L to 5L)) shouldBe null
    }
}
