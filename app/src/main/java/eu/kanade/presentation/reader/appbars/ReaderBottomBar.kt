package eu.kanade.presentation.reader.appbars

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import eu.kanade.presentation.reader.UpscaleFirstRunSheet
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.reader.setting.ReaderBottomButton
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.util.waifu2x.UpscaleDeviceCapabilities
import eu.kanade.tachiyomi.util.waifu2x.UpscaleDeviceRules
import kotlinx.collections.immutable.ImmutableSet
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

@Composable
fun ReaderBottomBar(
    // SY -->
    enabledButtons: ImmutableSet<String>,
    // SY <--
    readingMode: ReadingMode,
    onClickReadingMode: () -> Unit,
    orientation: ReaderOrientation,
    onClickOrientation: () -> Unit,
    cropEnabled: Boolean,
    onClickCropBorder: () -> Unit,
    // KMK -->
    imageEnhancementEnabled: Boolean,
    onClickImageEnhancement: () -> Unit,
    // KMK <--
    onClickSettings: () -> Unit,
    // SY -->
    currentReadingMode: ReadingMode,
    dualPageSplitEnabled: Boolean,
    doublePages: Boolean,
    onClickChapterList: () -> Unit,
    onClickWebView: (() -> Unit)?,
    onClickBrowser: (() -> Unit)?,
    onClickShare: (() -> Unit)?,
    onClickPageLayout: () -> Unit,
    onClickShiftPage: () -> Unit,
    // SY <--
    modifier: Modifier = Modifier,
) {
    // KMK -->
    // MIKO: batch K (mockup 07) neutral icons; only an active "Enhance" is primary
    val iconColor = MaterialTheme.colorScheme.onSurface
    // KMK <--
    // MIKO --> §2.5.2 / batch K: labels under the icons whenever each button gets 64 dp, tooltips
    // otherwise
    val buttonCount = readerBottomBarButtonCount(
        enabledButtons = enabledButtons,
        hasWebView = onClickWebView != null,
        hasBrowser = onClickBrowser != null,
        hasShare = onClickShare != null,
        currentReadingMode = currentReadingMode,
        dualPageSplitEnabled = dualPageSplitEnabled,
        doublePages = doublePages,
    )
    // The bar spans the reader's window.
    val showLabels = readerBarShowsLabels(buttonCount, LocalConfiguration.current.screenWidthDp.toFloat())
    // MIKO <--
    Row(
        modifier = modifier
            .pointerInput(Unit) {},
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // SY -->
        if (ReaderBottomButton.ViewChapters.isIn(enabledButtons)) {
            // MIKO -->
            ReaderBarAction(
                label = stringResource(MR.strings.chapters),
                showLabel = showLabels,
                // MIKO <--
                onClick = onClickChapterList,
            ) {
                Icon(
                    imageVector = Icons.Outlined.FormatListNumbered,
                    contentDescription = stringResource(MR.strings.chapters),
                    // KMK -->
                    tint = iconColor,
                    // KMK <--
                )
            }
        }

        if (ReaderBottomButton.WebView.isIn(enabledButtons) && onClickWebView != null) {
            // MIKO -->
            ReaderBarAction(
                label = stringResource(MKMR.strings.reader_bar_web),
                showLabel = showLabels,
                // MIKO <--
                onClick = onClickWebView,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Public,
                    contentDescription = stringResource(MR.strings.action_open_in_web_view),
                    // KMK -->
                    tint = iconColor,
                    // KMK <--
                )
            }
        }

        if (ReaderBottomButton.Browser.isIn(enabledButtons) && onClickBrowser != null) {
            // MIKO -->
            ReaderBarAction(
                label = stringResource(MKMR.strings.reader_bar_browser),
                showLabel = showLabels,
                // MIKO <--
                onClick = onClickBrowser,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Explore,
                    contentDescription = stringResource(MR.strings.action_open_in_browser),
                    // KMK -->
                    tint = iconColor,
                    // KMK <--
                )
            }
        }

        if (ReaderBottomButton.Share.isIn(enabledButtons) && onClickShare != null) {
            // MIKO -->
            ReaderBarAction(
                label = stringResource(MR.strings.action_share),
                showLabel = showLabels,
                // MIKO <--
                onClick = onClickShare,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = stringResource(MR.strings.action_share),
                    // KMK -->
                    tint = iconColor,
                    // KMK <--
                )
            }
        }

        if (ReaderBottomButton.ReadingMode.isIn(enabledButtons)) {
            // MIKO -->
            ReaderBarAction(
                label = stringResource(MKMR.strings.reader_bar_mode),
                showLabel = showLabels,
                // MIKO <--
                onClick = onClickReadingMode,
            ) {
                Icon(
                    painter = painterResource(readingMode.iconRes),
                    contentDescription = stringResource(MR.strings.viewer),
                    // KMK -->
                    tint = iconColor,
                    // KMK <--
                )
            }
        }

        if (ReaderBottomButton.Rotation.isIn(enabledButtons)) {
            // MIKO -->
            ReaderBarAction(
                label = stringResource(MKMR.strings.reader_bar_rotation),
                showLabel = showLabels,
                // MIKO <--
                onClick = onClickOrientation,
            ) {
                Icon(
                    imageVector = orientation.icon,
                    contentDescription = stringResource(MR.strings.pref_rotation_type),
                    // KMK -->
                    tint = iconColor,
                    // KMK <--
                )
            }
        }

        val cropBorders = when (currentReadingMode) {
            ReadingMode.WEBTOON -> ReaderBottomButton.CropBordersWebtoon
            ReadingMode.CONTINUOUS_VERTICAL -> ReaderBottomButton.CropBordersContinuesVertical
            else -> ReaderBottomButton.CropBordersPager
        }
        if (cropBorders.isIn(enabledButtons)) {
            // MIKO -->
            ReaderBarAction(
                label = stringResource(MKMR.strings.reader_bar_crop),
                showLabel = showLabels,
                // MIKO <--
                onClick = onClickCropBorder,
            ) {
                Icon(
                    painter = painterResource(
                        if (cropEnabled) R.drawable.ic_crop_24dp else R.drawable.ic_crop_off_24dp,
                    ),
                    contentDescription = stringResource(MR.strings.pref_crop_borders),
                    // KMK -->
                    tint = iconColor,
                    // KMK <--
                )
            }
        }

        // KMK --> Image enhancement toggle
        // MIKO --> R2.7: the first tap opens the first-run sheet instead of turning on-device
        // enhancement on in silence (C2-21); F-01: it keeps opening it while no mode was ever
        // chosen. The button reads as a toggle with its state. §2.5.2: labelled like the other
        // bar buttons. F-15: it can be removed in "Bottom buttons", and its state is a filled
        // or outlined icon instead of a dimmed one.
        val readerPreferences = remember { Injekt.get<ReaderPreferences>() }
        val context = LocalContext.current
        var showUpscaleFirstRun by remember { mutableStateOf(false) }
        if (ReaderBottomButton.ImageEnhancement.isIn(enabledButtons)) {
            ReaderBarAction(
                label = stringResource(MKMR.strings.reader_bar_enhance),
                showLabel = showLabels,
                checked = imageEnhancementEnabled,
                onClick = {
                    if (UpscaleDeviceRules.shouldShowFirstRun(readerPreferences)) {
                        readerPreferences.upscaleFirstRunShown().set(true)
                        showUpscaleFirstRun = true
                    } else {
                        if (!imageEnhancementEnabled && !UpscaleDeviceRules.everActivated(readerPreferences)) {
                            // Turned on later by the button alone: still the device's performance.
                            UpscaleDeviceRules.applyFirstActivationDefaults(
                                readerPreferences,
                                UpscaleDeviceCapabilities.read(context.applicationContext),
                            )
                        }
                        onClickImageEnhancement()
                    }
                },
            ) {
                Icon(
                    imageVector = if (imageEnhancementEnabled) Icons.Filled.Image else Icons.Outlined.Image,
                    contentDescription = stringResource(MKMR.strings.reader_image_enhancement),
                    // Batch K (mockup 07): an active "Enhance" is the one primary button
                    tint = if (imageEnhancementEnabled) MaterialTheme.colorScheme.primary else iconColor,
                )
            }
        }
        if (showUpscaleFirstRun) {
            UpscaleFirstRunSheet(onDismissRequest = { showUpscaleFirstRun = false })
        }
        // MIKO <--
        // KMK <--

        if (
            !dualPageSplitEnabled &&
            ReaderBottomButton.PageLayout.isIn(enabledButtons) &&
            ReadingMode.isPagerType(currentReadingMode.flagValue)
        ) {
            // MIKO -->
            ReaderBarAction(
                label = stringResource(MKMR.strings.reader_bar_layout),
                showLabel = showLabels,
                // MIKO <--
                onClick = onClickPageLayout,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_book_open_variant_24dp),
                    contentDescription = stringResource(SYMR.strings.page_layout),
                    // KMK -->
                    tint = iconColor,
                    // KMK <--
                )
            }
        }

        if (doublePages) {
            // MIKO -->
            ReaderBarAction(
                label = stringResource(MKMR.strings.reader_bar_shift),
                showLabel = showLabels,
                // MIKO <--
                onClick = onClickShiftPage,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_page_next_outline_24dp),
                    contentDescription = stringResource(SYMR.strings.shift_double_pages),
                    // KMK -->
                    tint = iconColor,
                    // KMK <--
                )
            }
        }

        // MIKO -->
        ReaderBarAction(
            label = stringResource(MR.strings.action_settings),
            showLabel = showLabels,
            // MIKO <--
            onClick = onClickSettings,
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = stringResource(MR.strings.action_settings),
                // KMK -->
                tint = iconColor,
                // KMK <--
            )
        }
        // SY <--
    }
}
