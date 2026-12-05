package eu.kanade.presentation.more.settings.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.selection.AddButtonStyle
import eu.kanade.domain.selection.AddDestination
import eu.kanade.domain.selection.DEFAULT_ADD_BUTTON_STYLE
import eu.kanade.domain.selection.DEFAULT_CATEGORY_ROW
import eu.kanade.domain.selection.LARGE_FONT_SCALE
import eu.kanade.domain.selection.decodeAddDestination
import eu.kanade.domain.selection.resolveAddDestination
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.browse.components.AddButtonModel
import eu.kanade.presentation.browse.components.AddDestinationButton
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.widget.BasePreferenceWidget
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.SelectableCard
import tachiyomi.presentation.core.components.SelectableCardTokens
import tachiyomi.presentation.core.components.SettingRow
import tachiyomi.presentation.core.components.SettingRowControl
import tachiyomi.presentation.core.components.SettingRowDefaults
import tachiyomi.presentation.core.components.useSelectableCards
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.presentation.core.util.secondaryItemAlpha
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/*
 * MIKO — annex Request 1: Settings › Appearance › "Buttons and navigation" › "Add button". The row
 * shows the current style as a live preview; tapping it opens a picker where every style is a
 * selectable card (a radio row in Classic) with its own live preview (the real button, input and
 * semantics off), so what you pick is what the catalog shows. The previews use your destination
 * when it has two or more categories, else your first categories, else three sample names.
 */

/** The "Add button" row of the "Buttons and navigation" group (`ButtonsNavigationGroup.kt`). */
@Composable
fun addButtonStylePreferenceItems(
    uiPreferences: UiPreferences,
): List<Preference.PreferenceItem<out Any, out Any>> {
    val title = stringResource(MKMR.strings.pref_add_button_style)
    return listOf(
        Preference.PreferenceItem.CustomPreference(title = title) {
            AddButtonStyleRow(uiPreferences = uiPreferences, title = title)
        },
    )
}

@Composable
private fun AddButtonStyleRow(uiPreferences: UiPreferences, title: String) {
    val preference = remember { uiPreferences.addButtonStyle() }
    val style by preference.collectAsState()
    val sample = rememberPreviewDestination()
    var picking by rememberSaveable { mutableStateOf(false) }

    BasePreferenceWidget(
        title = title,
        onClick = { picking = true },
        subcomponent = {
            Text(
                text = stringResource(style.titleRes()),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .secondaryItemAlpha(),
            )
            Spacer(modifier = Modifier.height(12.dp))
            AddButtonPreview(
                style = style,
                sample = sample,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        },
    )

    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text(text = title) },
            text = {
                Box {
                    val listState = rememberLazyListState()
                    ScrollbarLazyColumn(
                        state = listState,
                        modifier = Modifier.selectableGroup(),
                        verticalArrangement = if (useSelectableCards()) {
                            Arrangement.spacedBy(SelectableCardTokens.Spacing)
                        } else {
                            Arrangement.Top
                        },
                    ) {
                        items(AddButtonStyle.entries, key = { it.name }) { option ->
                            StyleOption(
                                option = option,
                                selected = option == style,
                                sample = sample,
                                onSelect = {
                                    preference.set(option)
                                    picking = false
                                },
                            )
                        }
                    }
                    if (listState.canScrollBackward) HorizontalDivider(modifier = Modifier.align(Alignment.TopCenter))
                    if (listState.canScrollForward) HorizontalDivider(modifier = Modifier.align(Alignment.BottomCenter))
                }
            },
            confirmButton = {
                TextButton(onClick = { picking = false }) {
                    Text(text = stringResource(MR.strings.action_cancel))
                }
            },
        )
    }
}

/** One option of the picker (card, or radio row in Classic): name, what it does, the button as it looks. */
@Composable
private fun StyleOption(
    option: AddButtonStyle,
    selected: Boolean,
    sample: PreviewDestination,
    onSelect: () -> Unit,
) {
    val name = stringResource(option.titleRes())
    val title = if (option == DEFAULT_ADD_BUTTON_STYLE) {
        stringResource(MKMR.strings.add_button_style_recommended, name)
    } else {
        name
    }
    // Selectable cards: the live button goes inside the card; Classic keeps the radio row.
    if (useSelectableCards()) {
        SelectableCard(
            title = title,
            subtitle = stringResource(option.summaryRes()),
            selected = selected,
            onClick = { if (!selected) onSelect() },
            preview = { AddButtonPreview(style = option, sample = sample) },
        )
        return
    }
    SettingRow(
        title = title,
        summary = stringResource(option.summaryRes()),
        control = SettingRowControl.Radio(selected = selected),
        onClick = { if (!selected) onSelect() },
        style = SettingRowDefaults.style(hasSummary = true).copy(
            rowPadding = PaddingValues(vertical = 8.dp),
        ),
        leading = { RadioButton(selected = selected, onClick = null) },
        extraContent = {
            Spacer(modifier = Modifier.height(8.dp))
            AddButtonPreview(style = option, sample = sample)
        },
    )
}

