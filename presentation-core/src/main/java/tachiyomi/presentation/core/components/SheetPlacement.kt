package tachiyomi.presentation.core.components

import androidx.compose.runtime.compositionLocalOf
import kotlin.math.min
import kotlin.math.roundToInt

// MIKO --> side sheets: where menus and panels open (Settings › Appearance › "Menus and panels").

/**
 * The stored setting. [LEFT] and [RIGHT] are physical edges, not start/end: the setting is about
 * the hand that holds the device, so it never flips in a right-to-left locale.
 */
enum class SheetPlacement {
    AUTO,
    BOTTOM,
    LEFT,
    RIGHT,
}

/** Everyone who never chose gets [SheetPlacement.AUTO]; no migration. */
val DEFAULT_SHEET_PLACEMENT = SheetPlacement.AUTO

/** The edge a sheet actually opens from on this window, after [resolveSheetSide]. */
enum class SheetSide {
    BOTTOM,
    LEFT,
    RIGHT,
    ;

    /** True for [LEFT] and [RIGHT]. */
    val isSide: Boolean get() = this != BOTTOM
}

/** Width class of a side sheet; see [sideSheetWidthDp]. Ignored at the bottom. */
enum class SheetSideWidth {
    /** `min(400, window - 56)`: every sheet unless it asks for more. */
    Standard,

    /** `clamp(0.6 × window, 400, 560)`, never above `window - 56`: long reading (comments). */
    Wide,
}

/** Height mode of a side sheet. Ignored at the bottom. */
enum class SheetSideHeight {
    /** Its content's height, placed by the [SheetSideAlignment] setting. */
    Wrap,

    /** From the top edge of the window to the bottom one, whatever the alignment setting says. */
    Fill,
}

/** The stored vertical-alignment setting for short ([SheetSideHeight.Wrap]) side sheets. */
enum class SheetSideAlignment {
    CENTER,
    TOP,
    BOTTOM,
}

/** Short side sheets are centred unless the user picks otherwise. */
val DEFAULT_SHEET_SIDE_ALIGNMENT = SheetSideAlignment.CENTER

/** Where a sheet sits vertically once its side, height mode and the alignment setting are applied. */
enum class SheetVerticalPosition {
    /** Top to bottom edge. */
    FILL,

    /** Flush with the top edge. */
    TOP,

    /** Centred, away from both edges. */
    CENTER,

    /** Flush with the bottom edge (every bottom sheet, and side sheets aligned to the bottom). */
    BOTTOM,
}

/** Material "medium": from this window width on, AUTO opens sheets on the right (as the nav rail). */
const val SHEET_SIDE_MIN_WINDOW_WIDTH_DP = 600

/** Under this window width no side sheet fits, whatever the setting: everything opens at the bottom. */
const val SHEET_SIDE_MIN_ROOM_DP = 336

/** Width of the page a side sheet always leaves visible, so there is a scrim to tap. */
const val SHEET_SIDE_PAGE_PEEK_DP = 56

/** Upper bound of a [SheetSideWidth.Standard] sheet and lower bound of a [SheetSideWidth.Wide] one. */
const val SHEET_SIDE_STANDARD_WIDTH_DP = 400

/** Upper bound of a [SheetSideWidth.Wide] sheet. */
const val SHEET_SIDE_WIDE_MAX_WIDTH_DP = 560

/** Share of the window a [SheetSideWidth.Wide] sheet aims for before clamping. */
const val SHEET_SIDE_WIDE_FRACTION = 0.6f

/**
 * The single placement decision, over the real window size in dp (never `isTabletUi()`, which
 * the "Tablet UI" setting can fake):
 *
 * - under [SHEET_SIDE_MIN_ROOM_DP] wide: bottom, whatever the setting;
 * - BOTTOM, LEFT, RIGHT: that edge (an explicit side is honoured on a phone in portrait too);
 * - AUTO: right from [SHEET_SIDE_MIN_WINDOW_WIDTH_DP] on (tablets, phones in landscape), else bottom.
 *
 * [windowHeightDp] is not used by the rule today; it is part of the signature so a height rule
 * can be added without touching callers.
 */
@Suppress("UNUSED_PARAMETER")
fun resolveSheetSide(setting: SheetPlacement, windowWidthDp: Int, windowHeightDp: Int): SheetSide = when {
    windowWidthDp < SHEET_SIDE_MIN_ROOM_DP -> SheetSide.BOTTOM
    setting == SheetPlacement.BOTTOM -> SheetSide.BOTTOM
    setting == SheetPlacement.LEFT -> SheetSide.LEFT
    setting == SheetPlacement.RIGHT -> SheetSide.RIGHT
    windowWidthDp >= SHEET_SIDE_MIN_WINDOW_WIDTH_DP -> SheetSide.RIGHT
    else -> SheetSide.BOTTOM
}

/**
 * Width of a side sheet on a window [windowWidthDp] wide. It always leaves
 * [SHEET_SIDE_PAGE_PEEK_DP] of the page visible.
 */
fun sideSheetWidthDp(windowWidthDp: Int, width: SheetSideWidth): Int {
    val room = (windowWidthDp - SHEET_SIDE_PAGE_PEEK_DP).coerceAtLeast(0)
    val wanted = when (width) {
        SheetSideWidth.Standard -> SHEET_SIDE_STANDARD_WIDTH_DP
        SheetSideWidth.Wide -> (windowWidthDp * SHEET_SIDE_WIDE_FRACTION)
            .roundToInt()
            .coerceIn(SHEET_SIDE_STANDARD_WIDTH_DP, SHEET_SIDE_WIDE_MAX_WIDTH_DP)
    }
    return min(wanted, room)
}

/**
 * Where a sheet sits vertically: a bottom sheet at the bottom, a [SheetSideHeight.Fill] side
 * sheet from edge to edge, and a [SheetSideHeight.Wrap] one where the alignment setting says.
 */
fun resolveSheetVerticalPosition(
    side: SheetSide,
    height: SheetSideHeight,
    alignment: SheetSideAlignment,
): SheetVerticalPosition = when {
    !side.isSide -> SheetVerticalPosition.BOTTOM
    height == SheetSideHeight.Fill -> SheetVerticalPosition.FILL
    else -> when (alignment) {
        SheetSideAlignment.CENTER -> SheetVerticalPosition.CENTER
        SheetSideAlignment.TOP -> SheetVerticalPosition.TOP
        SheetSideAlignment.BOTTOM -> SheetVerticalPosition.BOTTOM
    }
}

/**
 * Whether the alignment setting does anything on this window: only when sheets open on a side.
 * Settings disables its row (and says why) when this is false.
 */
fun sheetSideAlignmentApplies(placement: SheetPlacement, windowWidthDp: Int, windowHeightDp: Int): Boolean =
    resolveSheetSide(placement, windowWidthDp, windowHeightDp).isSide

/** The placement setting, provided once by the app theme (`ProvideMikoSheetPlacement`). */
val LocalSheetPlacement = compositionLocalOf { DEFAULT_SHEET_PLACEMENT }

/** The alignment setting for short side sheets, provided next to [LocalSheetPlacement]. */
val LocalSheetSideAlignment = compositionLocalOf { DEFAULT_SHEET_SIDE_ALIGNMENT }

/**
 * The edge the enclosing sheet opened from, provided by the app `AdaptiveSheet` to its content
 * ([SheetSide.BOTTOM] outside any sheet). Content reads it to drop a bottom-only height cap.
 */
val LocalSheetSide = compositionLocalOf { SheetSide.BOTTOM }
// MIKO <--
