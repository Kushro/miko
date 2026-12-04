package eu.kanade.presentation.journal

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.journal.model.ActionKind
import tachiyomi.domain.journal.model.ActionReceipt
import tachiyomi.domain.journal.model.ChapterActionLabel

/** MIKO — R1.2 snackbar copy table (proposal 2.2.5 a), without Android resources. */
class ActionSnackbarCopyTest {

    private fun receipt(kind: ActionKind, applied: Int, skipped: Int = 0, label: String? = null) =
        ActionReceipt(1L, kind, applied, skipped, label, reversible = applied > 0, notUndoable = emptySet())

    @Test
    fun `adds name the destination and the titles that were already there`() {
        receipt(ActionKind.ADD_TO_LIBRARY, 1, label = "Reading").toCopy() shouldBe
            (ReceiptCopy.Added(1, "Reading") to 0)
        receipt(ActionKind.ADD_TO_LIBRARY, 12, skipped = 3, label = "Reading").toCopy() shouldBe
            (ReceiptCopy.Added(12, "Reading") to 3)
        receipt(ActionKind.ADD_TO_LIBRARY, 0, skipped = 3).toCopy() shouldBe (ReceiptCopy.AllSkipped(3) to 0)
    }

    @Test
    fun `a single destination is a move, anything else an update`() {
        receipt(ActionKind.SET_CATEGORIES, 10, label = "Action").toCopy() shouldBe
            (ReceiptCopy.Moved(10, "Action") to 0)
        receipt(ActionKind.SET_CATEGORIES, 10).toCopy() shouldBe (ReceiptCopy.CategoriesUpdated(10) to 0)
        receipt(ActionKind.SET_CATEGORIES, 0, skipped = 4).toCopy() shouldBe null
    }

    @Test
    fun `move to always names its target`() {
        receipt(ActionKind.MOVE_CATEGORIES, 1, label = "Later").toCopy() shouldBe (ReceiptCopy.Moved(1, "Later") to 0)
        // Null is "Default", named in the current language by the UI.
        receipt(ActionKind.MOVE_CATEGORIES, 10).toCopy() shouldBe (ReceiptCopy.Moved(10, null) to 0)
        receipt(ActionKind.MOVE_CATEGORIES, 0, skipped = 2, label = "Later").toCopy() shouldBe null
    }

    @Test
    fun `removals report only what was removed`() {
        receipt(ActionKind.REMOVE_FROM_LIBRARY, 2, skipped = 1).toCopy() shouldBe (ReceiptCopy.Removed(2) to 0)
    }

    @Test
    fun `chapter entries say how many chapters went which way`() {
        receipt(ActionKind.SET_READ, 8, skipped = 2, label = ChapterActionLabel.READ).toCopy() shouldBe
            (ReceiptCopy.ChaptersChanged(8, ChapterActionLabel.READ) to 0)
        receipt(ActionKind.SET_BOOKMARK, 3, label = ChapterActionLabel.BOOKMARKED).toCopy() shouldBe
            (ReceiptCopy.ChaptersChanged(3, ChapterActionLabel.BOOKMARKED) to 0)
        receipt(ActionKind.SET_READ, 0, skipped = 4, label = ChapterActionLabel.UNREAD).toCopy() shouldBe null
    }
}
