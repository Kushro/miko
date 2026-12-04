package eu.kanade.presentation.category.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.core.preference.asToggleableState
import eu.kanade.presentation.category.parseCategoryNames
import eu.kanade.presentation.category.visualName
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Duration.Companion.seconds

@Composable
fun CategoryCreateDialog(
    onDismissRequest: () -> Unit,
    onCreate: (String) -> Unit,
    categories: ImmutableList<String>,
    // SY -->
    title: String = stringResource(MR.strings.action_add_category),
    extraMessage: String? = null,
    alreadyExistsError: StringResource = MR.strings.error_category_exists,
    // SY <--
    // MIKO --> R4.6: when given, the field takes one name per line and creates them all in one go
    onCreateMany: ((List<String>) -> Unit)? = null,
    // false where one creation is the whole point (a preset made for one source)
    allowAddAnother: Boolean = true,
    // MIKO <--
) {
    var name by remember { mutableStateOf("") }

    val focusRequester = remember { FocusRequester() }
    // MIKO --> R4.6 (C1-22): "Done" on the keyboard adds, "Add another" keeps the dialog open, and
    // a pasted list (one name per line) adds every name when the screen supports it.
    val multiLine = onCreateMany != null
    val parsed = remember(name, categories) { parseCategoryNames(name, categories) }
    val nameAlreadyExists = parsed.names.isEmpty() && parsed.alreadyExisting.isNotEmpty()
    val canCreate = parsed.names.isNotEmpty()
    // "Required" is an error for an empty submit (keyboard "Done" on an empty field), not a
    // permanent hint; typing again clears it.
    var emptySubmitted by remember { mutableStateOf(false) }
    val submit: (keepOpen: Boolean) -> Unit = { keepOpen ->
        if (!canCreate && !nameAlreadyExists) emptySubmitted = true
        if (canCreate) {
            if (parsed.names.size > 1 && onCreateMany != null) {
                onCreateMany(parsed.names)
            } else {
                parsed.names.forEach(onCreate)
            }
            if (keepOpen) {
                name = ""
            } else {
                onDismissRequest()
            }
        }
    }
    // MIKO <--

    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            // MIKO -->
            Row {
                if (allowAddAnother && parsed.names.size <= 1) {
                    TextButton(enabled = canCreate, onClick = { submit(true) }) {
                        Text(text = stringResource(MKMR.strings.category_add_another))
                    }
                }
                TextButton(
                    enabled = canCreate,
                    onClick = { submit(false) },
                ) {
                    Text(
                        text = if (parsed.names.size > 1) {
                            pluralStringResource(MKMR.plurals.category_add_many, parsed.names.size, parsed.names.size)
                        } else {
                            stringResource(MR.strings.action_add)
                        },
                    )
                }
            }
            // MIKO <--
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
        title = {
            // SY -->
            Text(text = title)
            // SY <--
        },
        text = {
            // SY -->
            Column {
                extraMessage?.let { Text(it) }
                // SY <--

                // MIKO --> an error when there is one, else the one-name-per-line hint where a
                // pasted list is accepted, else nothing
                val supporting: String? = when {
                    nameAlreadyExists -> stringResource(alreadyExistsError)
                    parsed.names.size > 1 && parsed.alreadyExisting.isNotEmpty() -> pluralStringResource(
                        MKMR.plurals.category_add_many_skipped,
                        parsed.alreadyExisting.size,
                        parsed.alreadyExisting.size,
                    )
                    emptySubmitted -> stringResource(MKMR.strings.category_name_required)
                    multiLine -> stringResource(MKMR.strings.category_add_one_per_line)
                    else -> null
                }
                // MIKO <--
                OutlinedTextField(
                    modifier = Modifier
                        .focusRequester(focusRequester),
                    value = name,
                    // MIKO -->
                    onValueChange = {
                        name = it
                        emptySubmitted = false
                    },
                    // MIKO <--
                    label = {
                        Text(text = stringResource(MR.strings.name))
                    },
                    // MIKO --> the hint stays the hint; "required" only answers an empty submit
                    supportingText = if (supporting != null) {
                        { Text(text = supporting) }
                    } else {
                        null
                    },
                    isError = nameAlreadyExists || emptySubmitted,
                    // MIKO <--
                    // MIKO -->
                    singleLine = !multiLine,
                    maxLines = if (multiLine) MAX_NAME_LINES else 1,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit(false) }),
                    // MIKO <--
                )
                // SY -->
            }
            // SY <--
        },
    )

    LaunchedEffect(focusRequester) {
        // TODO: https://issuetracker.google.com/issues/204502668
        delay(0.1.seconds)
        focusRequester.requestFocus()
    }
}

