package tachiyomi.presentation.core.components

import androidx.compose.ui.unit.dp
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — selectable cards: the selected state changes shape and border, and motion can be cut. */
class SelectableCardTokensTest {

    @Test
    fun `selected cards are rounder and have a thicker border`() {
        SelectableCardTokens.corner(selected = false) shouldBe 12.dp
        SelectableCardTokens.corner(selected = true) shouldBe 20.dp
        SelectableCardTokens.border(selected = false) shouldBe 1.dp
        SelectableCardTokens.border(selected = true) shouldBe 2.dp
    }

    @Test
    fun `motion uses the fast and standard tokens`() {
        SelectableCardTokens.stateDurationMs(reducedMotion = false) shouldBe 200
        SelectableCardTokens.badgeDurationMs(reducedMotion = false) shouldBe 100
    }

    @Test
    fun `removed animations cut every change`() {
        SelectableCardTokens.stateDurationMs(reducedMotion = true) shouldBe 0
        SelectableCardTokens.badgeDurationMs(reducedMotion = true) shouldBe 0
    }

    @Test
    fun `cards are at least a touch target tall`() {
        SelectableCardTokens.MinHeight shouldBe 48.dp
    }
}
