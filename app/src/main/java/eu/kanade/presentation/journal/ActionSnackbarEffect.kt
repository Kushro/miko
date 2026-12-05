package eu.kanade.presentation.journal

import android.content.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.navigator.LocalNavigator
import eu.kanade.presentation.browse.components.categoryNamesShort
import eu.kanade.tachiyomi.ui.activity.ActivityScreen
import kotlinx.coroutines.flow.collectLatest
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.journal.ActionJournal
import tachiyomi.domain.journal.model.ActionEffect
import tachiyomi.domain.journal.model.ActionKind
import tachiyomi.domain.journal.model.ActionReceipt
import tachiyomi.domain.journal.model.ChapterActionLabel
import tachiyomi.domain.journal.model.JournalCodec
import tachiyomi.domain.journal.model.RevertResult
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * MIKO — shows the "Undo" snackbar for every action the journal records (R1.2), on the screen's
 * own [snackbarHostState]. One line per screen:
 *
 * ```
 * // MIKO -->
 * ActionSnackbarEffect(snackbarHostState)
 * // MIKO <--
 * ```
 *
 * A new receipt replaces the visible snackbar (`collectLatest`); the replaced one can still be
 * undone from the Activity screen. The undo itself runs non-cancellable inside the journal, so
 * leaving the screen does not cut it in half.
 */
@Composable
fun ActionSnackbarEffect(snackbarHostState: SnackbarHostState) {
    val context = LocalContext.current
    val journal = remember { Injekt.get<ActionJournal>() }
    val navigator = LocalNavigator.current
    LaunchedEffect(snackbarHostState, journal) {
        journal.receipts.collectLatest { receipt ->
            val message = context.receiptMessage(receipt) ?: return@collectLatest
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = if (receipt.reversible) context.stringResource(MR.strings.action_undo) else null,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                val outcome = journal.revert(receipt.actionId)
                // Batch K (mockup 04): a partial undo offers "View", the action's row in Activity
                val view = outcome is RevertResult.Partial && navigator != null &&
                    navigator.lastItem !is ActivityScreen
                val revertResult = snackbarHostState.showSnackbar(
                    message = context.revertMessage(outcome),
                    actionLabel = if (view) context.stringResource(MKMR.strings.journal_undo_partial_view) else null,
                    duration = if (view) SnackbarDuration.Long else SnackbarDuration.Short,
                )
                if (view && revertResult == SnackbarResult.ActionPerformed) navigator?.push(ActivityScreen())
            }
        }
    }
}

/**
 * What a receipt says, independent of Android resources, so the copy rules are unit-tested. Also
 * the title of the matching row in the Activity screen (R1.3).
 */
sealed interface ReceiptCopy {
    data class Added(val count: Int, val label: String?) : ReceiptCopy
    data class AllSkipped(val count: Int) : ReceiptCopy
    /** [label] is the target category; null is the default category, named in the current language. */
    data class Moved(val count: Int, val label: String?) : ReceiptCopy
    data class CategoriesUpdated(val count: Int) : ReceiptCopy
    data class Removed(val count: Int) : ReceiptCopy

    /** "8 chapters marked as read"; [label] is a [ChapterActionLabel]. */
    data class ChaptersChanged(val count: Int, val label: String) : ReceiptCopy
}

/** Null when there is nothing to say (e.g. a recategorisation that changed nothing). */
internal fun ActionReceipt.toCopy(): Pair<ReceiptCopy, Int>? {
    // Local copy: no smart cast on a property declared in another module.
    val label = labelArg
    val copy = when (kind) {
        ActionKind.ADD_TO_LIBRARY -> when {
            applied > 0 -> ReceiptCopy.Added(applied, label)
            skipped > 0 -> return ReceiptCopy.AllSkipped(skipped) to 0
            else -> null
        }
        ActionKind.REMOVE_FROM_LIBRARY -> ReceiptCopy.Removed(applied).takeIf { applied > 0 }
        ActionKind.SET_CATEGORIES -> when {
            applied == 0 -> null
            label != null -> ReceiptCopy.Moved(applied, label)
            else -> ReceiptCopy.CategoriesUpdated(applied)
        }
        // MIKO: "Move to…" always names its target, whatever set each title ends in (2.3.6).
        ActionKind.MOVE_CATEGORIES -> ReceiptCopy.Moved(applied, label).takeIf { applied > 0 }
        ActionKind.SET_READ, ActionKind.SET_BOOKMARK ->
            if (applied > 0 && label != null) ReceiptCopy.ChaptersChanged(applied, label) else null
        else -> null
    } ?: return null
    // Only adds report the titles they left alone ("12 added to Reading; 3 were already there").
    val note = if (kind == ActionKind.ADD_TO_LIBRARY) skipped else 0
    return copy to note
}

