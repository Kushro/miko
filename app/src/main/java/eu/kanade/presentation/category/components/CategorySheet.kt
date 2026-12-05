package eu.kanade.presentation.category.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.domain.selection.CategoryCheck
import eu.kanade.domain.selection.DEFAULT_CATEGORY_ROW
import eu.kanade.domain.selection.alwaysUseCandidate
import eu.kanade.domain.selection.checksFromLastUsed
import eu.kanade.domain.selection.lastUsedFrom
import eu.kanade.domain.selection.sheetAssignment
import eu.kanade.domain.selection.toggleCategoryRow
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.components.MikoSheetHandle
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.domain.category.interactor.CreateCategoryWithName
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.journal.model.CategoryAssignment
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** Above this many categories the sheet shows "Search category". */
private const val SEARCH_THRESHOLD = 8

/**
 * MIKO — R1.6: the category sheet (proposal 2.3.5) that replaces the "Set categories" dialog at
 * its five call sites. The title names the subject; "Default" is the first row; rows are tri-state
 * when the selection is heterogeneous, each row one toggleable with `Role.Checkbox`; "+ New
 * category" creates one inline and leaves it checked; "Don't ask again; always use «X»" (when
 * [offerAlwaysUse] and exactly one category is checked) writes `LibraryPreferences.defaultCategory`.
 * Every confirm remembers the checked rows in `miko_last_used_categories`.
 *
 * [initial] is keyed by category id, [DEFAULT_CATEGORY_ROW] for "Default"; missing rows are
 * unchecked, and an empty map means "Default". With [preselectLastUsed] and nothing checked in
 * [initial], the last used categories are preselected. The categories themselves are read here, so
 * one created inline shows up at once. The sheet never writes titles: [onConfirm] gets the
 * [CategoryAssignment] for the caller to pass to `LibraryActions`.
 */
