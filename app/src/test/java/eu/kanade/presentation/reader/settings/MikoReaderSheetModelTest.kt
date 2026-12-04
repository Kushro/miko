package eu.kanade.presentation.reader.settings

import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * MIKO — R3.1: the reader quick sheet's scope control, mode mapping, entry points and height rule.
 */
class MikoReaderSheetModelTest {

    private class Recorder {
        val seriesModes = mutableListOf<ReadingMode>()
        val seriesOrientations = mutableListOf<ReaderOrientation>()
    }

    private fun writer(preferences: ReaderPreferences, recorder: Recorder) = ReaderSheetWriter(
        preferences = preferences,
        onChangeSeriesMode = { recorder.seriesModes += it },
        onChangeSeriesOrientation = { recorder.seriesOrientations += it },
    )

    @Test
    fun `this series writes the series and leaves the defaults alone`() {
        val preferences = ReaderPreferences(MapPreferenceStore())
        val defaultMode = preferences.defaultReadingMode().get()
        val defaultOrientation = preferences.defaultOrientationType().get()
        val recorder = Recorder()

        writer(preferences, recorder).setReadingMode(ReaderSheetScope.SERIES, ReadingMode.WEBTOON)
        writer(preferences, recorder).setOrientation(ReaderSheetScope.SERIES, ReaderOrientation.LANDSCAPE)

        assertEquals(listOf(ReadingMode.WEBTOON), recorder.seriesModes)
        assertEquals(listOf(ReaderOrientation.LANDSCAPE), recorder.seriesOrientations)
        assertEquals(defaultMode, preferences.defaultReadingMode().get())
        assertEquals(defaultOrientation, preferences.defaultOrientationType().get())
    }

    @Test
    fun `all series writes the defaults and not the series`() {
        val preferences = ReaderPreferences(MapPreferenceStore())
        val recorder = Recorder()

        writer(preferences, recorder).setReadingMode(ReaderSheetScope.ALL, ReadingMode.CONTINUOUS_VERTICAL)
        writer(preferences, recorder).setOrientation(ReaderSheetScope.ALL, ReaderOrientation.PORTRAIT)

        assertEquals(ReadingMode.CONTINUOUS_VERTICAL.flagValue, preferences.defaultReadingMode().get())
        assertEquals(ReaderOrientation.PORTRAIT.flagValue, preferences.defaultOrientationType().get())
        assertTrue(recorder.seriesModes.isEmpty())
        assertTrue(recorder.seriesOrientations.isEmpty())
    }

    @Test
    fun `the global default never points at default`() {
        val preferences = ReaderPreferences(MapPreferenceStore())
        val before = preferences.defaultReadingMode().get()
        val beforeOrientation = preferences.defaultOrientationType().get()

        writer(preferences, Recorder()).setReadingMode(ReaderSheetScope.ALL, ReadingMode.DEFAULT)
        writer(preferences, Recorder()).setOrientation(ReaderSheetScope.ALL, ReaderOrientation.DEFAULT)

        assertEquals(before, preferences.defaultReadingMode().get())
        assertEquals(beforeOrientation, preferences.defaultOrientationType().get())
    }

    @Test
    fun `type, direction and gap map to the five stored modes and back`() {
        (ReadingMode.entries - ReadingMode.DEFAULT).forEach { mode ->
            assertEquals(mode, ReadingModeChoice.of(mode)!!.toReadingMode())
        }
        assertNull(ReadingModeChoice.of(ReadingMode.DEFAULT))
        assertEquals(
            ReadingMode.CONTINUOUS_VERTICAL,
            ReadingModeChoice(ReaderSheetType.STRIP, gaps = true).toReadingMode(),
        )
        assertEquals(
            ReadingMode.VERTICAL,
            ReadingModeChoice(ReaderSheetType.PAGES, ReaderSheetDirection.TTB).toReadingMode(),
        )
    }

    @Test
    fun `switching type keeps the direction for pages`() {
        val ltr = ReadingModeChoice.of(ReadingMode.LEFT_TO_RIGHT)!!
        val strip = ltr.copy(type = ReaderSheetType.STRIP)

        assertEquals(ReadingMode.WEBTOON, strip.toReadingMode())
        assertEquals(ReadingMode.LEFT_TO_RIGHT, strip.copy(type = ReaderSheetType.PAGES).toReadingMode())
    }

    @Test
    fun `default says when auto webtoon picked the strip`() {
        assertEquals(
            ReadingMode.WEBTOON to true,
            resolveDefaultReadingMode(ReadingMode.RIGHT_TO_LEFT, viewerIsWebtoon = true),
        )
        assertEquals(
            ReadingMode.RIGHT_TO_LEFT to false,
            resolveDefaultReadingMode(ReadingMode.RIGHT_TO_LEFT, viewerIsWebtoon = false),
        )
        assertEquals(
            ReadingMode.CONTINUOUS_VERTICAL to false,
            resolveDefaultReadingMode(ReadingMode.CONTINUOUS_VERTICAL, viewerIsWebtoon = true),
        )
        assertEquals(
            ReadingMode.LEFT_TO_RIGHT to false,
            resolveDefaultReadingMode(ReadingMode.LEFT_TO_RIGHT, viewerIsWebtoon = null),
        )
    }

