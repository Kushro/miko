package eu.kanade.domain.selection

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import tachiyomi.domain.journal.model.CategoryAssignment

/** MIKO — R1.4/R1.5/R1.6: the pure rules of the selection model (proposal section 2.3). */
class SelectionLogicTest {

    private val reading = 1L
    private val favorites = 2L
    private val action = 3L

    @Nested
    inner class MoveToCategory {

        @Test
        fun `case 1 - by category - swaps the active tab for the target and keeps the rest`() {
            moveAssignment(source = reading, target = action)
                .resolve(listOf(reading, favorites)) shouldBe listOf(favorites, action)
        }

        @Test
        fun `case 2 - from Default - ends in the target only`() {
            moveAssignment(source = DEFAULT_CATEGORY_ROW, target = action).resolve(emptyList()) shouldBe listOf(action)
        }

        @Test
        fun `case 3 - to Default - drops only the active tab`() {
            moveAssignment(source = reading, target = DEFAULT_CATEGORY_ROW)
                .resolve(listOf(reading, favorites)) shouldBe listOf(favorites)
        }

        @Test
        fun `case 4 - grouped otherwise or searching - replaces every category`() {
            moveAssignment(source = null, target = action).resolve(listOf(reading, favorites)) shouldBe listOf(action)
            moveAssignment(source = null, target = DEFAULT_CATEGORY_ROW)
                .resolve(listOf(reading, favorites)) shouldBe emptyList()
        }
    }

    @Nested
    inner class Range {

        private val ids = listOf(10L, 11L, 12L, 13L, 14L)

        @Test
        fun `second long-press takes the range forwards and backwards`() {
            rangeSelection(ids, setOf(11L), anchorId = 11L, targetId = 13L) shouldBe setOf(11L, 12L, 13L)
            rangeSelection(ids, setOf(13L), anchorId = 13L, targetId = 10L) shouldBe setOf(10L, 11L, 12L, 13L)
        }

        @Test
        fun `items outside the range keep their state`() {
            rangeSelection(ids, setOf(10L, 14L), anchorId = 10L, targetId = 11L) shouldBe setOf(10L, 11L, 14L)
        }

        @Test
        fun `a tap that selects moves the anchor, so a long-press ranges from the last tapped title`() {
            // Selection started from the "Select" menu: no long-press, so no anchor yet.
            val anchor = anchorAfterToggle(null, toggledId = 11L, nowSelected = true, remainingIds = listOf(11L))
            anchor shouldBe 11L
            rangeSelection(ids, setOf(11L), anchorId = anchor, targetId = 13L) shouldBe setOf(11L, 12L, 13L)
            anchorAfterToggle(11L, toggledId = 14L, nowSelected = true, remainingIds = listOf(11L, 14L)) shouldBe 14L
        }

        @Test
        fun `unselecting the anchor falls back to the last title still selected`() {
            anchorAfterToggle(13L, toggledId = 13L, nowSelected = false, remainingIds = listOf(10L, 12L)) shouldBe 12L
            anchorAfterToggle(13L, toggledId = 13L, nowSelected = false, remainingIds = emptyList()) shouldBe null
            // Unselecting another title keeps the anchor.
            anchorAfterToggle(13L, toggledId = 10L, nowSelected = false, remainingIds = listOf(13L)) shouldBe 13L
        }

        @Test
        fun `without a visible anchor only the target is added`() {
            rangeSelection(ids, setOf(99L), anchorId = 99L, targetId = 12L) shouldBe setOf(99L, 12L)
            rangeSelection(ids, emptySet(), anchorId = null, targetId = 12L) shouldBe setOf(12L)
        }

        @Test
        fun `select all and invert work on the visible items in one pass`() {
            selectAllOf(ids, setOf(99L)) shouldBe setOf(99L) + ids
            invertSelectionOf(ids, setOf(10L, 11L, 99L)) shouldBe setOf(12L, 13L, 14L)
        }
    }