@Composable
fun CategorySheet(
    title: String,
    initial: Map<Long, CategoryCheck>,
    confirmLabel: String,
    onDismissRequest: () -> Unit,
    onConfirm: (CategoryAssignment) -> Unit,
    supportingText: String? = null,
    offerAlwaysUse: Boolean = false,
    preselectLastUsed: Boolean = false,
    // MIKO --> annex Request 1: the "Add" button's destination sheet. [checkedLabel] names the
    // confirm button from the checked rows ("Use 2 categories", "Add 12 to Xianxia") and disables
    // it while nothing is checked; [onConfirmChecked] gets those rows (Default as 0), display order.
    checkedLabel: (@Composable (checked: List<Long>) -> String)? = null,
    onConfirmChecked: ((checked: List<Long>) -> Unit)? = null,
    // MIKO <--
) {
    val libraryPreferences = remember { Injekt.get<LibraryPreferences>() }
    val getCategories = remember { Injekt.get<GetCategories>() }
    val createCategory = remember { Injekt.get<CreateCategoryWithName>() }
    val scope = rememberCoroutineScope()

    val allCategories by remember { getCategories.subscribe() }.collectAsState(initial = emptyList())
    val categories = remember(allCategories) { allCategories.filterNot(Category::isSystemCategory) }

    val base = remember { initial.ifEmpty { mapOf(DEFAULT_CATEGORY_ROW to CategoryCheck.CHECKED) } }
    var states by remember {
        val nothingChosen = base.none { (id, check) -> id != DEFAULT_CATEGORY_ROW && check != CategoryCheck.NONE }
        val remembered = if (preselectLastUsed && nothingChosen) {
            // Existence is checked again on confirm, once the categories are loaded.
            val lastUsed = libraryPreferences.lastUsedCategories().get()
            checksFromLastUsed(lastUsed, lastUsed.mapNotNullTo(HashSet(), String::toLongOrNull))
        } else {
            emptyMap()
        }
        val start = if (remembered.isEmpty()) {
            base
        } else {
            remembered + (DEFAULT_CATEGORY_ROW to (remembered[DEFAULT_CATEGORY_ROW] ?: CategoryCheck.NONE))
        }
        mutableStateOf(start)
    }
    var query by rememberSaveable { mutableStateOf("") }
    var alwaysUse by remember { mutableStateOf(false) }

    val existingIds = remember(categories) { categories.mapTo(HashSet()) { it.id } + DEFAULT_CATEGORY_ROW }
    val visibleStates = states.filterKeys { it in existingIds }
    val candidate = alwaysUseCandidate(visibleStates).takeIf { offerAlwaysUse }
    val candidateName = candidate?.let { id ->
        if (id == DEFAULT_CATEGORY_ROW) {
            stringResource(MKMR.strings.category_default_name)
        } else {
            categories.find { it.id == id }?.name
        }
    }

    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(modifier = Modifier.heightIn(max = sheetMaxHeight())) {
            // Batch K (mockup 04): the same handle as the reader sheet
            MikoSheetHandle(onDismiss = onDismissRequest)
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp),
            )
            if (supportingText != null) {
                Text(
                    text = supportingText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
            }
            if (categories.size > SEARCH_THRESHOLD) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(MKMR.strings.category_sheet_search)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
            val shown = remember(categories, query) {
                if (query.isBlank()) categories else categories.filter { it.name.contains(query, ignoreCase = true) }
            }
            // L18: as tall as its rows, up to what the sheet leaves, so the buttons follow the
            // list instead of sitting at the bottom of a fixed 70 % sheet (tablet bug 4)
            LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                if (query.isBlank()) {
                    item(key = "default") {
                        CategoryCheckRow(
                            name = stringResource(MKMR.strings.category_default_name),
                            check = states[DEFAULT_CATEGORY_ROW] ?: CategoryCheck.NONE,
                            onClick = { states = toggleCategoryRow(states, base, DEFAULT_CATEGORY_ROW) },
                        )
                    }
                }
                items(shown, key = { it.id }) { category ->
                    CategoryCheckRow(
                        name = category.name,
                        check = states[category.id] ?: CategoryCheck.NONE,
                        onClick = { states = toggleCategoryRow(states, base, category.id) },
                    )
                }
                item(key = "new") {
                    NewCategoryRow(
                        label = stringResource(MKMR.strings.category_sheet_new),
                        onCreate = { name ->
                            scope.launch {
                                val id = createOrFindCategory(name, getCategories, createCategory) ?: return@launch
                                if (states[id] != CategoryCheck.CHECKED) {
                                    states = toggleCategoryRow(states + (id to CategoryCheck.NONE), base, id)
                                }
                            }
                        },
                    )
                }
            }
            if (candidate != null && candidateName != null) {
                // Batch I (mockup 04): a divider sets the choice apart from the categories
                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .toggleable(value = alwaysUse, role = Role.Checkbox, onValueChange = { alwaysUse = it })
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = alwaysUse, onCheckedChange = null)
                    // Batch H (mockup 04): "No volver a preguntar" over "Usar siempre «Leyendo» al añadir"
                    Column(modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp)) {
                        Text(
                            text = stringResource(MKMR.strings.category_sheet_always_title),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = stringResource(MKMR.strings.category_sheet_always_summary, candidateName),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            // MIKO --> annex Request 1
            val checkedIds = remember(visibleStates, categories) {
                (listOf(DEFAULT_CATEGORY_ROW) + categories.map { it.id })
                    .filter { visibleStates[it] == CategoryCheck.CHECKED }
            }
            // MIKO <--
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(onClick = onDismissRequest) {
                    Text(stringResource(MR.strings.action_cancel))
                }
                // Batch G (mockups 04/06): the confirm action is the filled primary button
                Button(
                    onClick = {
                        libraryPreferences.lastUsedCategories().set(lastUsedFrom(visibleStates))
                        if (alwaysUse && candidate != null) {
                            libraryPreferences.defaultCategory().set(candidate.toInt())
                        }
                        onConfirm(sheetAssignment(base.filterKeys { it in existingIds }, visibleStates))
                        // MIKO: annex Request 1
                        onConfirmChecked?.invoke(checkedIds)
                        onDismissRequest()
                    },
                    // MIKO: annex Request 1, a destination needs at least one row
                    enabled = checkedLabel == null || checkedIds.isNotEmpty(),
                ) {
                    // MIKO: annex Request 1
                    Text(checkedLabel?.invoke(checkedIds) ?: confirmLabel)
                }
            }
        }
    }
}