    @Test
    fun `the phase-2 entry points open the matching part of the sheet`() {
        assertEquals(ReaderSheetEntry.Progress, readerSheetEntryFor(READER_SETTINGS_UPSCALE_PROGRESS_TAB))
        assertEquals(
            ReaderSheetEntry.Tab(MikoReaderSheetTab.ENHANCE),
            readerSheetEntryFor(READER_SETTINGS_UPSCALING_TAB),
        )
        assertEquals(ReaderSheetEntry.Tab(MikoReaderSheetTab.READING), readerSheetEntryFor(0))
        assertEquals(ReaderSheetEntry.Tab(MikoReaderSheetTab.DISPLAY), readerSheetEntryFor(1))
        assertEquals(ReaderSheetEntry.Tab(MikoReaderSheetTab.DISPLAY), readerSheetEntryFor(2))
        assertEquals(ReaderSheetEntry.Tab(MikoReaderSheetTab.READING), readerSheetEntryFor(99))
    }

    @Test
    fun `the sheet has one height, the whole window when it is compact`() {
        // Portrait phone: 60 %.
        assertEquals(480, readerSheetHeightDp(800))
        // Landscape phone (WindowHeightSizeClass.Compact): all of it.
        assertEquals(360, readerSheetHeightDp(360))
        assertEquals(479, readerSheetHeightDp(479))
        // At the boundary the window is no longer compact.
        assertEquals(288, readerSheetHeightDp(480))
        assertFalse(readerSheetHeightDp(900) > 900)
        // Batch G: a landscape tablet gets 85 %; a compact landscape phone still the whole height
        assertEquals(659, readerSheetHeightDp(776, landscape = true))
        assertEquals(400, readerSheetHeightDp(400, landscape = true))
    }

    @Test
    fun `the mode dialog highlights the series mode, else what Default stands for`() {
        assertEquals(
            ReadingMode.VERTICAL,
            effectiveReadingMode(ReadingMode.VERTICAL, ReadingMode.LEFT_TO_RIGHT, viewerIsWebtoon = true),
        )
        assertEquals(
            ReadingMode.LEFT_TO_RIGHT,
            effectiveReadingMode(ReadingMode.DEFAULT, ReadingMode.LEFT_TO_RIGHT, viewerIsWebtoon = false),
        )
        // Auto webtoon opened a pages default as a strip: the strip is what the reader shows.
        assertEquals(
            ReadingMode.WEBTOON,
            effectiveReadingMode(ReadingMode.DEFAULT, ReadingMode.LEFT_TO_RIGHT, viewerIsWebtoon = true),
        )
        assertEquals(
            ReadingMode.RIGHT_TO_LEFT,
            effectiveReadingMode(ReadingMode.DEFAULT, ReadingMode.DEFAULT, viewerIsWebtoon = null),
        )
    }

    @Test
    fun `the rotation dialog highlights the series rotation, else the global default`() {
        assertEquals(
            ReaderOrientation.LANDSCAPE,
            effectiveOrientation(ReaderOrientation.LANDSCAPE, ReaderOrientation.PORTRAIT),
        )
        assertEquals(
            ReaderOrientation.PORTRAIT,
            effectiveOrientation(ReaderOrientation.DEFAULT, ReaderOrientation.PORTRAIT),
        )
        assertEquals(
            ReaderOrientation.FREE,
            effectiveOrientation(ReaderOrientation.DEFAULT, ReaderOrientation.DEFAULT),
        )
    }

    @Test
    fun `the sheet opens on the asked tab, else the last one, else Reading`() {
        assertEquals(
            MikoReaderSheetTab.ENHANCE,
            initialReaderSheetTab(ReaderSheetEntry.Tab(MikoReaderSheetTab.ENHANCE), MikoReaderSheetTab.DISPLAY),
        )
        assertEquals(MikoReaderSheetTab.DISPLAY, initialReaderSheetTab(null, MikoReaderSheetTab.DISPLAY))
        assertEquals(MikoReaderSheetTab.READING, initialReaderSheetTab(null, null))
        // The progress sheet is not a tab: the quick sheet behind it keeps the last tab.
        assertEquals(MikoReaderSheetTab.DISPLAY, initialReaderSheetTab(ReaderSheetEntry.Progress, MikoReaderSheetTab.DISPLAY))
    }

    @Test
    fun `batch G a colour channel is set without touching the others`() {
        val color = 0x80102030.toInt()
        assertEquals(0x80FF2030.toInt(), withChannel(color, 0xFF, 16))
        assertEquals(0x00102030, withChannel(color, 0, 24))
        assertEquals(0x80102099.toInt(), withChannel(color, 0x99, 0))
    }
}
