package eu.kanade.presentation.components

import io.kotest.matchers.collections.shouldBeIn
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test
import tachiyomi.presentation.core.components.sliderDescription
import tachiyomi.presentation.core.components.sliderValueForProgress
import tachiyomi.presentation.core.screens.EmptyStateTone
import tachiyomi.presentation.core.screens.emptyStateFace

/** MIKO — R4.2 neutral faces of the empty and error states, R4.8 slider description and progress. */
class EmptyStateTest {

    private val angryOrBroken = listOf("(╬ಠ益ಠ)", " ˙ᯅ˙)", "(╥﹏╥)", "ಥ_ಥ", "Σ(ಠ_ಠ)")

    @Test
    fun `the same screen always shows the same face`() {
        val first = emptyStateFace(EmptyStateTone.EMPTY, "Your library is empty")
        repeat(5) { emptyStateFace(EmptyStateTone.EMPTY, "Your library is empty") shouldBe first }
    }

    @Test
    fun `no tone ever picks an angry, crying or broken face`() {
        val keys = (0 until 200).map { "message $it" }
        EmptyStateTone.entries.forEach { tone ->
            keys.forEach { key -> emptyStateFace(tone, key) shouldNotBe null }
            keys.map { emptyStateFace(tone, it) }.forEach { face ->
                angryOrBroken.forEach { bad -> (face == bad) shouldBe false }
            }
        }
    }

    @Test
    fun `empty and error faces come from their own sets`() {
        emptyStateFace(EmptyStateTone.EMPTY, "x") shouldBeIn listOf("(˘･_･˘)", "(･_･)", "(・ω・)")
        emptyStateFace(EmptyStateTone.ERROR, "x") shouldBeIn listOf("(･o･;)", "(-_-;)", "(・_・;)")
    }

    @Test
    fun `a negative hash still picks a face`() {
        // "polygenelubricants" hashes to Int.MIN_VALUE, where abs() would stay negative.
        emptyStateFace(EmptyStateTone.EMPTY, "polygenelubricants") shouldNotBe null
    }

    @Test
    fun `slider description carries the value for uiautomator`() {
        sliderDescription("Titles per row", "4") shouldBe "Titles per row, 4"
        sliderDescription("Titles per row", "") shouldBe "Titles per row"
    }

    @Test
    fun `set progress from TalkBack lands on a value of the range`() {
        sliderValueForProgress(4.4f, 0..10) shouldBe 4
        sliderValueForProgress(4.6f, 0..10) shouldBe 5
        sliderValueForProgress(-3f, 0..10) shouldBe 0
        sliderValueForProgress(42f, 0..10) shouldBe 10
        sliderValueForProgress(Float.NaN, 0..10) shouldBe 0
    }

    @Test
    fun `set progress respects the step of the range`() {
        sliderValueForProgress(12f, 0..100 step 5) shouldBe 10
        sliderValueForProgress(13f, 0..100 step 5) shouldBe 15
        sliderValueForProgress(-20f, -50..50 step 25) shouldBe -25
        sliderValueForProgress(99f, 0..100 step 5) shouldBe 100
    }
}
