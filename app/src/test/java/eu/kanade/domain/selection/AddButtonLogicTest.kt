package eu.kanade.domain.selection

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import tachiyomi.domain.journal.model.CategoryAssignment

/** MIKO — annex Request 1: the pure rules of the catalog's "Add" button. */
class AddButtonLogicTest {

    private val xianxia = 3L
    private val chinese = 7L
    private val murim = 9L
    private val existing = setOf(xianxia, chinese, murim)

    @Nested
    inner class Destination {

        @Test
        fun `the remembered categories that still exist, in recency order`() {
            val destination = resolveAddDestination(listOf(chinese, 42L, xianxia), -1, existing)
            destination shouldBe AddDestination.Categories(listOf(chinese, xianxia))
        }

        @Test
        fun `every remembered category deleted asks again`() {
            resolveAddDestination(listOf(42L, 43L), defaultCategory = -1, userCategoryIds = existing) shouldBe
                AddDestination.Ask
        }

        @Test
        fun `first use asks, unless a default category was chosen`() {
            resolveAddDestination(emptyList(), -1, existing) shouldBe AddDestination.Ask
            resolveAddDestination(emptyList(), murim.toInt(), existing) shouldBe
                AddDestination.Categories(listOf(murim))
            resolveAddDestination(emptyList(), 99, existing) shouldBe AddDestination.Ask
        }

        @Test
        fun `Default is a destination of its own and reads as Default`() {
            val fromMemory = resolveAddDestination(listOf(DEFAULT_CATEGORY_ROW), -1, existing)
            fromMemory shouldBe AddDestination.Categories(listOf(DEFAULT_CATEGORY_ROW))
            (fromMemory as AddDestination.Categories).isDefault shouldBe true
            fromMemory.assignmentIds shouldBe emptyList()
            resolveAddDestination(emptyList(), 0, existing) shouldBe fromMemory
        }

        @Test
        fun `with no user category everything goes to Default`() {
            resolveAddDestination(listOf(xianxia), -1, emptySet()) shouldBe
                AddDestination.Categories(listOf(DEFAULT_CATEGORY_ROW))
        }

        @Test
        fun `the stored value round-trips and ignores garbage`() {
            decodeAddDestination(encodeAddDestination(listOf(chinese, xianxia, chinese))) shouldContainExactly
                listOf(chinese, xianxia)
            decodeAddDestination("") shouldBe emptyList()
            decodeAddDestination("3, x,-2,,7") shouldContainExactly listOf(3L, 7L)
        }
    }

    @Nested
    inner class SheetChecks {

        @Test
        fun `with no user category the sheet ticks Default, as the button says`() {
            destinationSheetChecks(emptyList(), defaultCategory = -1, userCategoryIds = emptySet()) shouldBe
                mapOf(DEFAULT_CATEGORY_ROW to CategoryCheck.CHECKED)
        }

        @Test
        fun `the remembered categories that still exist are ticked`() {
            destinationSheetChecks(listOf(chinese, 42L), defaultCategory = -1, userCategoryIds = existing) shouldBe
                mapOf(chinese to CategoryCheck.CHECKED, DEFAULT_CATEGORY_ROW to CategoryCheck.NONE)
        }

        @Test
        fun `nothing to add to ticks nothing`() {
            destinationSheetChecks(emptyList(), defaultCategory = -1, userCategoryIds = existing) shouldBe
                mapOf(DEFAULT_CATEGORY_ROW to CategoryCheck.NONE)
        }

        @Test
        fun `an explicit default category is ticked`() {
            destinationSheetChecks(emptyList(), defaultCategory = 0, userCategoryIds = existing) shouldBe
                mapOf(DEFAULT_CATEGORY_ROW to CategoryCheck.CHECKED)
            destinationSheetChecks(emptyList(), defaultCategory = murim.toInt(), userCategoryIds = existing) shouldBe
                mapOf(murim to CategoryCheck.CHECKED, DEFAULT_CATEGORY_ROW to CategoryCheck.NONE)
        }
    }

    @Nested
    inner class Recency {

        @Test
        fun `newly marked categories go first, the rest keep their order`() {
            nextAddDestination(previous = listOf(xianxia, murim), chosen = listOf(chinese, xianxia, murim)) shouldBe
                listOf(chinese, xianxia, murim)
        }

        @Test
        fun `the result is exactly the chosen set, so unchecked and deleted ones drop out`() {
            nextAddDestination(previous = listOf(42L, xianxia, murim), chosen = listOf(murim)) shouldBe listOf(murim)
        }

        @Test
        fun `Default never mixes with other categories, and nothing chosen is Default`() {
            nextAddDestination(emptyList(), listOf(DEFAULT_CATEGORY_ROW, xianxia)) shouldBe listOf(xianxia)
            nextAddDestination(listOf(xianxia), emptyList()) shouldBe listOf(DEFAULT_CATEGORY_ROW)
        }

        @Test
        fun `an add records the categories a new title ends in`() {
            destinationIdsOf(CategoryAssignment.Delta(add = listOf(xianxia, chinese), remove = emptyList())) shouldBe
                listOf(xianxia, chinese)
            destinationIdsOf(CategoryAssignment.Replace(emptyList())) shouldBe listOf(DEFAULT_CATEGORY_ROW)
        }
    }

