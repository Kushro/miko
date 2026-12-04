package eu.kanade.presentation.components

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R4.5: one sheet height, the full window when the height is compact; tabs never cut. */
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

    @Test
    fun `the Spanish tabs fit a phone at font scale 1_3`() {
        // Filtros, Orden, Vista, Grupos, Especial from the phone test screenshot (dp, font 1.3).
        sheetTabsFit(listOf(51f, 48f, 40f, 57f, 69f), availableDp = 363f) shouldBe true
    }

    @Test
    fun `labels too wide for the row fall back to scrolling`() {
        sheetTabsFit(listOf(79f, 74f, 62f, 88f, 106f), availableDp = 363f) shouldBe false
    }

    @Test
    fun `each tab counts its padding`() {
        // 2 x (40 + 16) = 112
        sheetTabsFit(listOf(40f, 40f), availableDp = 112f) shouldBe true
        sheetTabsFit(listOf(40f, 40f), availableDp = 111f) shouldBe false
    }
}
