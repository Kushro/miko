package eu.kanade.presentation.components

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R4.5: one sheet height, the full window when the height is compact. */
class MikoTabbedSheetTest {

    @Test
    fun `a phone in portrait gets 70 percent`() {
        fixedSheetHeightDp(screenHeightDp = 800, fraction = LIBRARY_SHEET_HEIGHT_FRACTION) shouldBe 560
    }

    @Test
    fun `a compact height takes the whole window`() {
        fixedSheetHeightDp(screenHeightDp = 360, fraction = LIBRARY_SHEET_HEIGHT_FRACTION) shouldBe 360
        fixedSheetHeightDp(screenHeightDp = SHEET_COMPACT_HEIGHT_DP, fraction = 0.7f) shouldBe 336
    }
}
