package eu.kanade.presentation.reader.settings

import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — selectable cards: the corner grid is laid out like the screen and covers every corner. */
class IndicatorCornerCardsTest {

    @Test
    fun `top corners are the first row, start before end`() {
        IndicatorCornerRows[0] shouldBe listOf(CORNER_TOP_START, CORNER_TOP_END)
        IndicatorCornerRows[1] shouldBe listOf(CORNER_BOTTOM_START, CORNER_BOTTOM_END)
    }

    @Test
    fun `every stored corner value appears exactly once`() {
        IndicatorCornerRows.flatten() shouldContainExactlyInAnyOrder listOf(0, 1, 2, 3)
    }

    @Test
    fun `the values match the stored preference`() {
        CORNER_BOTTOM_START shouldBe 0
        CORNER_BOTTOM_END shouldBe 1
        CORNER_TOP_START shouldBe 2
        CORNER_TOP_END shouldBe 3
    }
}