    @Nested
    inner class Labels {

        private val pair = { a: String, b: String -> "$a and $b" }

        @Test
        fun `the spoken list is never abbreviated`() {
            fullNameList(listOf("Xianxia"), ", ", pair) shouldBe "Xianxia"
            fullNameList(listOf("Xianxia", "Chinese"), ", ", pair) shouldBe "Xianxia and Chinese"
            fullNameList(listOf("Xianxia", "Chinese", "Murim", "Wuxia"), ", ", pair) shouldBe
                "Xianxia, Chinese, Murim and Wuxia"
        }

        @Test
        fun `the snackbar names two and counts the rest`() {
            val more = { a: String, b: String, n: Int -> "$a, $b and $n more" }
            shortNameList(listOf("Xianxia", "Chinese"), pair, more) shouldBe "Xianxia and Chinese"
            shortNameList(listOf("Xianxia", "Chinese", "Murim"), pair, more) shouldBe "Xianxia, Chinese and 1 more"
            shortNameList(emptyList(), pair, more) shouldBe ""
        }

        @Test
        fun `the pill counts the other categories and is capped`() {
            extraCountLabel(1) shouldBe null
            extraCountLabel(3) shouldBe "+2"
            extraCountLabel(500) shouldBe "+99"
        }

        @Test
        fun `initials take the first letter or digit`() {
            categoryInitial("xianxia") shouldBe "X"
            categoryInitial("  ¡Acción!") shouldBe "A"
            categoryInitial("2025") shouldBe "2"
            categoryInitial("★") shouldBe "★"
            categoryInitial("") shouldBe "?"
        }

        @Test
        fun `three discs at most, the third one counts the rest`() {
            stackedInitials(listOf("Xianxia", "Chinese", "Murim")) shouldBe (listOf("X", "C", "M") to 0)
            stackedInitials(listOf("Xianxia", "Chinese", "Murim", "Wuxia")) shouldBe (listOf("X", "C") to 2)
        }

        @Test
        fun `initials that collide take a second character`() {
            stackedInitials(listOf("QA", "QB")) shouldBe (listOf("QA", "QB") to 0)
            distinctInitials(listOf("Xianxia", "Xuanhuan", "Murim")) shouldBe listOf("Xi", "Xu", "M")
            distinctInitials(listOf("Shounen Ai", "Shoujo")) shouldBe listOf("SA", "Sh")
        }

        @Test
        fun `a second character already in use is skipped`() {
            distinctInitials(listOf("Quest", "Queen")) shouldBe listOf("Qu", "Qe")
            distinctInitials(listOf("Qa", "Qab", "Qb")) shouldBe listOf("Qa", "Qb", "Q")
        }

        @Test
        fun `names that cannot be told apart keep one character`() {
            distinctInitials(listOf("Q", "Q")) shouldBe listOf("Q", "Q")
            distinctInitials(listOf("¡Q!", "Q")) shouldBe listOf("Q", "Q")
        }

        @Test
        fun `a category keeps its colour and neighbours differ`() {
            categoryColorIndex(xianxia, 6) shouldBe categoryColorIndex(xianxia, 6)
            (1L..60L).map { categoryColorIndex(it, 6) }.distinct().size shouldBe 6
            (1L..60L).all { categoryColorIndex(it, 6) in 0 until 6 } shouldBe true
            (1L..5L).zipWithNext().any { (a, b) -> categoryColorIndex(a, 6) != categoryColorIndex(b, 6) } shouldBe true
        }
    }

    @Nested
    inner class Teleprompter {

        @Test
        fun `it rotates through the names and rests on the first after two loops`() {
            (0..7).map { teleprompterIndex(it, count = 3) } shouldBe listOf(0, 1, 2, 0, 1, 2, 0, 0)
            isTeleprompterDone(5, 3) shouldBe false
            isTeleprompterDone(6, 3) shouldBe true
        }

        @Test
        fun `one name never moves`() {
            teleprompterIndex(4, count = 1) shouldBe 0
            isTeleprompterDone(0, 1) shouldBe true
        }

        @Test
        fun `the lit mark is clamped to the marks drawn`() {
            teleprompterMark(index = 2, count = 3) shouldBe 2
            teleprompterMark(index = 8, count = 9) shouldBe MAX_TELEPROMPTER_MARKS - 1
            teleprompterMark(index = -1, count = 3) shouldBe 0
        }
    }

    @Nested
    inner class Styles {

        @Test
        fun `only Classic keeps the old target rules`() {
            AddButtonStyle.entries.filterNot { it.remembersDestination } shouldBe listOf(AddButtonStyle.CLASSIC)
        }

        @Test
        fun `fresh installs get the split button, upgrades keep Classic`() {
            DEFAULT_ADD_BUTTON_STYLE shouldBe AddButtonStyle.SPLIT
            addButtonStyleToPinOnUpgrade(isSet = false) shouldBe AddButtonStyle.CLASSIC
            addButtonStyleToPinOnUpgrade(isSet = true) shouldBe null
        }

        @Test
        fun `the split button moves Category to More, the others keep the bar`() {
            val ids = listOf(
                SelectionActionId.ADD_TO_LIBRARY,
                SelectionActionId.SET_CATEGORIES,
                SelectionActionId.REMOVE_FROM_LIBRARY,
            )
            val split = catalogActionOrder(AddButtonStyle.SPLIT, ids)
            split shouldBe listOf(
                SelectionActionId.ADD_TO_LIBRARY,
                SelectionActionId.REMOVE_FROM_LIBRARY,
                SelectionActionId.SET_CATEGORIES,
            )
            planActions(split, catalogPreferredVisible(AddButtonStyle.SPLIT), fontScale = 1f).visible shouldBe
                listOf(SelectionActionId.ADD_TO_LIBRARY)
            catalogActionOrder(AddButtonStyle.FIRST_NAME_COUNT, ids) shouldBe ids
            catalogPreferredVisible(AddButtonStyle.CLASSIC) shouldBe primaryActionCount(SelectionSurface.CATALOG)
        }
    }
}
