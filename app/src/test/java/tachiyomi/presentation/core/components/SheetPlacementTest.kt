package tachiyomi.presentation.core.components

import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — side sheets: where menus and panels open, how wide they are and where short ones sit. */
class SheetPlacementTest {

    @Test
    fun `automatic is bottom on a narrow window and right from 600 dp`() {
        listOf(360, 411, 599).forEach { width ->
            resolveSheetSide(SheetPlacement.AUTO, width, 800) shouldBe SheetSide.BOTTOM
        }
        listOf(600, 800, 1280).forEach { width ->
            resolveSheetSide(SheetPlacement.AUTO, width, 800) shouldBe SheetSide.RIGHT
        }
    }

    @Test
    fun `automatic puts a phone in landscape on the right`() {
        resolveSheetSide(SheetPlacement.AUTO, windowWidthDp = 891, windowHeightDp = 411) shouldBe SheetSide.RIGHT
    }

    @Test
    fun `the SM-T580 gets the right side on automatic in both orientations`() {
        resolveSheetSide(SheetPlacement.AUTO, windowWidthDp = 800, windowHeightDp = 1280) shouldBe SheetSide.RIGHT
        resolveSheetSide(SheetPlacement.AUTO, windowWidthDp = 1280, windowHeightDp = 800) shouldBe SheetSide.RIGHT
    }

    @Test
    fun `bottom is bottom at every size`() {
        listOf(200, 336, 411, 600, 1280).forEach { width ->
            resolveSheetSide(SheetPlacement.BOTTOM, width, 800) shouldBe SheetSide.BOTTOM
        }
    }

    @Test
    fun `an explicit side is honoured on a phone in portrait and on a tablet`() {
        resolveSheetSide(SheetPlacement.LEFT, 411, 891) shouldBe SheetSide.LEFT
        resolveSheetSide(SheetPlacement.RIGHT, 411, 891) shouldBe SheetSide.RIGHT
        resolveSheetSide(SheetPlacement.LEFT, 1280, 800) shouldBe SheetSide.LEFT
        resolveSheetSide(SheetPlacement.RIGHT, 1280, 800) shouldBe SheetSide.RIGHT
        resolveSheetSide(SheetPlacement.LEFT, SHEET_SIDE_MIN_ROOM_DP, 800) shouldBe SheetSide.LEFT
    }

    @Test
    fun `every setting is bottom under 336 dp`() {
        SheetPlacement.entries.forEach { setting ->
            resolveSheetSide(setting, SHEET_SIDE_MIN_ROOM_DP - 1, 800) shouldBe SheetSide.BOTTOM
            resolveSheetSide(setting, 280, 600) shouldBe SheetSide.BOTTOM
        }
    }

    @Test
    fun `standard width`() {
        sideSheetWidthDp(411, SheetSideWidth.Standard) shouldBe 355
        sideSheetWidthDp(800, SheetSideWidth.Standard) shouldBe 400
        sideSheetWidthDp(1280, SheetSideWidth.Standard) shouldBe 400
    }

    @Test
    fun `wide width`() {
        sideSheetWidthDp(411, SheetSideWidth.Wide) shouldBe 355
        sideSheetWidthDp(800, SheetSideWidth.Wide) shouldBe 480
        sideSheetWidthDp(1280, SheetSideWidth.Wide) shouldBe 560
    }

    @Test
    fun `a side sheet always leaves 56 dp of the page visible`() {
        (SHEET_SIDE_MIN_ROOM_DP..1600).forEach { window ->
            SheetSideWidth.entries.forEach { width ->
                sideSheetWidthDp(window, width) shouldBeLessThanOrEqual window - SHEET_SIDE_PAGE_PEEK_DP
            }
        }
    }

    @Test
    fun `only left and right are sides`() {
        SheetSide.BOTTOM.isSide shouldBe false
        SheetSide.LEFT.isSide shouldBe true
        SheetSide.RIGHT.isSide shouldBe true
    }

    @Test
    fun `defaults are automatic and centred`() {
        DEFAULT_SHEET_PLACEMENT shouldBe SheetPlacement.AUTO
        DEFAULT_SHEET_SIDE_ALIGNMENT shouldBe SheetSideAlignment.CENTER
    }

    @Test
    fun `short side sheets follow the alignment setting`() {
        listOf(SheetSide.LEFT, SheetSide.RIGHT).forEach { side ->
            resolveSheetVerticalPosition(side, SheetSideHeight.Wrap, SheetSideAlignment.CENTER) shouldBe
                SheetVerticalPosition.CENTER
            resolveSheetVerticalPosition(side, SheetSideHeight.Wrap, SheetSideAlignment.TOP) shouldBe
                SheetVerticalPosition.TOP
            resolveSheetVerticalPosition(side, SheetSideHeight.Wrap, SheetSideAlignment.BOTTOM) shouldBe
                SheetVerticalPosition.BOTTOM
        }
    }

    @Test
    fun `fill side sheets ignore the alignment setting`() {
        SheetSideAlignment.entries.forEach { alignment ->
            resolveSheetVerticalPosition(SheetSide.LEFT, SheetSideHeight.Fill, alignment) shouldBe
                SheetVerticalPosition.FILL
            resolveSheetVerticalPosition(SheetSide.RIGHT, SheetSideHeight.Fill, alignment) shouldBe
                SheetVerticalPosition.FILL
        }
    }

    @Test
    fun `bottom sheets are always at the bottom`() {
        SheetSideAlignment.entries.forEach { alignment ->
            SheetSideHeight.entries.forEach { height ->
                resolveSheetVerticalPosition(SheetSide.BOTTOM, height, alignment) shouldBe
                    SheetVerticalPosition.BOTTOM
            }
        }
    }

    @Test
    fun `the alignment setting only applies when sheets open on a side`() {
        sheetSideAlignmentApplies(SheetPlacement.AUTO, 411, 891) shouldBe false
        sheetSideAlignmentApplies(SheetPlacement.AUTO, 1280, 800) shouldBe true
        sheetSideAlignmentApplies(SheetPlacement.BOTTOM, 1280, 800) shouldBe false
        sheetSideAlignmentApplies(SheetPlacement.LEFT, 411, 891) shouldBe true
        sheetSideAlignmentApplies(SheetPlacement.RIGHT, 300, 600) shouldBe false
    }
}