    @Nested
    inner class TriState {

        @Test
        fun `common categories are checked, partial ones mixed, none means Default`() {
            categoryChecks(listOf(listOf(reading, favorites), listOf(reading))) shouldBe mapOf(
                reading to CategoryCheck.CHECKED,
                favorites to CategoryCheck.MIXED,
            )
            categoryChecks(listOf(emptyList(), listOf(0L))) shouldBe
                mapOf(DEFAULT_CATEGORY_ROW to CategoryCheck.CHECKED)
            categoryChecks(listOf(emptyList(), listOf(reading))) shouldBe mapOf(
                DEFAULT_CATEGORY_ROW to CategoryCheck.MIXED,
                reading to CategoryCheck.MIXED,
            )
        }

        @Test
        fun `a mixed row cycles back to mixed, others toggle`() {
            CategoryCheck.MIXED.next(CategoryCheck.MIXED) shouldBe CategoryCheck.CHECKED
            CategoryCheck.CHECKED.next(CategoryCheck.MIXED) shouldBe CategoryCheck.NONE
            CategoryCheck.NONE.next(CategoryCheck.MIXED) shouldBe CategoryCheck.MIXED
            CategoryCheck.NONE.next(CategoryCheck.NONE) shouldBe CategoryCheck.CHECKED
            CategoryCheck.CHECKED.next(CategoryCheck.CHECKED) shouldBe CategoryCheck.NONE
        }

        @Test
        fun `Default excludes the real categories`() {
            val initial = mapOf(DEFAULT_CATEGORY_ROW to CategoryCheck.CHECKED)
            val withReading = toggleCategoryRow(initial, initial, reading)
            withReading shouldBe mapOf(DEFAULT_CATEGORY_ROW to CategoryCheck.NONE, reading to CategoryCheck.CHECKED)
            toggleCategoryRow(withReading, initial, DEFAULT_CATEGORY_ROW) shouldBe
                mapOf(DEFAULT_CATEGORY_ROW to CategoryCheck.CHECKED, reading to CategoryCheck.NONE)
            // Unchecking the last category falls back to Default.
            toggleCategoryRow(withReading, initial, reading)[DEFAULT_CATEGORY_ROW] shouldBe CategoryCheck.CHECKED
        }

        @Test
        fun `confirming adds checked, removes unchecked and leaves mixed alone`() {
            val initial = mapOf(reading to CategoryCheck.CHECKED, favorites to CategoryCheck.MIXED)
            val final = mapOf(
                reading to CategoryCheck.NONE,
                favorites to CategoryCheck.MIXED,
                action to CategoryCheck.CHECKED,
            )
            sheetAssignment(initial, final) shouldBe
                CategoryAssignment.Delta(add = listOf(action), remove = listOf(reading))
            sheetAssignment(initial, mapOf(DEFAULT_CATEGORY_ROW to CategoryCheck.CHECKED)) shouldBe
                CategoryAssignment.Replace(emptyList())
        }

        @Test
        fun `always use is offered only for exactly one checked category`() {
            alwaysUseCandidate(mapOf(reading to CategoryCheck.CHECKED)) shouldBe reading
            val twoChecked = mapOf(reading to CategoryCheck.CHECKED, favorites to CategoryCheck.CHECKED)
            alwaysUseCandidate(twoChecked) shouldBe null
            alwaysUseCandidate(mapOf(reading to CategoryCheck.CHECKED, favorites to CategoryCheck.MIXED)) shouldBe null
        }
    }

    @Nested
    inner class QuickAdd {

        private val existing = setOf(reading, favorites)

        @Test
        fun `default category wins, then memory, else ask`() {
            quickAddTarget(reading.toInt(), setOf("2"), existing) shouldBe QuickAddTarget.Categories(listOf(reading))
            quickAddTarget(-1, setOf("2", "9"), existing) shouldBe QuickAddTarget.Categories(listOf(favorites))
            quickAddTarget(-1, setOf("0"), existing) shouldBe QuickAddTarget.Categories(emptyList())
            quickAddTarget(-1, emptySet(), existing) shouldBe QuickAddTarget.Ask
            // A deleted default category is ignored.
            quickAddTarget(9, emptySet(), existing) shouldBe QuickAddTarget.Ask
        }

        @Test
        fun `Default or no categories never asks`() {
            quickAddTarget(0, emptySet(), existing) shouldBe QuickAddTarget.Categories(emptyList())
            quickAddTarget(-1, emptySet(), emptySet()) shouldBe QuickAddTarget.Categories(emptyList())
        }
    }

