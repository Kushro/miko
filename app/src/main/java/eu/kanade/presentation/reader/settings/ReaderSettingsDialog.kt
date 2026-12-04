package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import eu.kanade.presentation.components.TabbedDialog
import eu.kanade.presentation.components.TabbedDialogPaddings
import eu.kanade.presentation.reader.UpscaleProgressSheet
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource

// MIKO --> what the image-enhancement indicator opens: the settings tab, or (R2.4) the
// "Enhancement progress" sheet, which replaced the fifth "Chapter progress" tab
const val READER_SETTINGS_UPSCALING_TAB = 3
const val READER_SETTINGS_UPSCALE_PROGRESS_TAB = 4
// MIKO <--

@Composable
fun ReaderSettingsDialog(
    onDismissRequest: () -> Unit,
    onShowMenus: () -> Unit,
    onHideMenus: () -> Unit,
    screenModel: ReaderSettingsScreenModel,
    // MIKO -->
    initialPage: Int = 0,
    // MIKO <--
) {
    // MIKO --> R2.4: the progress has its own sheet now; four tabs that no longer truncate (C2-13)
    if (initialPage == READER_SETTINGS_UPSCALE_PROGRESS_TAB) {
        UpscaleProgressSheet(
            onDismissRequest = onDismissRequest,
            // Reloading the pages runs the failed ones again; finished ones come from the cache.
            onRetryFailed = screenModel.onRequestReload,
            onReenhanceChapter = screenModel::forceReupscale,
        )
        return
    }
    // MIKO <--
    val tabTitles = persistentListOf(
        stringResource(MR.strings.pref_category_reading_mode),
        stringResource(MR.strings.pref_category_general),
        stringResource(MR.strings.custom_filter),
        stringResource(MKMR.strings.upscaling_tab),
    )
    // MIKO --> opened from the enhancement indicator on its own tab
    val pagerState = rememberPagerState(initialPage = initialPage.coerceIn(0, tabTitles.lastIndex)) { tabTitles.size }
    // MIKO <--

    BoxWithConstraints {
        TabbedDialog(
            modifier = Modifier.heightIn(max = maxHeight * 0.75f),
            onDismissRequest = {
                onDismissRequest()
                onShowMenus()
            },
            tabTitles = tabTitles,
            pagerState = pagerState,
        ) { page ->
            val window = (LocalView.current.parent as? DialogWindowProvider)?.window

            LaunchedEffect(pagerState.currentPage) {
                if (pagerState.currentPage == 2) {
                    window?.setDimAmount(0f)
                    onHideMenus()
                } else {
                    window?.setDimAmount(0.5f)
                    onShowMenus()
                }
            }

            Column(
                modifier = Modifier
                    .padding(vertical = TabbedDialogPaddings.Vertical)
                    .verticalScroll(rememberScrollState()),
            ) {
                when (page) {
                    0 -> ReadingModePage(screenModel)
                    1 -> GeneralPage(screenModel)
                    2 -> ColorFilterPage(screenModel)
                    3 -> UpscalingPage(screenModel)
                }
            }
        }
    }
}
