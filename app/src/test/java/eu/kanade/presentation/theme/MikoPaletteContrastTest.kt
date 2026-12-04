package eu.kanade.presentation.theme

import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.presentation.core.theme.MikoPalette
import kotlin.math.roundToInt

/** MIKO — R4.1: every text pair of the new and changed roles reaches WCAG AA (4.5:1). */
class MikoPaletteContrastTest {

    // "Original" surfaces from TachiyomiColorScheme.
    private val surfaceLight = 0xFFFFF8F7.toInt()
    private val surfaceDark = 0xFF1A1110.toInt()
    private val surfaceContainerLight = 0xFFF8EBE9.toInt()
    private val inverseSurfaceDark = 0xFFF1DEDC.toInt()
    private val onPrimaryContainerDark = 0xFFFFDAD6.toInt()
    private val black = 0xFF000000.toInt()

    private fun ratio(a: Int, b: Int): Double = (MikoPalette.contrastRatio(a, b) * 100).roundToInt() / 100.0

    private fun assertText(name: String, text: Int, background: Int) {
        withClue("$name: ${ratio(text, background)}:1") {
            (MikoPalette.contrastRatio(text, background) >= MikoPalette.MIN_TEXT_CONTRAST) shouldBe true
        }
    }

    @Test
    fun `the formula matches WCAG at both ends`() {
        ratio(0xFFFFFFFF.toInt(), black) shouldBe 21.0
        ratio(surfaceLight, surfaceLight) shouldBe 1.0
    }

    @Test
    fun `success and warning read on the surface in light, dark and AMOLED`() {
        assertText("success light", MikoPalette.SUCCESS_LIGHT, surfaceLight)
        assertText("warning light", MikoPalette.WARNING_LIGHT, surfaceLight)
        assertText("warning light on toolbar", MikoPalette.WARNING_LIGHT, surfaceContainerLight)
        assertText("success dark", MikoPalette.SUCCESS_DARK, surfaceDark)
        assertText("warning dark", MikoPalette.WARNING_DARK, surfaceDark)
        assertText("success AMOLED", MikoPalette.SUCCESS_DARK, black)
        assertText("warning AMOLED", MikoPalette.WARNING_DARK, black)
    }

    @Test
    fun `each role reads with its on colour and its container pair`() {
        assertText("onSuccess light", MikoPalette.ON_SUCCESS_LIGHT, MikoPalette.SUCCESS_LIGHT)
        assertText("onSuccess dark", MikoPalette.ON_SUCCESS_DARK, MikoPalette.SUCCESS_DARK)
        assertText(
            "onSuccessContainer light",
            MikoPalette.ON_SUCCESS_CONTAINER_LIGHT,
            MikoPalette.SUCCESS_CONTAINER_LIGHT,
        )
        assertText(
            "onSuccessContainer dark",
            MikoPalette.ON_SUCCESS_CONTAINER_DARK,
            MikoPalette.SUCCESS_CONTAINER_DARK,
        )
        assertText("onWarning light", MikoPalette.ON_WARNING_LIGHT, MikoPalette.WARNING_LIGHT)
        assertText("onWarning dark", MikoPalette.ON_WARNING_DARK, MikoPalette.WARNING_DARK)
        assertText(
            "onWarningContainer light",
            MikoPalette.ON_WARNING_CONTAINER_LIGHT,
            MikoPalette.WARNING_CONTAINER_LIGHT,
        )
        assertText(
            "onWarningContainer dark",
            MikoPalette.ON_WARNING_CONTAINER_DARK,
            MikoPalette.WARNING_CONTAINER_DARK,
        )
    }

    @Test
    fun `the four changed dark Original values read`() {
        assertText("error dark", MikoPalette.ERROR_DARK, surfaceDark)
        assertText("onError dark", MikoPalette.ON_ERROR_DARK, MikoPalette.ERROR_DARK)
        assertText("onPrimaryContainer dark", onPrimaryContainerDark, MikoPalette.PRIMARY_CONTAINER_DARK)
        assertText("snackbar action (inversePrimary) dark", MikoPalette.INVERSE_PRIMARY_DARK, inverseSurfaceDark)
    }

    @Test
    fun `the old snackbar action colour is why inversePrimary moved`() {
        val old = MikoPalette.contrastRatio(0xFFC62828.toInt(), inverseSurfaceDark)
        (old < MikoPalette.MIN_TEXT_CONTRAST) shouldBe true
    }

    @Test
    fun `primary and error are no longer the same colour in dark`() {
        (MikoPalette.ERROR_DARK == 0xFFFFB4AB.toInt()) shouldBe false
        (MikoPalette.PRIMARY_CONTAINER_DARK == 0xFF93000A.toInt()) shouldBe false
    }

    @Test
    fun `a tinted colour that loses contrast falls back`() {
        val tooLight = 0xFFB5E3C0.toInt()
        MikoPalette.keepContrast(tooLight, MikoPalette.SUCCESS_LIGHT, surfaceLight) shouldBe MikoPalette.SUCCESS_LIGHT
        MikoPalette.keepContrast(
            MikoPalette.SUCCESS_LIGHT,
            tooLight,
            surfaceLight,
        ) shouldBe MikoPalette.SUCCESS_LIGHT
    }
}