private fun Context.receiptMessage(receipt: ActionReceipt): String? {
    val (copy, skippedNote) = receipt.toCopy() ?: return null
    val main = receiptCopyText(copy)
    // MIKO: marking read with "delete after manually marked as read" says the downloads went away.
    if (copy is ReceiptCopy.ChaptersChanged && ActionEffect.DOWNLOADS in receipt.notUndoable) {
        return stringResource(
            MKMR.strings.journal_message_with_note,
            main,
            stringResource(MKMR.strings.journal_downloads_deleted),
        )
    }
    if (skippedNote <= 0) return main
    val note = pluralStringResource(MKMR.plurals.journal_already_in_library, skippedNote, skippedNote)
    return stringResource(MKMR.strings.journal_message_with_note, main, note)
}

/** Shared by the snackbar and the Activity screen rows, so both say exactly the same. */
internal fun Context.receiptCopyText(copy: ReceiptCopy): String = when (copy) {
    is ReceiptCopy.Added -> when {
        // MIKO --> annex Request 1: "12 titles added to Xianxia and Chinese" (and "… and 1 more")
        copy.label != null && JournalCodec.decodeCategoryList(copy.label).size > 1 -> pluralStringResource(
            MKMR.plurals.add_button_snackbar_added,
            copy.count,
            copy.count,
            categoryNamesShort(JournalCodec.decodeCategoryList(copy.label)),
        )
        // MIKO <--
        copy.count == 1 && copy.label != null -> stringResource(MKMR.strings.journal_added_to_category, copy.label)
        copy.count == 1 -> stringResource(MKMR.strings.journal_added_to_library)
        copy.label != null ->
            pluralStringResource(MKMR.plurals.journal_added_n_to_category, copy.count, copy.count, copy.label)
        else -> pluralStringResource(MKMR.plurals.journal_added_n_to_library, copy.count, copy.count)
    }
    is ReceiptCopy.AllSkipped ->
        pluralStringResource(MKMR.plurals.journal_all_already_in_library, copy.count, copy.count)
    is ReceiptCopy.Moved -> pluralStringResource(
        MKMR.plurals.journal_moved_n_to_category,
        copy.count,
        copy.count,
        copy.label ?: stringResource(MKMR.strings.category_default_name),
    )
    is ReceiptCopy.CategoriesUpdated ->
        pluralStringResource(MKMR.plurals.journal_categories_updated, copy.count, copy.count)
    is ReceiptCopy.Removed -> if (copy.count == 1) {
        stringResource(MKMR.strings.journal_removed_from_library)
    } else {
        pluralStringResource(MKMR.plurals.journal_removed_n_from_library, copy.count, copy.count)
    }
    is ReceiptCopy.ChaptersChanged -> when (copy.label) {
        ChapterActionLabel.READ -> MKMR.plurals.journal_chapters_marked_read
        ChapterActionLabel.UNREAD -> MKMR.plurals.journal_chapters_marked_unread
        ChapterActionLabel.BOOKMARKED -> MKMR.plurals.journal_chapters_bookmarked
        ChapterActionLabel.UNBOOKMARKED -> MKMR.plurals.journal_chapters_unbookmarked
        else -> MKMR.plurals.activity_changed_n
    }.let { plural -> pluralStringResource(plural, copy.count, copy.count) }
}

internal fun Context.revertMessage(result: RevertResult): String = when (result) {
    is RevertResult.Done -> stringResource(MKMR.strings.journal_undone)
    is RevertResult.Partial -> {
        val changed = result.total - result.reverted
        pluralStringResource(MKMR.plurals.journal_undo_partial, changed, result.reverted, result.total, changed)
    }
    RevertResult.NothingToRevert -> stringResource(MKMR.strings.journal_nothing_to_undo)
    is RevertResult.NotReversible -> when (result.reason) {
        ActionEffect.RESTORE, ActionEffect.SYNC -> stringResource(MKMR.strings.journal_undo_not_possible_restore)
        else -> stringResource(MKMR.strings.journal_undo_not_possible)
    }
}
