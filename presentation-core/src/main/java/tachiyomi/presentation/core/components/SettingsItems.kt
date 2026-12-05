package tachiyomi.presentation.core.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.DisabledByDefault
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.focused
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.requestFocus
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.toggle
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.components.material.Slider
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.header
import tachiyomi.presentation.core.util.collectAsState
import kotlin.math.abs
import kotlin.math.roundToInt

object SettingsItemsPaddings {
    val Horizontal = 24.dp
    val Vertical = 10.dp

    // MIKO -->
    /** Minimum touch-target height for an interactive sheet row. */
    val MinRowHeight = 48.dp
    // MIKO <--
}

@Composable
fun HeadingItem(labelRes: StringResource) {
    HeadingItem(stringResource(labelRes))
}

@Composable
fun HeadingItem(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.header,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = SettingsItemsPaddings.Horizontal,
                vertical = SettingsItemsPaddings.Vertical,
            ),
    )
}

@Composable
fun IconItem(label: String, icon: ImageVector, onClick: () -> Unit) {
    BaseSettingsItem(
        label = label,
        widget = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        onClick = onClick,
    )
}

@Composable
fun SortItem(label: String, sortDescending: Boolean?, onClick: () -> Unit) {
    val arrowIcon = when (sortDescending) {
        true -> Icons.Default.ArrowDownward
        false -> Icons.Default.ArrowUpward
        null -> null
    }

    // MIKO -->
    val sortState = stringResource(
        when (sortDescending) {
            true -> MR.strings.action_desc
            false -> MR.strings.action_asc
            null -> MR.strings.not_selected
        },
    )
    // MIKO <--
    BaseSortItem(
        label = label,
        icon = arrowIcon,
        onClick = onClick,
        // MIKO -->
        control = SettingRowControl.Radio(selected = sortDescending != null),
        stateDescription = sortState,
        // MIKO <--
    )
}

@Composable
fun BaseSortItem(
    label: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    // MIKO -->
    control: SettingRowControl = SettingRowControl.Action,
    stateDescription: String? = null,
    // MIKO <--
) {
    BaseSettingsItem(
        label = label,
        widget = {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            } else {
                Spacer(modifier = Modifier.size(24.dp))
            }
        },
        onClick = onClick,
        // MIKO -->
        control = control,
        stateDescription = stateDescription,
        // MIKO <--
    )
}

@Composable
fun CheckboxItem(label: String, pref: Preference<Boolean>) {
    val checked by pref.collectAsState()
    CheckboxItem(
        label = label,
        checked = checked,
        onClick = { pref.toggle() },
    )
}

@Composable
fun CheckboxItem(label: String, checked: Boolean, onClick: () -> Unit) {
    BaseSettingsItem(
        label = label,
        widget = {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
            )
        },
        onClick = onClick,
        // MIKO -->
        control = SettingRowControl.Checkbox(checked = checked),
        // MIKO <--
    )
}

@Composable
fun RadioItem(label: String, selected: Boolean, onClick: () -> Unit) {
    // MIKO --> selectable cards in every sheet and dialog that lists RadioItems;
    // ChoiceStyle.CLASSIC keeps the radio row below
    if (useSelectableCards()) {
        SelectableCard(
            title = label,
            selected = selected,
            onClick = onClick,
            modifier = Modifier.padding(
                horizontal = SettingsItemsPaddings.Horizontal,
                vertical = SettingsItemsPaddings.Vertical / 2,
            ),
        )
        return
    }
    // MIKO <--
    BaseSettingsItem(
        label = label,
        widget = {
            RadioButton(
                selected = selected,
                onClick = null,
            )
        },
        onClick = onClick,
        // MIKO -->
        control = SettingRowControl.Radio(selected = selected),
        // MIKO <--
    )
}

@Composable
fun SliderItem(
    value: Int,
    valueRange: IntProgression,
    label: String,
    onChange: (Int) -> Unit,
    steps: Int = with(valueRange) { (last - first) - 1 },
    valueString: String = value.toString(),
    labelStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    pillColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    BaseSliderItem(
        value = value,
        valueRange = valueRange,
        steps = steps,
        title = label,
        valueString = valueString,
        onChange = onChange,
        titleStyle = labelStyle,
        pillColor = pillColor,
        modifier = Modifier.padding(
            horizontal = SettingsItemsPaddings.Horizontal,
            vertical = SettingsItemsPaddings.Vertical,
        ),
    )
}