@Composable
private fun CategoryCheckRow(
    name: String,
    check: CategoryCheck,
    onClick: () -> Unit,
) {
    val toggleState = when (check) {
        CategoryCheck.CHECKED -> ToggleableState.On
        CategoryCheck.MIXED -> ToggleableState.Indeterminate
        CategoryCheck.NONE -> ToggleableState.Off
    }
    val mixedDescription = stringResource(MKMR.strings.category_sheet_mixed)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            // One focusable row (C3-03): the checkbox inside has no click handler of its own.
            .triStateToggleable(state = toggleState, role = Role.Checkbox, onClick = onClick)
            .then(
                if (check == CategoryCheck.MIXED) {
                    Modifier.semantics { stateDescription = mixedDescription }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TriStateCheckbox(state = toggleState, onClick = null)
        Text(
            text = name,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 16.dp),
        )
    }
}

/**
 * "+ New category": a row that turns into an inline text field; "Done" on the keyboard creates
 * the category. Shared with [MoveToCategorySheet].
 */
@Composable
internal fun NewCategoryRow(
    label: String,
    onCreate: (String) -> Unit,
    onClickLabel: String? = null,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    if (!editing) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClickLabel = onClickLabel) { editing = true }
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Batch H (mockup 04): the new-category action in the primary colour
            Icon(Icons.Outlined.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp),
            )
        }
    } else {
        // Tapping the row focuses the field and opens the keyboard at once (no second tap).
        val focusRequester = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(focusRequester) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = { Text(stringResource(MKMR.strings.category_sheet_new_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty()) {
                        onCreate(trimmed)
                        name = ""
                        editing = false
                    }
                },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .focusRequester(focusRequester),
        )
    }
}

/**
 * Creates the category [name] (or reuses an existing one with that name) and returns its id.
 * `CreateCategoryWithName` returns the category before insertion (id 0), so the id is read back.
 */
internal suspend fun createOrFindCategory(
    name: String,
    getCategories: GetCategories,
    createCategory: CreateCategoryWithName,
): Long? {
    getCategories.await().firstOrNull { !it.isSystemCategory && it.name.equals(name, ignoreCase = true) }
        ?.let { return it.id }
    if (createCategory.await(name) !is CreateCategoryWithName.Result.Success) return null
    return getCategories.await().filter { !it.isSystemCategory && it.name == name }.maxOfOrNull { it.id }
}

/**
 * The inherited dialog state as sheet rows: checked stays checked, the inherited "mixed" marker
 * (`TriState.Exclude`) becomes [CategoryCheck.MIXED]. "Default" is checked when nothing else is.
 */
fun List<CheckboxState<Category>>.toCategoryChecks(): Map<Long, CategoryCheck> {
    val checks = associate { state ->
        state.value.id to when (state) {
            is CheckboxState.State.Checked, is CheckboxState.TriState.Include -> CategoryCheck.CHECKED
            is CheckboxState.TriState.Exclude -> CategoryCheck.MIXED
            else -> CategoryCheck.NONE
        }
    }.filterKeys { it != DEFAULT_CATEGORY_ROW }
    val anyChosen = checks.values.any { it != CategoryCheck.NONE }
    return checks + (DEFAULT_CATEGORY_ROW to if (anyChosen) CategoryCheck.NONE else CategoryCheck.CHECKED)
}

/**
 * The most the sheet may take: 70 % of the screen height in portrait, the whole height when it is
 * compact (landscape phone). The sheet itself wraps its content below that.
 */
@Composable
internal fun sheetMaxHeight(): Dp {
    val screenHeight = LocalConfiguration.current.screenHeightDp
    return if (screenHeight < COMPACT_HEIGHT_DP) screenHeight.dp else (screenHeight * 0.7f).dp
}

private const val COMPACT_HEIGHT_DP = 480
