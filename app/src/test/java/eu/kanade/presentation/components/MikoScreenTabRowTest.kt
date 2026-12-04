package eu.kanade.presentation.components

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — F-07: the Explore tabs scroll only when a label would be cut. */
class MikoScreenTabRowTest {

    @Test
    fun `labels that fit an equal share keep the fixed row`() {
        // 4 tabs on an 800 dp tablet: 200 dp each.
        screenTabsFit(listOf(60f, 40f, 90f, 70f), availableDp = 800f) shouldBe true
    }

    @Test
    fun `one label too wide for its share makes the row scroll`() {
        // 4 tabs on a 411 dp phone: ~103 dp each; "Extensiones" at 1.3 needs ~110 dp with padding.
        screenTabsFit(listOf(60f, 40f, 78f, 70f), availableDp = 411f) shouldBe false
    }

    @Test
    fun `no tabs always fit`() {
        screenTabsFit(emptyList(), availableDp = 100f) shouldBe true
    }
}