@Composable
fun BaseSliderItem(
    value: Int,
    valueRange: IntProgression,
    title: String,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    steps: Int = with(valueRange) { (last - first) - 1 },
    valueString: String = value.toString(),
    titleStyle: TextStyle = MaterialTheme.typography.titleLarge,
    subtitleStyle: TextStyle = MaterialTheme.typography.bodySmall,
    pillColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    val haptic = LocalHapticFeedback.current
    // MIKO -->
    // One focus stop: the slider, labelled with the title (and subtitle) and read with the value.
    val sliderLabel = listOfNotNull(title, subtitle?.takeIf { it.isNotBlank() }).joinToString(", ")
    SettingRow(
        title = title,
        modifier = modifier,
        summary = subtitle,
        control = SettingRowControl.Slider,
        style = SettingRowDefaults.sheetStyle(slotSpacing = MaterialTheme.padding.small).copy(
            rowPadding = PaddingValues(0.dp),
            titleStyle = titleStyle,
            summaryStyle = subtitleStyle,
        ),
        trailing = {
            // MIKO <--
            Pill(
                text = valueString,
                style = MaterialTheme.typography.bodyMedium,
                color = pillColor,
            )
            // MIKO -->
        },
        bottom = {
            // R4.8 + phone tests of 4a and the final retest: one focus stop of at least 48 dp that
            // is a real SeekBar, with the label and value. The Material3 Slider can't be merged
            // into a labelled parent: its node is a merge boundary of its own (foundation's
            // progressSemantics uses mergeDescendants). A merging Box doesn't work either: Compose
            // moves the description of a merging node that has children into a fake child, so
            // the dump showed an unlabelled SeekBar over a labelled, non-focusable View. So the
            // Box *clears* its children instead (the Slider, which still handles touch, leaves the
            // tree) and is a leaf that carries everything: description, value, range, the
            // set-progress action (TalkBack's swipe up/down and volume keys), and the focus of the
            // Slider it stands for, so it is focusable and keyboard focus still lands on the
            // Slider, whose arrow keys move it.
            val first = valueRange.first
            val last = valueRange.last
            val sliderInteraction = remember { MutableInteractionSource() }
            val sliderFocused by sliderInteraction.collectIsFocusedAsState()
            val sliderFocus = remember { FocusRequester() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = SettingRowDefaults.MinHeight)
                    .clearAndSetSemantics {
                        // The value is in the description too: uiautomator on API 31 doesn't
                        // print stateDescription (TalkBack reads it).
                        contentDescription = sliderDescription(sliderLabel, valueString)
                        stateDescription = valueString
                        focused = sliderFocused
                        requestFocus {
                            sliderFocus.requestFocus()
                            true
                        }
                        progressBarRangeInfo = ProgressBarRangeInfo(
                            current = value.toFloat(),
                            range = first.toFloat()..maxOf(first, last).toFloat(),
                            steps = steps.coerceAtLeast(0),
                        )
                        setProgress { target ->
                            val next = sliderValueForProgress(target, valueRange)
                            if (next != value) {
                                onChange(next)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            true
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                // MIKO <--
                Slider(
                    value = value,
                    onValueChange = f@{
                        if (it == value) return@f
                        onChange(it)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    valueRange = valueRange,
                    steps = steps,
                    // MIKO --> the Box above is the accessible slider
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(sliderFocus),
                    interactionSource = sliderInteraction,
                    // MIKO <--
                )
                // MIKO -->
            }
        },
    )
    // MIKO <--
}

// MIKO --> R4.8: "Titles per row, 4" — the label and the value in one description
fun sliderDescription(label: String, value: String): String =
    if (value.isBlank()) label else "$label, $value"

/**
 * The value a slider row takes when an accessibility service sets its progress to [target]:
 * the nearest value of [range] (respecting its step), never outside it.
 */
fun sliderValueForProgress(target: Float, range: IntProgression): Int {
    val low = minOf(range.first, range.last)
    val high = maxOf(range.first, range.last)
    if (target.isNaN()) return low
    val step = abs(range.step).coerceAtLeast(1)
    val clamped = target.coerceIn(low.toFloat(), high.toFloat())
    val snapped = low + ((clamped - low) / step).roundToInt() * step
    return snapped.coerceIn(low, high)
}
// MIKO <--

@Composable
@PreviewLightDark
fun SliderItemPreview() {
    MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        var value by remember { mutableIntStateOf(0) }
        Surface {
            BaseSliderItem(
                value = value,
                valueRange = 0..10,
                title = "Item per row",
                valueString = if (value == 0) "Auto" else value.toString(),
                onChange = { value = it },
                modifier = Modifier.padding(
                    horizontal = SettingsItemsPaddings.Horizontal,
                    vertical = SettingsItemsPaddings.Vertical,
                ),
            )
        }
    }
}

@Composable
fun SelectItem(
    label: String,
    options: Array<out Any?>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
    ) {
        OutlinedTextField(
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
                .padding(
                    horizontal = SettingsItemsPaddings.Horizontal,
                    vertical = SettingsItemsPaddings.Vertical,
                ),
            label = { Text(text = label) },
            value = options[selectedIndex].toString(),
            onValueChange = {},
            enabled = false,
            readOnly = true,
            singleLine = true,
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(
                    expanded = expanded,
                )
            },
            colors = ExposedDropdownMenuDefaults.textFieldColors(
                disabledTextColor = MaterialTheme.colorScheme.onSurface,
            ),
        )

        ExposedDropdownMenu(
            modifier = Modifier.exposedDropdownSize(),
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEachIndexed { index, text ->
                DropdownMenuItem(
                    text = { Text(text.toString()) },
                    onClick = {
                        onSelect(index)
                        expanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}

@Composable
fun TriStateItem(
    label: String,
    state: TriState,
    enabled: Boolean = true,
    onClick: ((TriState) -> Unit)?,
) {
    // MIKO -->
    val stateText = when (state) {
        TriState.DISABLED -> stringResource(MR.strings.off)
        TriState.ENABLED_IS -> stringResource(MKMR.strings.a11y_tristate_included)
        TriState.ENABLED_NOT -> stringResource(MKMR.strings.a11y_tristate_excluded)
    }
    val stateAlpha = if (enabled && onClick != null) 1f else DISABLED_ALPHA
    SettingRow(
        title = label,
        control = SettingRowControl.TriState(
            state = when (state) {
                TriState.DISABLED -> ToggleableState.Off
                TriState.ENABLED_IS -> ToggleableState.On
                TriState.ENABLED_NOT -> ToggleableState.Indeterminate
            },
        ),
        enabled = enabled && onClick != null,
        onClick = {
            when (state) {
                TriState.DISABLED -> onClick?.invoke(TriState.ENABLED_IS)
                TriState.ENABLED_IS -> onClick?.invoke(TriState.ENABLED_NOT)
                TriState.ENABLED_NOT -> onClick?.invoke(TriState.DISABLED)
            }
        },
        stateDescription = stateText,
        style = SettingRowDefaults.sheetStyle(slotSpacing = MaterialTheme.padding.large),
        leading = {
            // MIKO <--
            Icon(
                imageVector = when (state) {
                    TriState.DISABLED -> Icons.Rounded.CheckBoxOutlineBlank
                    TriState.ENABLED_IS -> Icons.Rounded.CheckBox
                    TriState.ENABLED_NOT -> Icons.Rounded.DisabledByDefault
                },
                contentDescription = null,
                tint = if (!enabled || state == TriState.DISABLED) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = stateAlpha)
                } else {
                    when (onClick) {
                        null -> MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
                        else -> MaterialTheme.colorScheme.primary
                    }
                },
            )
            // MIKO -->
        },
    )
    // MIKO <--
}

@Composable
fun TextItem(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 4.dp),
        label = { Text(text = label) },
        value = value,
        onValueChange = onChange,
        singleLine = true,
    )
}

// SY -->
@Composable
fun IconItem(
    label: String,
    icon: Painter,
    selected: Boolean,
    onClick: () -> Unit,
) {
    BaseSettingsItem(
        label = label,
        widget = {
            Icon(
                painter = icon,
                contentDescription = label,
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        },
        onClick = onClick,
        // MIKO -->
        control = SettingRowControl.Radio(selected = selected),
        // MIKO <--
    )
}
// SY <--

@Composable
fun SettingsChipRow(labelRes: StringResource, content: @Composable FlowRowScope.() -> Unit) {
    Column {
        HeadingItem(labelRes)
        FlowRow(
            modifier = Modifier.padding(
                start = SettingsItemsPaddings.Horizontal,
                top = 0.dp,
                end = SettingsItemsPaddings.Horizontal,
                bottom = SettingsItemsPaddings.Vertical,
            ),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            content = content,
        )
    }
}

@Composable
fun SettingsIconGrid(labelRes: StringResource, content: LazyGridScope.() -> Unit) {
    Column {
        HeadingItem(labelRes)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(128.dp),
            modifier = Modifier.padding(
                start = SettingsItemsPaddings.Horizontal,
                end = SettingsItemsPaddings.Horizontal,
                bottom = SettingsItemsPaddings.Vertical,
            ),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            content = content,
        )
    }
}

@Composable
private fun BaseSettingsItem(
    label: String,
    widget: @Composable RowScope.() -> Unit,
    onClick: () -> Unit,
    // MIKO -->
    control: SettingRowControl = SettingRowControl.Action,
    stateDescription: String? = null,
    // MIKO <--
) {
    // MIKO -->
    // One row contract for every sheet row: semantics, 48 dp and layout come from SettingRow.
    SettingRow(
        title = label,
        control = control,
        onClick = onClick,
        stateDescription = stateDescription,
        style = SettingRowDefaults.sheetStyle(),
        leading = { Row(verticalAlignment = Alignment.CenterVertically, content = widget) },
    )
    // MIKO <--
}
