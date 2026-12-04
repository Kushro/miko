package eu.kanade.presentation.util

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.util.Locale

/** MIKO — batch G: numbers follow the app's language, not the device's. */
class MikoNumberFormatTest {

    private val spanish = Locale.forLanguageTag("es")

    @Test
    fun `decimals use the language's separator`() {
        formatDecimal(3.5, locale = spanish) shouldBe "3,5"
        formatDecimal(3.5, locale = Locale.ENGLISH) shouldBe "3.5"
        formatDecimal(1.016, digits = 2, locale = spanish) shouldBe "1,02"
    }

    @Test
    fun `sizes pick the unit and keep one decimal`() {
        formatFileSize(33_764_147L, locale = spanish) shouldBe "32,2 MB"
        formatFileSize(2_048L, locale = spanish) shouldBe "2,0 KB"
        formatFileSize(512L, locale = spanish) shouldBe "512 B"
    }

    @Test
    fun `batch H numbers follow the language of the texts, not the region`() {
        numberLocale(Locale.forLanguageTag("es-US")).language shouldBe "es"
        formatDecimal(3.5, locale = numberLocale(Locale.forLanguageTag("es-US"))) shouldBe "3,5"
    }
}
