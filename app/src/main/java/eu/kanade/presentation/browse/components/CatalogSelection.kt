package eu.kanade.presentation.browse.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import eu.kanade.domain.selection.AddButtonStyle
import eu.kanade.domain.selection.AddDestination
import eu.kanade.domain.selection.DEFAULT_CATEGORY_ROW
import eu.kanade.domain.selection.QuickAddTarget
import eu.kanade.domain.selection.SelectionActionId
import eu.kanade.domain.selection.SelectionContext
import eu.kanade.domain.selection.SelectionSurface
import eu.kanade.domain.selection.catalogActionOrder
import eu.kanade.domain.selection.catalogPreferredVisible
import eu.kanade.domain.selection.decodeAddDestination
import eu.kanade.domain.selection.quickAddTarget
import eu.kanade.domain.selection.resolveAddDestination
import eu.kanade.domain.selection.selectionActionIds
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.SelectionAction
import eu.kanade.presentation.components.SelectionActionBar
import eu.kanade.presentation.components.SelectionTopBar
import eu.kanade.tachiyomi.ui.browse.BulkFavoriteScreenModel
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/*
 * MIKO — R1.4/R1.5: the selection chrome shared by every catalog surface (source catalog, source
 * feed, global search, feed, related titles), each wired to its own `BulkFavoriteScreenModel`.
 * A screen swaps `BulkSelectionToolbar` for [CatalogSelectionTopBar] and adds
 * [CatalogSelectionActionBar] as its bottom bar, each inside a one-call `// MIKO` island.
 */

/**
 * Contextual top bar of a catalog selection; [visibleMangas] are the loaded titles in screen
 * order, for "Select all" and "Invert selection" (each one state update).
 */
@Composable
fun CatalogSelectionTopBar(
    bulkFavoriteScreenModel: BulkFavoriteScreenModel,
    state: BulkFavoriteScreenModel.State,
    visibleMangas: () -> List<Manga>,
    modifier: Modifier = Modifier,
) {
    val saved = state.selection.count(Manga::favorite)
    val fresh = state.selection.size - saved
    // One-time hint (C1-30): while a first selection holds a single title, the supporting line
    // says how to take a range. It is marked as seen when that selection closes.
    val hintPreference = remember { Injekt.get<SourcePreferences>().selectionRangeHintShown() }
    val hintSeen by hintPreference.collectAsState()
    // Not state: it only decides what onDispose writes, so setting it never recomposes.
    val hintDisplayed = remember { BooleanArray(1) }
    val showHint = !hintSeen && state.selection.size == 1
    if (showHint) hintDisplayed[0] = true
    DisposableEffect(hintPreference) {
        onDispose { if (hintDisplayed[0]) hintPreference.set(true) }
    }
    // "12 new · 3 already in your library", only for mixed selections (2.3.3).
    val supporting = when {
        saved > 0 && fresh > 0 ->
            pluralStringResource(MKMR.plurals.selection_new_count, fresh, fresh) + " · " +
                pluralStringResource(MKMR.plurals.selection_saved_count, saved, saved)
        // Batch K (mockup 03): when every title is already saved, "Add" is disabled; say why
        saved > 0 -> pluralStringResource(MKMR.plurals.selection_all_saved, saved, saved)
        else -> null
    }
    SelectionTopBar(
        modifier = modifier,
        selectedCount = state.selection.size,
        supportingText = supporting,
        // Its own wrapping line under the bar: as the subtitle it was cut (B-09).
        hintText = if (showHint) stringResource(MKMR.strings.selection_range_hint) else null,
        isRunning = state.isRunning,
        onClose = { bulkFavoriteScreenModel.toggleSelectionMode(false) },
        onSelectAll = { bulkFavoriteScreenModel.selectAll(visibleMangas()) },
        onInvertSelection = { bulkFavoriteScreenModel.invertSelection(visibleMangas()) },
    )
}

/**
 * Bottom bar of a catalog selection (table 2.3.4): "Add to ‹Reading›" as an extended FAB (the
 * default category, else the categories last used, else "Add…" which opens the sheet),
 * "Category…", and under "More" "Remove from library" when the selection has saved titles.
 */
