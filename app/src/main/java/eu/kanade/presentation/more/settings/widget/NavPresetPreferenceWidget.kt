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
import eu.kanade.domain.ui.model.NavPreset
import eu.kanade.presentation.more.settings.screen.tree.splitChoiceLabel
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.SelectableCard
import tachiyomi.presentation.core.components.SettingRow
import tachiyomi.presentation.core.components.SettingRowControl
import tachiyomi.presentation.core.components.SettingRowDefaults
import tachiyomi.presentation.core.components.useSelectableCards
import tachiyomi.presentation.core.i18n.stringResource

// MIKO --> C3-41: the navigation bar layout as a list of name + tabs, not four run-on paragraphs.

/**
 * The "Navigation bar layout" row and its dialog. Each layout is one radio row with the layout
 * name as title and its tabs as supporting text, 8 dp apart. The row's summary is the name only.
 */
@Composable
fun NavPresetPreferenceWidget(
    title: String,
    value: NavPreset,
    onValueChange: (NavPreset) -> Unit,
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }

    TextPreferenceWidget(
        title = title,
        subtitle = splitChoiceLabel(stringResource(value.titleRes)).first,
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
                NavPreset.entries.forEach { preset ->
                    val (name, tabs) = splitChoiceLabel(stringResource(preset.titleRes))
                    val selected = preset == value
                    if (cards) {
                        SelectableCard(
                            title = name,
                            subtitle = tabs,
                            selected = selected,
                            onClick = {
                                onValueChange(preset)
                                showDialog = false
                            },
                        )
                        return@forEach
                    }
                    SettingRow(
                        title = name,
                        summary = tabs,
                        control = SettingRowControl.Radio(selected = selected),
                        onClick = {
                            onValueChange(preset)
                            showDialog = false
                        },
                        style = rowStyle,
                        leading = { RadioButton(selected = selected, onClick = null) },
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
