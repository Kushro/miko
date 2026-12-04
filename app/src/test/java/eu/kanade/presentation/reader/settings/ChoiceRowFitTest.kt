package eu.kanade.presentation.reader.settings

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R2.6: connected choice labels wrap whole words or the options stack. */
class ChoiceRowFitTest {

    // Every character is 10 px wide, spaces included.
    private val measure: (String) -> Int = { it.length * 10 }

    @Test
    fun `a short label takes one line`() {
        ChoiceRowFit.linesNeeded("En lotes", 100, measure) shouldBe 1
    }

    @Test
    fun `a long label wraps at spaces`() {
        // "En este" = 70, "dispositivo" = 110.
        ChoiceRowFit.linesNeeded("En este dispositivo", 120, measure) shouldBe 2
        ChoiceRowFit.linesNeeded("En este dispositivo", 190, measure) shouldBe 1
    }

    @Test
    fun `a word wider than the segment does not fit`() {
        // "dispositivo" must never be cut: a 360 dp phone at 1.3x font leaves too little room.
        ChoiceRowFit.linesNeeded("En este dispositivo", 100, measure) shouldBe null
        ChoiceRowFit.fits(listOf("No mejorar", "En este dispositivo", "En mi servidor"), 100, 2, measure) shouldBe false
    }

    @Test
    fun `labels needing three lines do not fit side by side`() {
        ChoiceRowFit.linesNeeded("En mi propio servidor", 80, measure) shouldBe 3
        ChoiceRowFit.fits(listOf("En mi propio servidor"), 80, 2, measure) shouldBe false
    }

    @Test
    fun `labels that wrap into two lines fit`() {
        ChoiceRowFit.fits(listOf("No mejorar", "En este dispositivo", "En mi servidor"), 120, 2, measure) shouldBe true
        ChoiceRowFit.fits(listOf("La imagen", "El enlace"), 90, 2, measure) shouldBe true
    }
}
