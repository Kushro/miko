package eu.kanade.presentation.reader

import eu.kanade.tachiyomi.util.waifu2x.progress.IndicatorState
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — batch K: the detailed indicator's second line (mockups V18, V19). */
class UpscaleIndicatorLineTest {

    private fun processing(failed: Int) =
        IndicatorState.Processing(done = 12, total = 40, failed = failed, skipped = 0, etaMs = 90_000L)

    @Test
    fun `while enhancing without failures the chapter leads`() {
        detailedLine(processing(0), "falta 1 min 30 s aprox.", "Cap. 333") shouldBe
            "Cap. 333 · falta 1 min 30 s aprox."
    }

    @Test
    fun `failures lead instead, and no chapter means the line as is`() {
        detailedLine(processing(2), "2 con error", "Cap. 333") shouldBe "2 con error"
        detailedLine(processing(0), "falta 1 min", null) shouldBe "falta 1 min"
        detailedLine(IndicatorState.Queued(40), "Esperando", "Cap. 333") shouldBe "Esperando"
    }
}
