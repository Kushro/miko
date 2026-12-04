package eu.kanade.presentation.reader.appbars

import eu.kanade.tachiyomi.ui.reader.setting.MIKO_READER_BUTTONS_DEFAULTS
import eu.kanade.tachiyomi.ui.reader.setting.ReaderBottomButton
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * MIKO — §2.5.2 / batch K: the bottom bar labels its buttons whenever each one gets 64 dp.
 */
class ReaderBarActionTest {

    private fun count(
        buttons: Set<ReaderBottomButton>,
        mode: ReadingMode = ReadingMode.RIGHT_TO_LEFT,
        hasWebView: Boolean = true,
        dualPageSplit: Boolean = false,
        doublePages: Boolean = false,
        enhance: Boolean = true,
    ) = readerBottomBarButtonCount(
        // The enhancement button is shown by default (its own preference, F-15).
        enabledButtons = buttons.map { it.value }.toSet() +
            listOfNotNull(ReaderBottomButton.ImageEnhancement.value.takeIf { enhance }),
        hasWebView = hasWebView,
        hasBrowser = true,
        hasShare = true,
        currentReadingMode = mode,
        dualPageSplitEnabled = dualPageSplit,
        doublePages = doublePages,
    )

    @Test
    fun `enhancement and settings are there by default`() {
        assertEquals(2, count(emptySet()))
    }

    @Test
    fun `the enhancement button can be removed, settings stays`() {
        assertEquals(1, count(emptySet(), enhance = false))
    }

    @Test
    fun `the default buttons on a paged chapter`() {
        val defaults = ReaderBottomButton.entries.filter { it.value in ReaderBottomButton.BUTTONS_DEFAULTS }.toSet()

        // Chapters, WebView, crop (pages), page layout, enhancement, settings.
        assertEquals(6, count(defaults))
        // A local chapter has no WebView: five, so labels show.
        assertEquals(5, count(defaults, hasWebView = false))
    }

    @Test
    fun `the strip drops page layout and uses its own crop button`() {
        val defaults = ReaderBottomButton.entries.filter { it.value in ReaderBottomButton.BUTTONS_DEFAULTS }.toSet()

        // Chapters, WebView, enhancement, settings (the webtoon crop button is off by default).
        assertEquals(4, count(defaults, mode = ReadingMode.WEBTOON))
        // Continuous vertical has its crop button on by default.
        assertEquals(5, count(defaults, mode = ReadingMode.CONTINUOUS_VERTICAL))
    }

    @Test
    fun `split double pages hide the layout button and shifting adds one`() {
        val buttons = setOf(ReaderBottomButton.PageLayout)

        assertEquals(3, count(buttons))
        assertEquals(2, count(buttons, dualPageSplit = true))
        assertEquals(4, count(buttons, doublePages = true))
    }

    @Test
    fun `Miko defaults are the four buttons of the mockup in every mode`() {
        val defaults = ReaderBottomButton.entries.filter { it.value in MIKO_READER_BUTTONS_DEFAULTS }.toSet()

        // Chapters, Web, Enhance, Settings.
        assertEquals(4, count(defaults))
        assertEquals(4, count(defaults, mode = ReadingMode.WEBTOON))
        assertEquals(4, count(defaults, mode = ReadingMode.CONTINUOUS_VERTICAL))
    }

    @Test
    fun `labels show whenever every button gets 64 dp`() {
        // A 360 dp phone: five fit (72 dp each), six do not (60 dp).
        assertTrue(readerBarShowsLabels(5, 360f))
        assertFalse(readerBarShowsLabels(6, 360f))
        // A tablet always has room.
        assertTrue(readerBarShowsLabels(8, 800f))
        assertTrue(readerBarShowsLabels(0, 0f))
    }
}
