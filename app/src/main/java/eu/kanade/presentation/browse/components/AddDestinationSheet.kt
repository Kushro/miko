package eu.kanade.presentation.browse.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import eu.kanade.domain.selection.CategoryCheck
import eu.kanade.domain.selection.DEFAULT_CATEGORY_ROW
import eu.kanade.domain.selection.decodeAddDestination
import eu.kanade.presentation.category.components.CategorySheet
import eu.kanade.tachiyomi.ui.browse.BulkFavoriteScreenModel
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * MIKO — annex Request 1: the category sheet in its two "Add" button modes (multi-select, the
 * inherited rows and "New category"):
 * - destination ([BulkFavoriteScreenModel.Dialog.AddDestinationSheet.addOnConfirm] false), from
 *   the long-press, the 1e chevron or TalkBack's "Change destination": "Where does the button
 *   add?", the current destination checked, "Use N categories" saves without adding;
 * - first use (true): "Which categories do you add them to?", nothing checked, "Add 12 to
 *   Xianxia" adds the new titles and remembers the choice in one step.
 */
@Composable
fun AddDestinationSheet(
    dialog: BulkFavoriteScreenModel.Dialog.AddDestinationSheet,
    onDismiss: () -> Unit,
    onSave: (checked: List<Long>) -> Unit,
    onAdd: (mangas: List<Manga>, checked: List<Long>) -> Unit,
) {
    val context = LocalContext.current
    val libraryPreferences = remember { Injekt.get<LibraryPreferences>() }
    val getCategories = remember { Injekt.get<GetCategories>() }
    val allCategories by remember { getCategories.subscribe() }.collectAsState(initial = emptyList())
    val names = remember(allCategories) {
        allCategories.filterNot(Category::isSystemCategory).associate { it.id to it.name }
    }
    val defaultName = stringResource(MKMR.strings.category_default_name)
    val fresh = dialog.mangas.count { !it.favorite }

    val initial = remember(dialog) {
        if (dialog.addOnConfirm) {
            mapOf(DEFAULT_CATEGORY_ROW to CategoryCheck.NONE)
        } else {
            currentDestinationChecks(
                stored = decodeAddDestination(libraryPreferences.addButtonDestination().get()),
                defaultCategory = libraryPreferences.defaultCategory().get(),
            )
        }
    }
    val nameOf: (Long) -> String = { id -> if (id == DEFAULT_CATEGORY_ROW) defaultName else names[id].orEmpty() }

    CategorySheet(
        title = stringResource(
            if (dialog.addOnConfirm) MKMR.strings.add_button_first_title else MKMR.strings.add_button_sheet_title,
        ),
        supportingText = stringResource(
            if (dialog.addOnConfirm) MKMR.strings.add_button_first_summary else MKMR.strings.add_button_sheet_summary,
        ),
        initial = initial,
        confirmLabel = "",
        onDismissRequest = onDismiss,
        onConfirm = {},
        checkedLabel = { checked ->
            when {
                !dialog.addOnConfirm ->
                    pluralStringResource(MKMR.plurals.add_button_sheet_use, checked.size, checked.size)
                checked.isEmpty() -> pluralStringResource(MKMR.plurals.add_button_sheet_add_n, fresh, fresh)
                else -> pluralStringResource(
                    MKMR.plurals.add_button_sheet_add_n_to,
                    fresh,
                    fresh,
                    context.categoryNamesShort(checked.map(nameOf)),
                )
            }
        },
        onConfirmChecked = { checked ->
            if (dialog.addOnConfirm) onAdd(dialog.mangas, checked) else onSave(checked)
        },
    )
}

/** The rows checked when the destination sheet opens: what the button adds to today. */
private fun currentDestinationChecks(stored: List<Long>, defaultCategory: Int): Map<Long, CategoryCheck> {
    val ids = stored.ifEmpty { if (defaultCategory >= 0) listOf(defaultCategory.toLong()) else emptyList() }
    val checks = ids.associateWith { CategoryCheck.CHECKED }
    return checks + (DEFAULT_CATEGORY_ROW to (checks[DEFAULT_CATEGORY_ROW] ?: CategoryCheck.NONE))
}
