package eu.kanade.presentation.category.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import eu.kanade.domain.selection.DEFAULT_CATEGORY_ROW
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.components.MikoSheetHandle
import kotlinx.coroutines.launch
import tachiyomi.domain.category.interactor.CreateCategoryWithName
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * MIKO — R1.6: "Move to…" (proposal 2.3.6), a single-choice list where tapping a row applies the
 * move and closes the sheet; the "Undo" snackbar is the confirmation. No checkboxes and no radio
 * buttons: the current category carries a check mark plus the note "They're here" and cannot be
 * tapped; every other row is a `Role.Button` whose click label is "Move to ‹X›".
 *
 * [sourceCategoryId] is the category of the active tab ([DEFAULT_CATEGORY_ROW] for "Default"), or
 * null when the library is grouped by something else or the selection comes from a search across
 * categories (case 4: the move replaces every category, and the sheet says so). The caller turns
 * the chosen id into an assignment with `moveAssignment` and writes it through `LibraryActions`.
 */
@Composable
fun MoveToCategorySheet(
    count: Int,
    sourceCategoryId: Long?,
    onDismissRequest: () -> Unit,
    onMove: (targetCategoryId: Long) -> Unit,
) {
    val getCategories = remember { Injekt.get<GetCategories>() }
    val createCategory = remember { Injekt.get<CreateCategoryWithName>() }
    val scope = rememberCoroutineScope()
    val allCategories by remember { getCategories.subscribe() }.collectAsState(initial = emptyList())
    val categories = remember(allCategories) { allCategories.filterNot(Category::isSystemCategory) }

    val defaultName = stringResource(MKMR.strings.category_default_name)
    val sourceName = when (sourceCategoryId) {
        null -> null
        DEFAULT_CATEGORY_ROW -> defaultName
        else -> categories.find { it.id == sourceCategoryId }?.name
    }
    val move: (Long) -> Unit = { target ->
        onMove(target)
        onDismissRequest()
    }

    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(modifier = Modifier.heightIn(max = sheetMaxHeight())) {
            // Batch K (mockup 06): the same handle as the reader sheet
            MikoSheetHandle(onDismiss = onDismissRequest)
            Text(
                text = if (sourceName != null) {
                    pluralStringResource(MKMR.plurals.move_sheet_title_from, count, count, sourceName)
                } else {
                    pluralStringResource(MKMR.plurals.move_sheet_title, count, count)
                },
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp),
            )
            // MIKO --> batch G (mockup 06): what a tap does, and that it can be undone
            Text(
                // Batch K: "moverlo" for one title
                text = pluralStringResource(MKMR.plurals.move_sheet_tap_hint_n, count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp),
            )
            // MIKO <--
            if (sourceCategoryId == null) {
                Text(
                    text = stringResource(MKMR.strings.move_sheet_replaces),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
            }
            LazyColumn(
                // L18: as tall as its rows, up to what the sheet leaves; never stretched (bug 4)
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(top = 8.dp),
            ) {
                item(key = "default") {
                    MoveRow(
                        name = defaultName,
                        isCurrent = sourceCategoryId == DEFAULT_CATEGORY_ROW,
                        count = count,
                        onClick = { move(DEFAULT_CATEGORY_ROW) },
                    )
                }
                items(categories, key = { it.id }) { category ->
                    MoveRow(
                        name = category.name,
                        isCurrent = category.id == sourceCategoryId,
                        count = count,
                        onClick = { move(category.id) },
                    )
                }
                item(key = "new") {
                    NewCategoryRow(
                        label = stringResource(MKMR.strings.category_sheet_new),
                        onClickLabel = stringResource(MKMR.strings.move_sheet_create_and_move),
                        onCreate = { name ->
                            scope.launch {
                                val id = createOrFindCategory(name, getCategories, createCategory) ?: return@launch
                                move(id)
                            }
                        },
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismissRequest) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            }
        }
    }
}

@Composable
private fun MoveRow(
    name: String,
    isCurrent: Boolean,
    count: Int,
    onClick: () -> Unit,
) {
    val currentState = stringResource(MKMR.strings.move_sheet_current_state)
    val moveLabel = stringResource(MKMR.strings.move_sheet_move_to, name)
    val rowModifier = if (isCurrent) {
        Modifier.semantics(mergeDescendants = true) {
            selected = true
            disabled()
            stateDescription = currentState
        }
    } else {
        Modifier.clickable(role = Role.Button, onClickLabel = moveLabel, onClick = onClick)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(rowModifier)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The check mark is never the only cue: the note "It's/They're here" repeats it in text.
        Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            if (isCurrent) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Column(modifier = Modifier.padding(start = 16.dp)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isCurrent) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            if (isCurrent) {
                Text(
                    text = pluralStringResource(MKMR.plurals.move_sheet_here, count),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
