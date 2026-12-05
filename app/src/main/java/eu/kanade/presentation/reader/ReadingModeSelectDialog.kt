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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.manga.model.readingMode
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.reader.components.ModeSelectionDialog
import eu.kanade.presentation.reader.settings.effectiveReadingMode
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.SelectableCard
import tachiyomi.presentation.core.components.SettingsIconGrid
import tachiyomi.presentation.core.components.material.IconToggleButton
import tachiyomi.presentation.core.components.useSelectableCards
import tachiyomi.presentation.core.i18n.stringResource

private val ReadingModesWithoutDefault = ReadingMode.entries - ReadingMode.DEFAULT

@Composable
fun ReadingModeSelectDialog(
    onDismissRequest: () -> Unit,
    screenModel: ReaderSettingsScreenModel,
    onChange: (StringResource) -> Unit,
) {
    val manga by screenModel.mangaFlow.collectAsState()
    val readingMode = remember(manga) { ReadingMode.fromPreference(manga?.readingMode?.toInt()) }
    // MIKO --> a series on "Default" still shows the mode it reads in as selected
    val viewer by screenModel.viewerFlow.collectAsState()
    val currentMode = remember(readingMode, viewer) {
        effectiveReadingMode(
            seriesMode = readingMode,
            defaultMode = ReadingMode.fromPreference(screenModel.preferences.defaultReadingMode().get()),
            viewerIsWebtoon = viewer?.let { it is WebtoonViewer },
        )
    }
    // MIKO <--

    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        DialogContent(
            readingMode = readingMode,
            // MIKO -->
            currentMode = currentMode,
            // MIKO <--
            onChangeReadingMode = {
                screenModel.onChangeReadingMode(it)
                onChange(it.stringRes)
                onDismissRequest()
            },
        )
    }
}

@Composable
private fun DialogContent(
    readingMode: ReadingMode,
    // MIKO -->
    currentMode: ReadingMode,
    // MIKO <--
    onChangeReadingMode: (ReadingMode) -> Unit,
) {
    // MIKO --> highlight the mode in use, also when it comes from "Default"
    var selected by remember { mutableStateOf(currentMode) }
    // MIKO <--

    ModeSelectionDialog(
        // MIKO --> the reset stays visible, disabled while the series already uses the default
        onUseDefault = { onChangeReadingMode(ReadingMode.DEFAULT) },
        useDefaultEnabled = readingMode != ReadingMode.DEFAULT,
        // MIKO <--
        // MIKO --> a tap applies, as in the reader sheet (C2-28)
        onApply = null,
        // MIKO <--
    ) {
        val cards = useSelectableCards() // MIKO
        SettingsIconGrid(MR.strings.pref_category_reading_mode) {
            items(ReadingModesWithoutDefault) { mode ->
                // MIKO --> selectable cards (icon and name in one card); Classic keeps the toggle
                if (cards) {
                    SelectableCard(
                        title = stringResource(mode.stringRes),
                        selected = mode == selected,
                        onClick = {
                            selected = mode
                            onChangeReadingMode(mode)
                        },
                        icon = ImageVector.vectorResource(mode.iconRes),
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
                        onChangeReadingMode(mode)
                        // MIKO <--
                    },
                    modifier = Modifier.fillMaxWidth(),
                    imageVector = ImageVector.vectorResource(mode.iconRes),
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
                    readingMode = ReadingMode.DEFAULT,
                    currentMode = ReadingMode.RIGHT_TO_LEFT,
                    onChangeReadingMode = {},
                )

                DialogContent(
                    readingMode = ReadingMode.LEFT_TO_RIGHT,
                    currentMode = ReadingMode.LEFT_TO_RIGHT,
                    onChangeReadingMode = {},
                )
            }
        }
    }
}
