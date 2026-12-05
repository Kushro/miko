package eu.kanade.presentation.more.settings.screen.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.more.settings.Preference
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.ChoiceStyle
import tachiyomi.presentation.core.components.SelectableCard
import tachiyomi.presentation.core.components.SelectableCardGroup
import tachiyomi.presentation.core.components.SelectableCardTokens
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> selectable cards: Settings › Appearance › "Choice lists". The two styles are shown
// inline as cards (this picker always uses cards, so both previews sit side by side whatever is
// chosen), each with a static sketch of a list drawn in that style.

@Composable
fun getChoiceStyleGroup(): Preference.PreferenceGroup {
    val title = stringResource(MKMR.strings.pref_choice_style)
    return Preference.PreferenceGroup(
        title = stringResource(MKMR.strings.pref_group_choice_style),
        preferenceItems = persistentListOf(
            Preference.PreferenceItem.CustomPreference(title = title) {
                ChoiceStylePicker(title = title)
            },
        ),
    )
}

@Composable
private fun ChoiceStylePicker(title: String) {
    val preference = remember { Injekt.get<UiPreferences>().choiceStyle() }
    val current by preference.collectAsState()
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        SelectableCardGroup {
            ChoiceStyle.entries.forEach { style ->
                SelectableCard(
                    title = stringResource(style.titleRes()),
                    subtitle = stringResource(style.summaryRes()),
                    selected = style == current,
                    onClick = { preference.set(style) },
                    preview = { ChoiceStylePreview(style) },
                )
            }
        }
    }
}

/**
 * A two-option list drawn in [style], without input (it sits inside the card, which is the only
 * focus and touch target). The first option is the selected one.
 */
@Composable
private fun ChoiceStylePreview(style: ChoiceStyle) {
    val label = stringResource(MKMR.strings.choice_style_preview_option)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(true, false).forEachIndexed { index, selected ->
            val text = "$label ${index + 1}"
            when (style) {
                ChoiceStyle.CARDS -> MiniCard(text = text, selected = selected)
                ChoiceStyle.CLASSIC -> Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = selected, onClick = null)
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

/** A static [SelectableCard] look-alike (no `selectable`, so the outer card gets every tap). */
@Composable
private fun MiniCard(text: String, selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(SelectableCardTokens.corner(selected))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .background(if (selected) colors.secondaryContainer else colors.surfaceContainerLow, shape)
            .border(
                width = SelectableCardTokens.border(selected),
                color = if (selected) colors.primary else colors.outlineVariant,
                shape = shape,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) colors.onSecondaryContainer else colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .size(SelectableCardTokens.BadgeSize)
                    .background(colors.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier.size(SelectableCardTokens.BadgeIconSize),
                )
            }
        }
    }
}

private fun ChoiceStyle.titleRes() = when (this) {
    ChoiceStyle.CARDS -> MKMR.strings.choice_style_cards
    ChoiceStyle.CLASSIC -> MKMR.strings.choice_style_classic
}

private fun ChoiceStyle.summaryRes() = when (this) {
    ChoiceStyle.CARDS -> MKMR.strings.choice_style_cards_summary
    ChoiceStyle.CLASSIC -> MKMR.strings.choice_style_classic_summary
}
// MIKO <--