/** The real button on a bar-coloured tile, without input or semantics (the row is the stop). */
@Composable
private fun AddButtonPreview(style: AddButtonStyle, sample: PreviewDestination, modifier: Modifier = Modifier) {
    val fontScale = LocalDensity.current.fontScale
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(12.dp))
            .padding(12.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        AddDestinationButton(
            model = AddButtonModel(
                style = style,
                names = sample.names,
                ids = sample.ids,
                freshCount = PREVIEW_FRESH_COUNT,
            ),
            addEnabled = true,
            changeEnabled = true,
            showIcon = fontScale <= LARGE_FONT_SCALE,
            onAdd = {},
            onChangeDestination = {},
            interactive = false,
        )
    }
}

private data class PreviewDestination(val names: List<String>, val ids: List<Long>)

/**
 * The names the previews show: the remembered destination when it has two or more categories
 * (so the styles differ), else the first three user categories, else three sample names.
 */
@Composable
private fun rememberPreviewDestination(): PreviewDestination {
    val libraryPreferences = remember { Injekt.get<LibraryPreferences>() }
    val getCategories = remember { Injekt.get<GetCategories>() }
    val stored by libraryPreferences.addButtonDestination().collectAsState()
    val defaultCategory by libraryPreferences.defaultCategory().collectAsState()
    val all by remember { getCategories.subscribe() }.collectAsState(initial = emptyList())
    val categories = remember(all) { all.filterNot(Category::isSystemCategory) }
    val samples = listOf(
        stringResource(MKMR.strings.add_button_sample_1),
        stringResource(MKMR.strings.add_button_sample_2),
        stringResource(MKMR.strings.add_button_sample_3),
    )
    return remember(stored, defaultCategory, categories, samples) {
        val destination = resolveAddDestination(
            stored = decodeAddDestination(stored),
            defaultCategory = defaultCategory,
            userCategoryIds = categories.mapTo(HashSet()) { it.id },
        )
        val remembered = (destination as? AddDestination.Categories)?.ids
            ?.filter { it != DEFAULT_CATEGORY_ROW }
            .orEmpty()
        val ids = when {
            remembered.size >= 2 -> remembered
            categories.size >= 2 -> categories.take(PREVIEW_NAMES).map { it.id }
            else -> emptyList()
        }
        if (ids.isEmpty()) {
            PreviewDestination(samples, List(samples.size) { it + 1L })
        } else {
            PreviewDestination(ids.map { id -> categories.first { it.id == id }.name }, ids)
        }
    }
}

private const val PREVIEW_NAMES = 3
private const val PREVIEW_FRESH_COUNT = 12

private fun AddButtonStyle.titleRes(): StringResource = when (this) {
    AddButtonStyle.CLASSIC -> MKMR.strings.add_button_style_classic
    AddButtonStyle.FIRST_NAME_COUNT -> MKMR.strings.add_button_style_first_name
    AddButtonStyle.TELEPROMPTER -> MKMR.strings.add_button_style_teleprompter
    AddButtonStyle.COUNT -> MKMR.strings.add_button_style_count
    AddButtonStyle.COLOR_DOTS -> MKMR.strings.add_button_style_color_dots
    AddButtonStyle.SPLIT -> MKMR.strings.add_button_style_split
    AddButtonStyle.INITIALS -> MKMR.strings.add_button_style_initials
}

private fun AddButtonStyle.summaryRes(): StringResource = when (this) {
    AddButtonStyle.CLASSIC -> MKMR.strings.add_button_style_classic_summary
    AddButtonStyle.FIRST_NAME_COUNT -> MKMR.strings.add_button_style_first_name_summary
    AddButtonStyle.TELEPROMPTER -> MKMR.strings.add_button_style_teleprompter_summary
    AddButtonStyle.COUNT -> MKMR.strings.add_button_style_count_summary
    AddButtonStyle.COLOR_DOTS -> MKMR.strings.add_button_style_color_dots_summary
    AddButtonStyle.SPLIT -> MKMR.strings.add_button_style_split_summary
    AddButtonStyle.INITIALS -> MKMR.strings.add_button_style_initials_summary
}
