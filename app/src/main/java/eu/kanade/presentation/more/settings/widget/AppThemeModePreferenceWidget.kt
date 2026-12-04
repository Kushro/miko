package eu.kanade.presentation.more.settings.widget

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.presentation.reader.settings.ChoiceOption
import eu.kanade.presentation.reader.settings.ConnectedChoiceRow
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

private val options = mapOf(
    ThemeMode.SYSTEM to MR.strings.theme_system,
    ThemeMode.LIGHT to MR.strings.theme_light,
    ThemeMode.DARK to MR.strings.theme_dark,
)

@Composable
internal fun AppThemeModePreferenceWidget(
    value: ThemeMode,
    onItemClick: (ThemeMode) -> Unit,
) {
    BasePreferenceWidget(
        subcomponent = {
            // MIKO --> batch F: at font 1.3 "Del sistema" was clipped in the segmented buttons;
            // the connected choice row wraps a label to two lines, or stacks the options
            ConnectedChoiceRow(
                options = options.map { (mode, labelRes) -> ChoiceOption(mode, stringResource(labelRes)) },
                selected = value,
                onSelect = onItemClick,
                modifier = Modifier.padding(horizontal = PrefsHorizontalPadding),
            )
            // MIKO <--
        },
    )
}