    @Nested
    inner class Actions {

        @Test
        fun `catalog offers remove only when the selection has saved titles`() {
            selectionActionIds(SelectionSurface.CATALOG) shouldBe listOf(
                SelectionActionId.ADD_TO_LIBRARY,
                SelectionActionId.SET_CATEGORIES,
            )
            selectionActionIds(SelectionSurface.CATALOG, SelectionContext(hasSavedTitles = true)).last() shouldBe
                SelectionActionId.REMOVE_FROM_LIBRARY
        }

        @Test
        fun `library shows Move, Categories, Read, Download and the rest under More`() {
            val plan = planActions(
                selectionActionIds(SelectionSurface.LIBRARY),
                primaryActionCount(SelectionSurface.LIBRARY),
                fontScale = 1f,
            )
            plan.visible shouldBe listOf(
                SelectionActionId.MOVE,
                SelectionActionId.SET_CATEGORIES,
                SelectionActionId.MARK_READ,
                SelectionActionId.DOWNLOAD,
            )
            plan.overflow.first() shouldBe SelectionActionId.MARK_UNREAD
        }

        @Test
        fun `library removal stays instant and deleting downloads is a separate entry under More`() {
            val ids = selectionActionIds(SelectionSurface.LIBRARY, SelectionContext(canDeleteDownloads = true))
            ids.indexOf(SelectionActionId.REMOVE_AND_DELETE_DOWNLOADS) shouldBe
                ids.indexOf(SelectionActionId.DELETE_FROM_LIBRARY) + 1
            val withLocal = selectionActionIds(SelectionSurface.LIBRARY)
            withLocal.contains(SelectionActionId.REMOVE_AND_DELETE_DOWNLOADS) shouldBe false
        }

        @Test
        fun `a large font shows three actions`() {
            val actions = selectionActionIds(SelectionSurface.LIBRARY)
            val plan = planActions(actions, primaryActionCount(SelectionSurface.LIBRARY), fontScale = 1.3f)
            plan.visible.size shouldBe 3
            plan.overflow.first() shouldBe SelectionActionId.DOWNLOAD
            (plan.visible + plan.overflow) shouldBe actions
        }

        @Test
        fun `a large font on a wide bar keeps Download visible`() {
            val actions = selectionActionIds(SelectionSurface.LIBRARY)
            val preferred = primaryActionCount(SelectionSurface.LIBRARY)
            val tablet = planActions(actions, preferred, fontScale = 1.3f, barWidthDp = 1160f)
            tablet.visible.last() shouldBe SelectionActionId.DOWNLOAD
            (tablet.visible + tablet.overflow) shouldBe actions
            planActions(actions, preferred, fontScale = 1.3f, barWidthDp = WIDE_SELECTION_BAR_DP - 1f)
                .visible.size shouldBe 3
            planActions(actions, preferred, fontScale = 1.3f, barWidthDp = WIDE_SELECTION_BAR_DP)
                .visible.size shouldBe 4
        }

        @Test
        fun `chapters, updates and history keep their primaries`() {
            val chapterContext = SelectionContext(singleItem = true, hasDownloaded = true)
            planActions(
                selectionActionIds(SelectionSurface.CHAPTERS, chapterContext),
                primaryActionCount(SelectionSurface.CHAPTERS),
                fontScale = 1f,
            ).visible shouldBe
                listOf(SelectionActionId.MARK_READ, SelectionActionId.DOWNLOAD, SelectionActionId.BOOKMARK)
            selectionActionIds(SelectionSurface.UPDATES).take(3) shouldBe
                listOf(SelectionActionId.MARK_READ, SelectionActionId.DOWNLOAD, SelectionActionId.BOOKMARK)
            planActions(selectionActionIds(SelectionSurface.HISTORY), 1, 1f) shouldBe ActionPlan(
                listOf(SelectionActionId.REMOVE_FROM_HISTORY),
                listOf(SelectionActionId.ADD_TO_LIBRARY),
            )
        }
    }
}
