package eu.kanade.presentation.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.manga.model.readerOrientation
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.reader.components.ModeSelectionDialog
import eu.kanade.presentation.reader.settings.effectiveOrientation
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.SelectableCard
import tachiyomi.presentation.core.components.SettingsIconGrid
import tachiyomi.presentation.core.components.material.IconToggleButton
import tachiyomi.presentation.core.components.useSelectableCards
import tachiyomi.presentation.core.i18n.stringResource

private val ReaderOrientationsWithoutDefault = ReaderOrientation.entries - ReaderOrientation.DEFAULT

@Composable
fun OrientationSelectDialog(
    onDismissRequest: () -> Unit,
    screenModel: ReaderSettingsScreenModel,
    onChange: (StringResource) -> Unit,
) {
    val manga by screenModel.mangaFlow.collectAsState()
    val orientation = remember(manga) { ReaderOrientation.fromPreference(manga?.readerOrientation?.toInt()) }
    // MIKO --> a series on "Default" still shows the rotation it uses as selected
    val currentOrientation = remember(orientation) {
        effectiveOrientation(
            seriesOrientation = orientation,
            defaultOrientation = ReaderOrientation.fromPreference(
                screenModel.preferences.defaultOrientationType().get(),
            ),
        )
    }
    // MIKO <--

    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        DialogContent(
            orientation = orientation,
            // MIKO -->
            currentOrientation = currentOrientation,
            // MIKO <--
            onChangeOrientation = {
                screenModel.onChangeOrientation(it)
                onChange(it.stringRes)
                onDismissRequest()
            },
        )
    }
}

@Composable
private fun DialogContent(
    orientation: ReaderOrientation,
    // MIKO -->
    currentOrientation: ReaderOrientation,
    // MIKO <--
    onChangeOrientation: (ReaderOrientation) -> Unit,
) {
    // MIKO --> highlight the rotation in use, also when it comes from "Default"
    var selected by remember { mutableStateOf(currentOrientation) }
    // MIKO <--

    ModeSelectionDialog(
        // MIKO --> the reset stays visible, disabled while the series already uses the default
        onUseDefault = {
            onChangeOrientation(
                ReaderOrientation.DEFAULT,
            )
        },
        useDefaultEnabled = orientation != ReaderOrientation.DEFAULT,
        // MIKO <--
        // MIKO --> a tap applies, as in the reader sheet (C2-28)
        onApply = null,
        // MIKO <--
    ) {
        val cards = useSelectableCards() // MIKO
        SettingsIconGrid(MR.strings.rotation_type) {
            items(ReaderOrientationsWithoutDefault) { mode ->
                // MIKO --> selectable cards (icon and name in one card); Classic keeps the toggle
                if (cards) {
                    SelectableCard(
                        title = stringResource(mode.stringRes),
                        selected = mode == selected,
                        onClick = {
                            selected = mode
                            onChangeOrientation(mode)
                        },
                        icon = mode.icon,
                        iconOnTop = true,
                    )
                    return@items
                }
                // MIKO <--
                IconToggleButton(
                    checked = mode == selected,
                    onCheckedChange = {
                        selected = mode
                        // MIKO -->
                        onChangeOrientation(mode)
                        // MIKO <--
                    },
                    modifier = Modifier.fillMaxWidth(),
                    imageVector = mode.icon,
                    title = stringResource(mode.stringRes),
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun DialogContentPreview() {
    TachiyomiPreviewTheme {
        Surface {
            Column {
                DialogContent(
                    orientation = ReaderOrientation.DEFAULT,
                    currentOrientation = ReaderOrientation.FREE,
                    onChangeOrientation = {},
                )

                DialogContent(
                    orientation = ReaderOrientation.FREE,
                    currentOrientation = ReaderOrientation.FREE,
                    onChangeOrientation = {},
                )
            }
        }
    }
}
