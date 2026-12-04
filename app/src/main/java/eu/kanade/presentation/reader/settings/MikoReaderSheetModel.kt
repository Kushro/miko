package eu.kanade.presentation.reader.settings

import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode

// MIKO — R3.1: the pure part of the reader quick sheet (proposal §2.5.1), unit-tested.

/** The three fixed tabs: Reading · Display · Enhance. */
enum class MikoReaderSheetTab { READING, DISPLAY, ENHANCE }

/** Who the Reading tab's type, direction and rotation write to. */
enum class ReaderSheetScope { SERIES, ALL }

enum class ReaderSheetType { PAGES, STRIP }

enum class ReaderSheetDirection { LTR, RTL, TTB }

/**
 * The five reading modes as the sheet presents them: a type, and then either a direction (pages)
 * or "with a gap between pages" (strip). The stored values are unchanged.
 */
data class ReadingModeChoice(
    val type: ReaderSheetType,
    val direction: ReaderSheetDirection = ReaderSheetDirection.RTL,
    val gaps: Boolean = false,
) {
    fun toReadingMode(): ReadingMode = when (type) {
        ReaderSheetType.PAGES -> when (direction) {
            ReaderSheetDirection.LTR -> ReadingMode.LEFT_TO_RIGHT
            ReaderSheetDirection.RTL -> ReadingMode.RIGHT_TO_LEFT
            ReaderSheetDirection.TTB -> ReadingMode.VERTICAL
        }
        ReaderSheetType.STRIP -> if (gaps) ReadingMode.CONTINUOUS_VERTICAL else ReadingMode.WEBTOON
    }

    companion object {
        /** Null for [ReadingMode.DEFAULT], which is not a mode of its own. */
        fun of(mode: ReadingMode): ReadingModeChoice? = when (mode) {
            ReadingMode.DEFAULT -> null
            ReadingMode.LEFT_TO_RIGHT -> ReadingModeChoice(ReaderSheetType.PAGES, ReaderSheetDirection.LTR)
            ReadingMode.RIGHT_TO_LEFT -> ReadingModeChoice(ReaderSheetType.PAGES, ReaderSheetDirection.RTL)
            ReadingMode.VERTICAL -> ReadingModeChoice(ReaderSheetType.PAGES, ReaderSheetDirection.TTB)
            ReadingMode.WEBTOON -> ReadingModeChoice(ReaderSheetType.STRIP, gaps = false)
            ReadingMode.CONTINUOUS_VERTICAL -> ReadingModeChoice(ReaderSheetType.STRIP, gaps = true)
        }
    }
}

/**
 * What "Default" stands for right now. With "auto webtoon" on, a pages default opens a long-strip
 * title as a strip: then the sheet says "Vertical strip (automatic)" instead of the stored value.
 *
 * @param viewerIsWebtoon the viewer in use, null before the first chapter loads.
 * @return the mode to show and whether it was picked automatically.
 */
fun resolveDefaultReadingMode(defaultMode: ReadingMode, viewerIsWebtoon: Boolean?): Pair<ReadingMode, Boolean> {
    val stored = defaultMode.takeIf { it != ReadingMode.DEFAULT } ?: ReadingMode.RIGHT_TO_LEFT
    return if (viewerIsWebtoon == true && stored.type != ReadingMode.ViewerType.Webtoon) {
        ReadingMode.WEBTOON to true
    } else {
        stored to false
    }
}

/**
 * The mode a series reads in right now: its own, or what "Default" stands for. The bottom-bar
 * reading-mode dialog highlights it, so a series on "Default" still shows one mode as selected.
 */
fun effectiveReadingMode(seriesMode: ReadingMode, defaultMode: ReadingMode, viewerIsWebtoon: Boolean?): ReadingMode =
    if (seriesMode != ReadingMode.DEFAULT) {
        seriesMode
    } else {
        resolveDefaultReadingMode(defaultMode, viewerIsWebtoon).first
    }

/** As [effectiveReadingMode], for the rotation dialog; the global default falls back to "Free". */
fun effectiveOrientation(
    seriesOrientation: ReaderOrientation,
    defaultOrientation: ReaderOrientation,
): ReaderOrientation = when {
    seriesOrientation != ReaderOrientation.DEFAULT -> seriesOrientation
    defaultOrientation != ReaderOrientation.DEFAULT -> defaultOrientation
    else -> ReaderOrientation.FREE
}

