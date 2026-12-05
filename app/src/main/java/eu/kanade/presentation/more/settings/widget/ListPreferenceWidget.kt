package eu.kanade.presentation.more.settings.widget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.SelectableCard
import tachiyomi.presentation.core.components.SelectableCardTokens
import tachiyomi.presentation.core.components.SettingRowControl
import tachiyomi.presentation.core.components.settingRowSemantics
import tachiyomi.presentation.core.components.useSelectableCards
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun <T> ListPreferenceWidget(
    value: T,
    title: String,
    subtitle: String?,
    icon: ImageVector?,
    entries: Map<out T, String>,
    onValueChange: (T) -> Unit,
    // MIKO --> batch L: the hub row style of Settings › Reader's cover (mockup 18)
    hubRow: Boolean = false,
    // MIKO <--
) {
    var isDialogShown by remember { mutableStateOf(false) }

    // MIKO -->
    if (hubRow && icon != null) {
        SettingsHubRow(title = title, subtitle = subtitle, icon = icon, onClick = { isDialogShown = true })
    } else {
        // MIKO <--
        TextPreferenceWidget(
            title = title,
            subtitle = subtitle,
            icon = icon,
            onPreferenceClick = { isDialogShown = true },
        )
    } // MIKO

    if (isDialogShown) {
        AlertDialog(
            onDismissRequest = { isDialogShown = false },
            title = { Text(text = title) },
            text = {
                Box {
                    val state = rememberLazyListState()
                    ScrollbarLazyColumn(
                        state = state,
                        // MIKO --> selectable cards: one radio group, 8 dp between cards
                        modifier = Modifier.selectableGroup(),
                        verticalArrangement = if (useSelectableCards()) {
                            Arrangement.spacedBy(SelectableCardTokens.Spacing)
                        } else {
                            Arrangement.Top
                        },
                        // MIKO <--
                    ) {
                        entries.forEach { current ->
                            val isSelected = value == current.key
                            item {
                                DialogRow(
                                    label = current.value,
                                    isSelected = isSelected,
                                    onSelected = {
                                        onValueChange(current.key!!)
                                        isDialogShown = false
                                    },
                                )
                            }
                        }
                    }
                    if (state.canScrollBackward) HorizontalDivider(modifier = Modifier.align(Alignment.TopCenter))
                    if (state.canScrollForward) HorizontalDivider(modifier = Modifier.align(Alignment.BottomCenter))
                }
            },
            confirmButton = {
                TextButton(onClick = { isDialogShown = false }) {
                    Text(text = stringResource(MR.strings.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun DialogRow(
    label: String,
    isSelected: Boolean,
    onSelected: () -> Unit,
) {
    // MIKO --> selectable cards (theme, language, date format and every list preference);
    // ChoiceStyle.CLASSIC keeps the radio row below
    if (useSelectableCards()) {
        SelectableCard(
            title = label,
            selected = isSelected,
            onClick = { if (!isSelected) onSelected() },
        )
        return
    }
    // MIKO <--
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            // MIKO -->
            // Radio role and selected state on the row, like every other SettingRow.
            .settingRowSemantics(
                control = SettingRowControl.Radio(selected = isSelected),
                enabled = true,
                onClick = { if (!isSelected) onSelected() },
            )
            // MIKO <--
            .fillMaxWidth()
            .minimumInteractiveComponentSize(),
    ) {
        RadioButton(
            selected = isSelected,
            onClick = null,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.merge(),
            modifier = Modifier.padding(start = 24.dp),
        )
    }
}
