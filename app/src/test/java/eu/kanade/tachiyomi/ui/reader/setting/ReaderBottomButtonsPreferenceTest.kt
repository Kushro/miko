package eu.kanade.tachiyomi.ui.reader.setting

import eu.kanade.presentation.reader.settings.MapPreferenceStore
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * MIKO — F-15: the image-enhancement bottom button joins "Bottom buttons" without a migration;
 * batch K: the never-set default is the mockup's set.
 */
class ReaderBottomButtonsPreferenceTest {

    private val enhance = ReaderBottomButton.ImageEnhancement.value

    /** Batch K (mockup 07): a never-set install gets Chapters, Web and Enhance (Settings is always there). */
    @Test
    fun `a new install shows the mockup buttons and the enhancement button`() {
        val preferences = ReaderPreferences(MapPreferenceStore())
        preferences.readerBottomButtonsWithEnhance().get() shouldBe MIKO_READER_BUTTONS_DEFAULTS + enhance
        preferences.readerBottomButtonsWithEnhance().get() shouldBe setOf(
            ReaderBottomButton.ViewChapters.value,
            ReaderBottomButton.WebView.value,
            enhance,
        )
    }

    @Test
    fun `a set saved before this version keeps the enhancement button and is not rewritten`() {
        val preferences = ReaderPreferences(MapPreferenceStore())
        val saved = setOf(ReaderBottomButton.ViewChapters.value, ReaderBottomButton.Rotation.value)
        preferences.readerBottomButtons().set(saved)

        preferences.readerBottomButtonsWithEnhance().get() shouldBe saved + enhance
        preferences.readerBottomButtons().get() shouldBe saved
        preferences.readerBarEnhanceButton().isSet() shouldBe false
    }

    @Test
    fun `unticking the button hides it and keeps it out of the inherited set`() {
        val preferences = ReaderPreferences(MapPreferenceStore())
        val combined = preferences.readerBottomButtonsWithEnhance()
        combined.set(setOf(ReaderBottomButton.ViewChapters.value))

        combined.get() shouldBe setOf(ReaderBottomButton.ViewChapters.value)
        preferences.readerBarEnhanceButton().get() shouldBe false
        preferences.readerBottomButtons().get() shouldBe setOf(ReaderBottomButton.ViewChapters.value)

        combined.set(setOf(ReaderBottomButton.ViewChapters.value, enhance))
        preferences.readerBarEnhanceButton().get() shouldBe true
        preferences.readerBottomButtons().get() shouldBe setOf(ReaderBottomButton.ViewChapters.value)
    }

    @Test
    fun `the row keeps the inherited key`() {
        val preferences = ReaderPreferences(MapPreferenceStore())
        preferences.readerBottomButtonsWithEnhance().key() shouldBe "reader_bottom_buttons"
    }
}