/**
 * Writes the Reading tab's choices: "This series" goes through the reader (the series' own flags,
 * as the old sheet did), "All series" writes `defaultReadingMode` / `defaultOrientationType`.
 * "Default" only exists for a series; the global defaults can't point at themselves.
 */
class ReaderSheetWriter(
    private val preferences: ReaderPreferences,
    private val onChangeSeriesMode: (ReadingMode) -> Unit,
    private val onChangeSeriesOrientation: (ReaderOrientation) -> Unit,
) {
    fun setReadingMode(scope: ReaderSheetScope, mode: ReadingMode) {
        when (scope) {
            ReaderSheetScope.SERIES -> onChangeSeriesMode(mode)
            ReaderSheetScope.ALL -> if (mode != ReadingMode.DEFAULT) {
                preferences.defaultReadingMode().set(mode.flagValue)
            }
        }
    }

    fun setOrientation(scope: ReaderSheetScope, orientation: ReaderOrientation) {
        when (scope) {
            ReaderSheetScope.SERIES -> onChangeSeriesOrientation(orientation)
            ReaderSheetScope.ALL -> if (orientation != ReaderOrientation.DEFAULT) {
                preferences.defaultOrientationType().set(orientation.flagValue)
            }
        }
    }
}

/** Where the sheet opens for the phase-2 entry points that still pass a dialog page number. */
sealed interface ReaderSheetEntry {
    data class Tab(val tab: MikoReaderSheetTab) : ReaderSheetEntry

    /** "Enhancement progress" is its own sheet (R2.4), not a tab. */
    data object Progress : ReaderSheetEntry
}

/**
 * Maps the old `ReaderSettingsDialog` page numbers to the new sheet: reading mode → Reading,
 * general and colour filter → Display (theme, page number, screen and filter live there now),
 * [READER_SETTINGS_UPSCALING_TAB] → Enhance, [READER_SETTINGS_UPSCALE_PROGRESS_TAB] → progress.
 */
fun readerSheetEntryFor(legacyPage: Int): ReaderSheetEntry = when (legacyPage) {
    READER_SETTINGS_UPSCALE_PROGRESS_TAB -> ReaderSheetEntry.Progress
    READER_SETTINGS_UPSCALING_TAB -> ReaderSheetEntry.Tab(MikoReaderSheetTab.ENHANCE)
    1, 2 -> ReaderSheetEntry.Tab(MikoReaderSheetTab.DISPLAY)
    else -> ReaderSheetEntry.Tab(MikoReaderSheetTab.READING)
}

/**
 * The tab the sheet opens on: the one its entry point asks for, else the one used last in this
 * reading session, else Reading. A rotation keeps the open tab through `rememberSaveable`.
 */
fun initialReaderSheetTab(entry: ReaderSheetEntry?, lastTab: MikoReaderSheetTab?): MikoReaderSheetTab =
    (entry as? ReaderSheetEntry.Tab)?.tab ?: lastTab ?: MikoReaderSheetTab.READING

/** Below this height the window is `WindowHeightSizeClass.Compact` (landscape phone). */
const val READER_SHEET_COMPACT_HEIGHT_DP = 480

/** Token `sheet-reader`: 60 % of the screen. */
const val READER_SHEET_HEIGHT_FRACTION = 0.6f

/**
 * The one height rule (DESIGN-target `sheet-reader` / `sheet-compact`): the sheet has a single
 * height that no tab changes; on a compact-height window it takes all of it (the system bars are
 * padded inside), so the scope control and the mode rows still fit and scroll.
 */
fun readerSheetHeightDp(screenHeightDp: Int, landscape: Boolean = false): Int = when {
    screenHeightDp < READER_SHEET_COMPACT_HEIGHT_DP -> screenHeightDp
    // Batch G: a landscape tablet (776 dp tall) cut the sheet's rows at 60 %; there the page stays
    // visible at the sides of the 460 dp dialog, so the sheet can take more of the height.
    landscape -> (screenHeightDp * READER_SHEET_LANDSCAPE_FRACTION).toInt()
    else -> (screenHeightDp * READER_SHEET_HEIGHT_FRACTION).toInt()
}

/** Batch G: the sheet's height on a landscape window that is not compact. */
const val READER_SHEET_LANDSCAPE_FRACTION = 0.85f