@Composable
fun CatalogSelectionActionBar(
    bulkFavoriteScreenModel: BulkFavoriteScreenModel,
    state: BulkFavoriteScreenModel.State,
    modifier: Modifier = Modifier,
) {
    val libraryPreferences = remember { Injekt.get<LibraryPreferences>() }
    val getCategories = remember { Injekt.get<GetCategories>() }
    val defaultCategory by libraryPreferences.defaultCategory().collectAsState()
    val lastUsed by libraryPreferences.lastUsedCategories().collectAsState()
    val allCategories by remember { getCategories.subscribe() }.collectAsState(initial = emptyList())
    val categories = remember(allCategories) { allCategories.filterNot(Category::isSystemCategory) }

    val target = quickAddTarget(defaultCategory, lastUsed, categories.mapTo(HashSet()) { it.id })
    // MIKO: the FAB cuts only the category name ("Add to «Rea…»"), never the verb (F1-02, F7-01).
    val addTargetName = when (target) {
        QuickAddTarget.Ask -> null
        is QuickAddTarget.Categories -> when (target.ids.size) {
            0 -> stringResource(MKMR.strings.category_default_name)
            1 -> categories.find { it.id == target.ids.single() }?.name.orEmpty()
            else -> null
        }
    }
    val addLabel = when {
        target == QuickAddTarget.Ask -> stringResource(MKMR.strings.selection_add_ask)
        addTargetName != null -> stringResource(MKMR.strings.selection_add_to, addTargetName)
        else -> {
            val count = (target as QuickAddTarget.Categories).ids.size
            pluralStringResource(MKMR.plurals.selection_add_to_categories, count, count)
        }
    }

    val hasSaved = state.selection.any(Manga::favorite)
    val hasNew = state.selection.any { !it.favorite }
    // MIKO --> annex Request 1: the "Add" button style and the destination it remembers
    val uiPreferences = remember { Injekt.get<UiPreferences>() }
    val addButtonStyle by uiPreferences.addButtonStyle().collectAsState()
    val addButton = rememberAddButtonModel(
        style = addButtonStyle,
        state = state,
        defaultCategory = defaultCategory,
        categories = categories,
    )
    val ids = catalogActionOrder(
        addButtonStyle,
        selectionActionIds(SelectionSurface.CATALOG, SelectionContext(hasSavedTitles = hasSaved)),
    )
    // MIKO <--
    val actions = ids.map { id ->
        when (id) {
            SelectionActionId.ADD_TO_LIBRARY -> SelectionAction(
                id = id,
                label = addLabel,
                ellipsizedPart = addTargetName,
                icon = Icons.Outlined.LibraryAdd,
                // Adding never touches saved titles, so a selection of only saved ones has nothing to add.
                enabled = hasNew && !state.isRunning,
                onClick = { bulkFavoriteScreenModel.addFavorite() },
                // MIKO --> annex Request 1
                fab = if (addButton == null) {
                    null
                } else {
                    { barEnabled, showIcon, fabModifier ->
                        AddDestinationButton(
                            model = addButton,
                            addEnabled = barEnabled && hasNew && !state.isRunning,
                            changeEnabled = barEnabled && !state.isRunning,
                            showIcon = showIcon,
                            onAdd = {
                                if (addButton.asks) {
                                    bulkFavoriteScreenModel.openAddDestinationSheet(addOnConfirm = true)
                                } else {
                                    bulkFavoriteScreenModel.addFavorite()
                                }
                            },
                            onChangeDestination = {
                                bulkFavoriteScreenModel.openAddDestinationSheet(addOnConfirm = false)
                            },
                            modifier = fabModifier,
                        )
                    }
                },
                // MIKO <--
            )
            SelectionActionId.SET_CATEGORIES -> SelectionAction(
                id = id,
                label = stringResource(MKMR.strings.selection_category_catalog),
                icon = Icons.AutoMirrored.Outlined.Label,
                enabled = !state.isRunning,
                onClick = bulkFavoriteScreenModel::openCategorySheet,
            )
            else -> SelectionAction(
                id = id,
                label = stringResource(MKMR.strings.selection_remove_from_library),
                icon = Icons.Outlined.BookmarkRemove,
                enabled = !state.isRunning,
                onClick = bulkFavoriteScreenModel::removeSelectionFromLibrary,
            )
        }
    }
    SelectionActionBar(
        modifier = modifier,
        visible = state.selectionMode,
        selectedCount = state.selection.size,
        actions = actions,
        // MIKO: annex Request 1, 1e keeps only "More" beside the split button
        preferredVisible = catalogPreferredVisible(addButtonStyle),
        primaryAsFab = true,
    )
}

// MIKO --> annex Request 1
/**
 * The styled "Add" button's model, or null for "Classic" (the plain extended FAB above). The
 * destination is `miko_add_destination` resolved against the categories that still exist.
 */
@Composable
private fun rememberAddButtonModel(
    style: AddButtonStyle,
    state: BulkFavoriteScreenModel.State,
    defaultCategory: Int,
    categories: List<Category>,
): AddButtonModel? {
    if (!style.remembersDestination) return null
    val libraryPreferences = remember { Injekt.get<LibraryPreferences>() }
    val stored by libraryPreferences.addButtonDestination().collectAsState()
    val defaultName = stringResource(MKMR.strings.category_default_name)
    val destination = remember(stored, defaultCategory, categories) {
        resolveAddDestination(
            stored = decodeAddDestination(stored),
            defaultCategory = defaultCategory,
            userCategoryIds = categories.mapTo(HashSet()) { it.id },
        )
    }
    val ids = (destination as? AddDestination.Categories)?.ids.orEmpty()
    val names = remember(ids, categories, defaultName) {
        ids.map { id ->
            if (id == DEFAULT_CATEGORY_ROW) defaultName else categories.find { it.id == id }?.name.orEmpty()
        }
    }
    return AddButtonModel(
        style = style,
        names = names,
        ids = ids,
        freshCount = state.selection.count { !it.favorite },
        sheetOpen = state.dialog is BulkFavoriteScreenModel.Dialog.AddDestinationSheet,
        selectionKey = state.selectedIds.hashCode(),
    )
}
// MIKO <--

/**
 * The toolbar entry that starts a selection without a long-press (C1-04). With "Select" the
 * long-press already does it, so there is none (null). With "Quick add" it is a text entry,
 * "Select", in the overflow menu instead of the inherited unlabelled icon. While a bulk add runs
 * it shows the progress spinner, as the inherited `bulkSelectionButton` does.
 */
@Composable
fun catalogSelectionButton(
    isRunning: Boolean,
    toggleSelectionMode: () -> Unit,
): AppBar.AppBarAction? {
    val sourcePreferences = remember { Injekt.get<SourcePreferences>() }
    val longPress by sourcePreferences.catalogLongPress().collectAsState()
    return when {
        isRunning -> bulkSelectionButton(isRunning = true, toggleSelectionMode = toggleSelectionMode)
        longPress == SourcePreferences.CatalogLongPress.SELECT -> null
        else -> AppBar.OverflowAction(
            title = stringResource(MKMR.strings.selection_select),
            onClick = toggleSelectionMode,
        )
    }
}