// MIKO --> R4.6: the field grows to this many lines for a pasted list, then scrolls
private const val MAX_NAME_LINES = 6
// MIKO <--

@Composable
fun CategoryRenameDialog(
    onDismissRequest: () -> Unit,
    onRename: (String) -> Unit,
    categories: ImmutableList<String>,
    category: String,
    // MIKO --> screens that rename something other than a library category name it
    title: String = stringResource(MR.strings.action_rename_category),
    // F-32: and its own "already exists" line, like the create dialog
    alreadyExistsError: StringResource = MR.strings.error_category_exists,
    // MIKO <--
) {
    var name by remember { mutableStateOf(category) }
    var valueHasChanged by remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }
    val nameAlreadyExists = remember(name) { categories.contains(name) }
    // MIKO --> like the add dialog: "Write a name" answers an empty submit (keyboard "Done" on an
    // empty field) instead of a permanent "*required" hint, and a blank name can't be saved.
    var emptySubmitted by remember { mutableStateOf(false) }
    val canRename = valueHasChanged && !nameAlreadyExists && name.isNotBlank()
    val submit: () -> Unit = {
        if (name.isBlank()) emptySubmitted = true
        if (canRename) {
            onRename(name)
            onDismissRequest()
        }
    }
    val message = renameFieldMessage(
        nameAlreadyExists = valueHasChanged && nameAlreadyExists,
        emptySubmitted = emptySubmitted,
    )
    // MIKO <--

    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            TextButton(
                // MIKO -->
                enabled = canRename,
                onClick = submit,
                // MIKO <--
            ) {
                Text(text = stringResource(MR.strings.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
        title = {
            // MIKO -->
            Text(text = title)
            // MIKO <--
        },
        text = {
            OutlinedTextField(
                modifier = Modifier.focusRequester(focusRequester),
                value = name,
                onValueChange = {
                    valueHasChanged = name != it
                    name = it
                    // MIKO -->
                    emptySubmitted = false
                    // MIKO <--
                },
                label = { Text(text = stringResource(MR.strings.name)) },
                // MIKO --> no supporting text until there is an error to show
                supportingText = when (message) {
                    NameFieldMessage.AlreadyExists -> {
                        { Text(text = stringResource(alreadyExistsError)) }
                    }
                    NameFieldMessage.Required -> {
                        { Text(text = stringResource(MKMR.strings.category_name_required)) }
                    }
                    null -> null
                },
                isError = message != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                // MIKO <--
            )
        },
    )

    LaunchedEffect(focusRequester) {
        // TODO: https://issuetracker.google.com/issues/204502668
        delay(0.1.seconds)
        focusRequester.requestFocus()
    }
}

// MIKO --> the error a rename field shows, if any: an existing name, or an empty submit
internal enum class NameFieldMessage { AlreadyExists, Required }

internal fun renameFieldMessage(
    nameAlreadyExists: Boolean,
    emptySubmitted: Boolean,
): NameFieldMessage? = when {
    nameAlreadyExists -> NameFieldMessage.AlreadyExists
    emptySubmitted -> NameFieldMessage.Required
    else -> null
}
// MIKO <--

@Composable
fun CategoryDeleteDialog(
    onDismissRequest: () -> Unit,
    onDelete: () -> Unit,
    // SY -->
    category: String = "",
    title: String = stringResource(MR.strings.delete_category),
    text: String = stringResource(MR.strings.delete_category_confirmation, category),
    // SY <--
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            TextButton(onClick = {
                onDelete()
                onDismissRequest()
            }) {
                // MIKO --> R4.6: the button names the action, in the error colour (C1-23, CAT-07)
                Text(text = stringResource(MR.strings.action_delete), color = MaterialTheme.colorScheme.error)
                // MIKO <--
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
        title = {
            // SY -->
            Text(text = title)
            // SY <--
        },
        text = {
            // SY -->
            Text(text = text)
            // SY <--
        },
    )
}

@Composable
fun ChangeCategoryDialog(
    initialSelection: ImmutableList<CheckboxState<Category>>,
    onDismissRequest: () -> Unit,
    onEditCategories: () -> Unit,
    onConfirm: (List<Long>, List<Long>) -> Unit,
) {
    if (initialSelection.isEmpty()) {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = {
                tachiyomi.presentation.core.components.material.TextButton(
                    onClick = {
                        onDismissRequest()
                        onEditCategories()
                    },
                ) {
                    Text(text = stringResource(MR.strings.action_edit_categories))
                }
            },
            title = {
                Text(text = stringResource(MR.strings.action_move_category))
            },
            text = {
                Text(text = stringResource(MR.strings.information_empty_category_dialog))
            },
        )
        return
    }
    var selection by remember { mutableStateOf(initialSelection) }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            Row {
                tachiyomi.presentation.core.components.material.TextButton(onClick = {
                    onDismissRequest()
                    onEditCategories()
                }) {
                    Text(text = stringResource(MR.strings.action_edit))
                }
                Spacer(modifier = Modifier.weight(1f))
                tachiyomi.presentation.core.components.material.TextButton(onClick = onDismissRequest) {
                    Text(text = stringResource(MR.strings.action_cancel))
                }
                tachiyomi.presentation.core.components.material.TextButton(
                    onClick = {
                        onDismissRequest()
                        onConfirm(
                            selection
                                .filter { it is CheckboxState.State.Checked || it is CheckboxState.TriState.Include }
                                .map { it.value.id },
                            selection
                                .filter { it is CheckboxState.State.None || it is CheckboxState.TriState.None }
                                .map { it.value.id },
                        )
                    },
                ) {
                    Text(text = stringResource(MR.strings.action_ok))
                }
            }
        },
        title = {
            Text(text = stringResource(MR.strings.action_move_category))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                selection.forEach { checkbox ->
                    val onChange: (CheckboxState<Category>) -> Unit = {
                        val index = selection.indexOf(it)
                        if (index != -1) {
                            val mutableList = selection.toMutableList()
                            mutableList[index] = it.next()
                            selection = mutableList.toList().toImmutableList()
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            // MIKO -->
                            // One focus stop per option: the row owns the state and role, the box only draws it.
                            .heightIn(min = 48.dp)
                            .then(
                                when (checkbox) {
                                    is CheckboxState.TriState -> Modifier.triStateToggleable(
                                        state = checkbox.asToggleableState(),
                                        role = Role.Checkbox,
                                        onClick = { onChange(checkbox) },
                                    )
                                    is CheckboxState.State -> Modifier.toggleable(
                                        value = checkbox.isChecked,
                                        role = Role.Checkbox,
                                        onValueChange = { onChange(checkbox) },
                                    )
                                },
                            ),
                        // MIKO <--
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        when (checkbox) {
                            is CheckboxState.TriState -> {
                                TriStateCheckbox(
                                    state = checkbox.asToggleableState(),
                                    // MIKO -->
                                    onClick = null,
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                    // MIKO <--
                                )
                            }
                            is CheckboxState.State -> {
                                Checkbox(
                                    checked = checkbox.isChecked,
                                    // MIKO -->
                                    onCheckedChange = null,
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                    // MIKO <--
                                )
                            }
                        }

                        Text(
                            text = checkbox.value.visualName,
                            modifier = Modifier.padding(horizontal = MaterialTheme.padding.medium),
                        )
                    }
                }
            }
        },
    )
}
