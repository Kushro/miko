package eu.kanade.presentation.more.settings.widget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.model.NavStyle
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.SelectableCard
import tachiyomi.presentation.core.components.SettingRow
import tachiyomi.presentation.core.components.SettingRowControl
import tachiyomi.presentation.core.components.SettingRowDefaults
import tachiyomi.presentation.core.components.useSelectableCards
import tachiyomi.presentation.core.i18n.stringResource

// MIKO --> Annex request 2: the "Navigation" row and its dialog. Each style is one radio row
// (name, what it does, and its live preview); the row shows the chosen style and its preview.

/**
 * @param preview draws the sketch of a style with the options currently picked.
 */
@Composable
fun NavStylePreferenceWidget(
    title: String,
    value: NavStyle,
    onValueChange: (NavStyle) -> Unit,
    preview: @Composable (NavStyle) -> Unit,
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }

    TextPreferenceWidget(
        title = title,
        subtitle = stringResource(value.titleRes),
        widget = { preview(value) },
        onPreferenceClick = { showDialog = true },
    )

    if (!showDialog) return

    val rowStyle = SettingRowDefaults.style(hasSummary = true).copy(rowPadding = PaddingValues(vertical = 4.dp))
    AlertDialog(
        onDismissRequest = { showDialog = false },
        title = { Text(text = title) },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val cards = useSelectableCards()
                NavStyle.entries.forEach { style ->
                    val selected = style == value
                    // Selectable cards: the live preview goes inside the card, under the text.
                    if (cards) {
                        SelectableCard(
                            title = stringResource(style.titleRes),
                            subtitle = stringResource(style.summaryRes),
                            selected = selected,
                            onClick = {
                                onValueChange(style)
                                showDialog = false
                            },
                            preview = { preview(style) },
                        )
                        return@forEach
                    }
                    SettingRow(
                        title = stringResource(style.titleRes),
                        summary = stringResource(style.summaryRes),
                        control = SettingRowControl.Radio(selected = selected),
                        onClick = {
                            onValueChange(style)
                            showDialog = false
                        },
                        style = rowStyle,
                        leading = { RadioButton(selected = selected, onClick = null) },
                        trailing = { preview(style) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { showDialog = false }) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}
// MIKO <--
