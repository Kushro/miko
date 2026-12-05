package eu.kanade.presentation.library

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import eu.kanade.tachiyomi.ui.library.LibrarySheetRules
import tachiyomi.domain.library.model.LibraryGroupType
import tachiyomi.i18n.kmk.KMR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.SelectableCard
import tachiyomi.presentation.core.components.SettingRow
import tachiyomi.presentation.core.components.SettingRowControl
import tachiyomi.presentation.core.components.SettingRowDefaults
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.components.useSelectableCards
import tachiyomi.presentation.core.i18n.stringResource

// MIKO --> R4.5: the Miko parts of the library settings sheet, kept out of the inherited
// LibrarySettingsDialog.kt so that file only carries the call sites.

/** Page index of the "Special" tab in [LibrarySettingsDialog]. */
internal const val LIBRARY_SHEET_SPECIAL_TAB = 4

/** C1-17: under the tabs of a "special" category, on every page: "Editing: Reading (own settings)". */
@Composable
internal fun SpecialScopeLine(categoryName: String) {
    Text(
        text = stringResource(MKMR.strings.library_sheet_scope_special, categoryName),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = SettingsItemsPaddings.Horizontal,
                vertical = SettingsItemsPaddings.Vertical,
            ),
    )
}

/** A one-line explanation inside a sheet page (the tri-state legend, the scope note). */
@Composable
internal fun SheetNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = SettingsItemsPaddings.Horizontal,
                vertical = SettingsItemsPaddings.Vertical,
            ),
    )
}

/**
 * C1-18: the grouping criteria as one single-choice list instead of 17 chips: "None", the five
 * of [LibrarySheetRules.PRIMARY_GROUP_TYPES] and the rest folded under "More criteria". The current
 * choice is always in the visible part ([LibrarySheetRules.splitGroupTypes]).
 */
@Composable
internal fun MikoGroupTypeList(
    types: List<LibraryGroupType>,
    selected: LibraryGroupType?,
    label: @Composable (LibraryGroupType) -> String,
    onSelect: (LibraryGroupType?) -> Unit,
) {
    val choices = remember(types, selected) { LibrarySheetRules.splitGroupTypes(types, selected) }
    var showMore by rememberSaveable { mutableStateOf(false) }

    GroupTypeChoiceRow(
        label = stringResource(KMR.strings.group_layer_none),
        summary = null,
        selected = selected == null,
        onClick = { onSelect(null) },
    )
    choices.primary.forEach { type ->
        GroupTypeChoiceRow(
            label = label(type),
            summary = groupTypeSummary(type),
            selected = selected == type,
            onClick = { onSelect(type) },
        )
    }
    if (choices.more.isEmpty()) return

    SettingRow(
        title = stringResource(MKMR.strings.library_group_more_criteria),
        control = SettingRowControl.Navigation,
        onClick = { showMore = !showMore },
        stateDescription = stringResource(
            if (showMore) MKMR.strings.a11y_state_expanded else MKMR.strings.a11y_state_collapsed,
        ),
        style = SettingRowDefaults.sheetStyle(),
        leading = {
            Icon(
                imageVector = if (showMore) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
            )
        },
    )
    if (showMore) {
        choices.more.forEach { type ->
            GroupTypeChoiceRow(
                label = label(type),
                summary = groupTypeSummary(type),
                selected = selected == type,
                onClick = { onSelect(type) },
            )
        }
    }
}

/** "Duplicates" and "Similar titles" sit side by side, so each says how it matches. */
@Composable
private fun groupTypeSummary(type: LibraryGroupType): String? = when (type) {
    LibraryGroupType.TITLE_DUPLICATES -> stringResource(MKMR.strings.library_group_duplicates_summary)
    LibraryGroupType.RUIJI_TITLES -> stringResource(MKMR.strings.library_group_ruiji_summary)
    else -> null
}

@Composable
private fun GroupTypeChoiceRow(label: String, summary: String?, selected: Boolean, onClick: () -> Unit) {
    // Selectable cards; Classic keeps the radio row below.
    if (useSelectableCards()) {
        SelectableCard(
            title = label,
            subtitle = summary,
            selected = selected,
            onClick = onClick,
            modifier = Modifier.padding(
                horizontal = SettingsItemsPaddings.Horizontal,
                vertical = SettingsItemsPaddings.Vertical / 2,
            ),
        )
        return
    }
    SettingRow(
        title = label,
        summary = summary,
        control = SettingRowControl.Radio(selected = selected),
        onClick = onClick,
        style = SettingRowDefaults.sheetStyle(),
        leading = { RadioButton(selected = selected, onClick = null) },
    )
}
// MIKO <--
