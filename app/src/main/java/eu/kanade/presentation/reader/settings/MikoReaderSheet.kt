package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ChromeReaderMode
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import eu.kanade.domain.manga.model.readerOrientation
import eu.kanade.domain.manga.model.readingMode
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.reader.UpscaleProgressSheet
import eu.kanade.presentation.reader.statusLine
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsActivity
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.UpscaleDeviceCapabilities
import eu.kanade.tachiyomi.util.waifu2x.UpscaleDeviceRules
import eu.kanade.tachiyomi.util.waifu2x.progress.IndicatorState
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleProgressStore
import eu.kanade.tachiyomi.util.waifu2x.progress.activeIndicator
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.HeadingItem
import tachiyomi.presentation.core.components.RadioItem
import tachiyomi.presentation.core.components.SettingRow
import tachiyomi.presentation.core.components.SettingRowControl
import tachiyomi.presentation.core.components.SettingRowDefaults
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.components.SliderItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.text.NumberFormat
import java.util.WeakHashMap

/**
 * MIKO — R3.1: the reader's quick sheet (proposal §2.5.1). It replaces `ReaderSettingsDialog`:
 * three fixed tabs (Reading · Display · Enhance) in a sheet of one height (`sheet-reader`, 60 %,
 * the whole height on a compact window) that no tab changes; only the handle drags it closed.
 * Everything that is not an in-reading control lives in Settings › Reader, one tap away.
 *
 * @param legacyPage the page number the phase-2 entry points still pass (see [readerSheetEntryFor]);
 *   null opens the tab used last in this reading session.
 */
@Composable
fun MikoReaderSheet(
    onDismissRequest: () -> Unit,
    onShowMenus: () -> Unit,
    onHideMenus: () -> Unit,
    screenModel: ReaderSettingsScreenModel,
    legacyPage: Int? = null,
) {
    val entry = remember(legacyPage) { legacyPage?.let(::readerSheetEntryFor) }
    // L18: saveable, so a rotation reopens the same sheet on the same tab
    var showProgress by rememberSaveable(legacyPage) { mutableStateOf(entry == ReaderSheetEntry.Progress) }
    if (showProgress) {
        UpscaleProgressSheet(
            onDismissRequest = onDismissRequest,
            // Reloading the pages runs the failed ones again; finished ones come from the cache.
            onRetryFailed = screenModel.onRequestReload,
            onReenhanceChapter = screenModel::forceReupscale,
        )
        return
    }

    var tab by rememberSaveable(legacyPage) {
        mutableStateOf(initialReaderSheetTab(entry, ReaderSheetMemory.lastTab(screenModel)))
    }
    val dismiss = {
        onDismissRequest()
        onShowMenus()
    }
    val context = LocalContext.current
    val openSettings = { enhancement: Boolean ->
        dismiss()
        context.startActivity(ReaderSettingsActivity.newIntent(context, enhancement))
    }
    val heightDp = readerSheetHeightDp(LocalConfiguration.current.screenHeightDp)

    AdaptiveSheet(
        onDismissRequest = dismiss,
        enableSwipeDismiss = false,
        modifier = Modifier.height(heightDp.dp),
    ) {
        // The Display tab keeps the page visible and undimmed: the colour filter previews live.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        LaunchedEffect(tab) {
            if (tab == MikoReaderSheetTab.DISPLAY) {
                window?.setDimAmount(0f)
                onHideMenus()
            } else {
                window?.setDimAmount(0.5f)
                onShowMenus()
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            SheetHandle(onDismiss = dismiss)
            SheetTabs(
                selected = tab,
                onSelect = {
                    tab = it
                    ReaderSheetMemory.save(screenModel, it)
                },
            )
            HorizontalDivider()
            key(tab) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp),
                ) {
                    when (tab) {
                        MikoReaderSheetTab.READING -> ReadingTab(
                            screenModel = screenModel,
                            onOpenAllSettings = { openSettings(false) },
                        )
                        MikoReaderSheetTab.DISPLAY -> DisplayTab(screenModel)
                        MikoReaderSheetTab.ENHANCE -> EnhanceTab(
                            screenModel = screenModel,
                            onOpenProgress = { showProgress = true },
                            onOpenEnhancementSettings = { openSettings(true) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * The last tab per reading session, keyed by [ReaderSettingsScreenModel.sessionKey]: the screen
 * model is built again on every rotation, the reader state it reads is not.
 */
private object ReaderSheetMemory {
    private val lastTabs = WeakHashMap<Any, MikoReaderSheetTab>()

    fun lastTab(screenModel: ReaderSettingsScreenModel): MikoReaderSheetTab? = lastTabs[screenModel.sessionKey]

    fun save(screenModel: ReaderSettingsScreenModel, tab: MikoReaderSheetTab) {
        lastTabs[screenModel.sessionKey] = tab
    }
}

/**
 * The only place that drags the sheet closed, and a tap on it closes it too (the phone test of
 * phase 3 found that only the drag worked). TalkBack gets a "close" button with the same action.
 */
@Composable
private fun SheetHandle(onDismiss: () -> Unit) {
    val threshold = with(LocalDensity.current) { HANDLE_DISMISS_DISTANCE.toPx() }
    var dragged by remember { mutableFloatStateOf(0f) }
    val closeLabel = stringResource(MKMR.strings.reader_sheet_close)
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .draggable(
                state = rememberDraggableState { delta -> dragged += delta },
                orientation = Orientation.Vertical,
                onDragStarted = { dragged = 0f },
                onDragStopped = { velocity ->
                    if (dragged > threshold || velocity > HANDLE_DISMISS_VELOCITY) onDismiss()
                },
            )
            // A tap that turns into a drag is cancelled by the draggable above, so both coexist.
            .pointerInput(Unit) { detectTapGestures(onTap = { currentOnDismiss() }) }
            .clearAndSetSemantics {
                contentDescription = closeLabel
                role = Role.Button
                onClick(label = closeLabel) {
                    onDismiss()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        BottomSheetDefaults.DragHandle()
    }
}

/** Three fixed tabs with icon and a one-word label; they fit at 412 dp with a 1.3× font. */
@Composable
private fun SheetTabs(selected: MikoReaderSheetTab, onSelect: (MikoReaderSheetTab) -> Unit) {
    PrimaryTabRow(
        selectedTabIndex = selected.ordinal,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        divider = {},
    ) {
        MikoReaderSheetTab.entries.forEach { tab ->
            Tab(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                text = {
                    Text(
                        text = stringResource(
                            when (tab) {
                                MikoReaderSheetTab.READING -> MKMR.strings.reader_sheet_tab_reading
                                MikoReaderSheetTab.DISPLAY -> MKMR.strings.reader_sheet_tab_display
                                MikoReaderSheetTab.ENHANCE -> MKMR.strings.reader_sheet_tab_enhance
                            },
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                icon = {
                    when (tab) {
                        MikoReaderSheetTab.READING -> Icon(Icons.AutoMirrored.Outlined.ChromeReaderMode, null)
                        MikoReaderSheetTab.DISPLAY -> Icon(Icons.Outlined.Palette, null)
                        MikoReaderSheetTab.ENHANCE -> Icon(painterResource(R.drawable.ic_photo_24dp), null)
                    }
                },
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// region Reading

@Composable
private fun ReadingTab(screenModel: ReaderSettingsScreenModel, onOpenAllSettings: () -> Unit) {
    val preferences = screenModel.preferences
    val writer = remember(screenModel) {
        ReaderSheetWriter(preferences, screenModel.onChangeReadingMode, screenModel.onChangeOrientation)
    }
    var scope by rememberSaveable { mutableStateOf(ReaderSheetScope.SERIES) }

    val manga by screenModel.mangaFlow.collectAsState()
    val viewer by screenModel.viewerFlow.collectAsState()
    val seriesMode = remember(manga) { ReadingMode.fromPreference(manga?.readingMode?.toInt()) }
    val seriesOrientation = remember(manga) { ReaderOrientation.fromPreference(manga?.readerOrientation?.toInt()) }
    val defaultModeFlag by preferences.defaultReadingMode().collectAsState()
    val defaultOrientationFlag by preferences.defaultOrientationType().collectAsState()
    val viewerIsWebtoon = viewer?.let { it is WebtoonViewer }
    val defaultMode = ReadingMode.fromPreference(defaultModeFlag)
    val (resolvedDefault, automatic) = resolveDefaultReadingMode(defaultMode, viewerIsWebtoon)
    val (storedDefault, _) = resolveDefaultReadingMode(defaultMode, null)

    val effectiveSeriesMode = if (seriesMode == ReadingMode.DEFAULT) resolvedDefault else seriesMode
    val shownMode = when (scope) {
        ReaderSheetScope.SERIES -> effectiveSeriesMode
        ReaderSheetScope.ALL -> storedDefault
    }
    val choice = ReadingModeChoice.of(shownMode) ?: ReadingModeChoice(ReaderSheetType.PAGES)

    SheetSegmentedRow(
        options = listOf(
            ReaderSheetScope.SERIES to stringResource(MKMR.strings.reader_sheet_scope_series),
            ReaderSheetScope.ALL to stringResource(MKMR.strings.reader_sheet_scope_all),
        ),
        selected = scope,
        onSelect = { scope = it },
    )

    SheetLabel(stringResource(MKMR.strings.reader_sheet_type))
    SheetSegmentedRow(
        options = listOf(
            ReaderSheetType.PAGES to stringResource(MKMR.strings.reader_sheet_type_pages),
            ReaderSheetType.STRIP to stringResource(MKMR.strings.reader_sheet_type_strip),
        ),
        selected = choice.type,
        onSelect = { writer.setReadingMode(scope, choice.copy(type = it).toReadingMode()) },
    )

    if (choice.type == ReaderSheetType.PAGES) {
        SheetLabel(stringResource(MKMR.strings.reader_sheet_direction))
        SheetSegmentedRow(
            options = listOf(
                ReaderSheetDirection.LTR to stringResource(MKMR.strings.reader_sheet_direction_ltr),
                ReaderSheetDirection.RTL to stringResource(MKMR.strings.reader_sheet_direction_rtl),
                ReaderSheetDirection.TTB to stringResource(MKMR.strings.reader_sheet_direction_ttb),
            ),
            selected = choice.direction,
            onSelect = { writer.setReadingMode(scope, choice.copy(direction = it).toReadingMode()) },
            glyphs = DIRECTION_GLYPHS,
        )
    } else {
        CheckboxItem(
            label = stringResource(MKMR.strings.reader_sheet_gaps),
            checked = choice.gaps,
            onClick = { writer.setReadingMode(scope, choice.copy(gaps = !choice.gaps).toReadingMode()) },
        )
    }

    if (scope == ReaderSheetScope.SERIES) {
        val defaultName = stringResource(resolvedDefault.stringRes)
        FlowRow(
            modifier = Modifier.padding(horizontal = SettingsItemsPaddings.Horizontal),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            FilterChip(
                selected = seriesMode == ReadingMode.DEFAULT,
                onClick = { writer.setReadingMode(ReaderSheetScope.SERIES, ReadingMode.DEFAULT) },
                label = { Text(stringResource(MKMR.strings.reader_sheet_use_default)) },
            )
            Text(
                text = stringResource(
                    MKMR.strings.reader_sheet_default_is,
                    if (automatic) stringResource(MKMR.strings.reader_sheet_default_auto, defaultName) else defaultName,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .padding(vertical = 8.dp),
            )
        }
    }

    val orientation = when (scope) {
        ReaderSheetScope.SERIES -> seriesOrientation
        ReaderSheetScope.ALL -> ReaderOrientation.fromPreference(defaultOrientationFlag)
    }
    val orientationOptions = when (scope) {
        ReaderSheetScope.SERIES -> ReaderOrientation.entries
        ReaderSheetScope.ALL -> ReaderOrientation.entries - ReaderOrientation.DEFAULT
    }
    SheetChoiceRow(
        title = stringResource(MR.strings.rotation_type),
        options = orientationOptions.map { it to stringResource(it.stringRes) },
        selected = orientation,
        onSelect = { writer.setOrientation(scope, it) },
    )

    // Only the active mode's group, five rows at most; the rest is in Settings › Reader.
    HeadingItem(stringResource(MKMR.strings.reader_sheet_scope_all_group))
    if (viewerIsWebtoon == true) {
        StripRows(preferences, continuousVertical = effectiveSeriesMode == ReadingMode.CONTINUOUS_VERTICAL)
    } else {
        PagedRows(preferences)
    }

    SettingRow(
        title = stringResource(MKMR.strings.reader_sheet_all_settings),
        control = SettingRowControl.Navigation,
        onClick = onOpenAllSettings,
        style = SettingRowDefaults.sheetStyle(),
        leading = { Spacer(modifier = Modifier.size(24.dp)) },
        trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null) },
    )
}

@Composable
private fun PagedRows(preferences: ReaderPreferences) {
    val navigationMode by preferences.navigationModePager().collectAsState()
    SheetChoiceRow(
        title = stringResource(MR.strings.pref_viewer_nav),
        options = ReaderPreferences.TapZones.mapIndexed { index, res -> index to stringResource(res) },
        selected = navigationMode,
        onSelect = preferences.navigationModePager()::set,
    )

    val imageScaleType by preferences.imageScaleType().collectAsState()
    SheetChoiceRow(
        title = stringResource(MR.strings.pref_image_scale_type),
        options = ReaderPreferences.ImageScaleType.mapIndexed { index, res -> index + 1 to stringResource(res) },
        selected = imageScaleType,
        onSelect = preferences.imageScaleType()::set,
    )

    CheckboxItem(
        label = stringResource(MR.strings.pref_crop_borders),
        pref = preferences.cropBorders(),
    )

    val pageLayout by preferences.pageLayout().collectAsState()
    SheetChoiceRow(
        title = stringResource(SYMR.strings.page_layout),
        options = ReaderPreferences.PageLayouts.mapIndexed { index, res -> index to stringResource(res) },
        selected = pageLayout,
        onSelect = preferences.pageLayout()::set,
    )

    if (imageScaleType in ReaderPreferences.zoomWideImagesAllowedList) {
        CheckboxItem(
            label = stringResource(MR.strings.pref_landscape_zoom),
            pref = preferences.landscapeZoom(),
        )
    }
}

@Composable
private fun StripRows(preferences: ReaderPreferences, continuousVertical: Boolean) {
    val navigationMode by preferences.navigationModeWebtoon().collectAsState()
    SheetChoiceRow(
        title = stringResource(MR.strings.pref_viewer_nav),
        options = ReaderPreferences.TapZones.mapIndexed { index, res -> index to stringResource(res) },
        selected = navigationMode,
        onSelect = preferences.navigationModeWebtoon()::set,
    )

    val numberFormat = remember { NumberFormat.getPercentInstance() }
    val sidePadding by preferences.webtoonSidePadding().collectAsState()
    SliderItem(
        value = sidePadding,
        valueRange = ReaderPreferences.WEBTOON_PADDING_MIN..ReaderPreferences.WEBTOON_PADDING_MAX,
        label = stringResource(MR.strings.pref_webtoon_side_padding),
        valueString = numberFormat.format(sidePadding / 100f),
        onChange = preferences.webtoonSidePadding()::set,
        pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    )

    CheckboxItem(
        label = stringResource(MR.strings.pref_crop_borders),
        pref = if (continuousVertical) {
            preferences.cropBordersContinuousVertical()
        } else {
            preferences.cropBordersWebtoon()
        },
    )

    CheckboxItem(
        label = stringResource(MR.strings.pref_double_tap_zoom),
        pref = preferences.webtoonDoubleTapZoomEnabled(),
    )

    val scaleType by preferences.webtoonScaleType().collectAsState()
    SheetChoiceRow(
        title = stringResource(MKMR.strings.reader_pref_webtoon_smart_scale),
        options = ReaderPreferences.WebtoonScaleType.entries.map { it to stringResource(it.titleRes) },
        selected = scaleType,
        onSelect = preferences.webtoonScaleType()::set,
    )
}

// endregion

// region Display

private val readerThemes = listOf(
    1 to MR.strings.black_background,
    2 to MR.strings.gray_background,
    0 to MR.strings.white_background,
    3 to MR.strings.automatic_background,
)

@Composable
private fun DisplayTab(screenModel: ReaderSettingsScreenModel) {
    val preferences = screenModel.preferences
    HeadingItem(stringResource(MKMR.strings.reader_sheet_scope_all_group))

    val readerTheme by preferences.readerTheme().collectAsState()
    SheetChoiceRow(
        title = stringResource(MR.strings.pref_reader_theme),
        options = readerThemes.map { (value, res) -> value to stringResource(res) },
        selected = readerTheme,
        onSelect = preferences.readerTheme()::set,
    )

    // Brightness, colour filter (its sliders open inside the fixed height), grayscale, invert.
    ColorFilterPage(screenModel)

    CheckboxItem(
        label = stringResource(MR.strings.pref_keep_screen_on),
        pref = preferences.keepScreenOn(),
    )
    CheckboxItem(
        label = stringResource(MR.strings.pref_show_page_number),
        pref = preferences.showPageNumber(),
    )
}

// endregion

// region Enhance

@Composable
private fun EnhanceTab(
    screenModel: ReaderSettingsScreenModel,
    onOpenProgress: () -> Unit,
    onOpenEnhancementSettings: () -> Unit,
) {
    val preferences = screenModel.preferences
    val store = remember { Injekt.get<UpscaleProgressStore>() }
    val indicatorFlow = remember(store) { store.activeIndicator() }
    val indicator by indicatorFlow.collectAsState(IndicatorState.Hidden)
    val mode by preferences.enhancementMode().collectAsState()
    val context = LocalContext.current

    Text(
        text = when {
            mode == EnhancementMode.NONE -> stringResource(MKMR.strings.reader_sheet_enhance_off)
            indicator == IndicatorState.Hidden -> stringResource(MKMR.strings.reader_sheet_enhance_idle)
            else -> statusLine(indicator)
        },
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 8.dp),
    )

    // The Image enhancement screen's connected row: its labels wrap (or stack) instead of the
    // segmented buttons' one ellipsized line ("En este dispos…" at 1.0x).
    ConnectedChoiceRow(
        options = listOf(
            ChoiceOption(EnhancementMode.NONE, stringResource(MKMR.strings.reader_enhancement_none)),
            ChoiceOption(EnhancementMode.LOCAL, stringResource(MKMR.strings.reader_enhancement_live)),
            ChoiceOption(EnhancementMode.REMOTE, stringResource(MKMR.strings.reader_enhancement_remote)),
        ),
        selected = mode,
        onSelect = { newMode ->
            if (newMode != mode) {
                // As on the Image enhancement screen: a first on-device activation starts at the
                // device's recommended performance (read before the mode marks it activated).
                if (newMode == EnhancementMode.LOCAL) {
                    UpscaleDeviceRules.applyFirstActivationDefaults(
                        preferences,
                        UpscaleDeviceCapabilities.read(context.applicationContext),
                    )
                }
                preferences.enhancementMode().set(newMode)
            }
        },
        modifier = Modifier.padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 8.dp),
    )

    if (mode == EnhancementMode.REMOTE) {
        // The same validated address fields and "Save and test" as the Image enhancement screen.
        val formScope = rememberCoroutineScope()
        val serverForm = remember(preferences) { UpscaleServerForm(preferences, formScope) }
        UpscaleServerSection(serverForm)
    }

    if (mode != EnhancementMode.NONE) {
        SettingRow(
            title = stringResource(MKMR.strings.reader_sheet_enhance_progress),
            control = SettingRowControl.Navigation,
            onClick = onOpenProgress,
            style = SettingRowDefaults.sheetStyle(),
            leading = { Spacer(modifier = Modifier.size(24.dp)) },
            trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null) },
        )

        var confirmAgain by remember { mutableStateOf(false) }
        SettingRow(
            title = stringResource(MKMR.strings.reader_sheet_enhance_again),
            control = SettingRowControl.Action,
            onClick = { confirmAgain = true },
            style = SettingRowDefaults.sheetStyle(),
            leading = { Spacer(modifier = Modifier.size(24.dp)) },
        )
        if (confirmAgain) {
            AlertDialog(
                onDismissRequest = { confirmAgain = false },
                title = { Text(stringResource(MKMR.strings.reader_sheet_enhance_again)) },
                text = { Text(stringResource(MKMR.strings.reader_sheet_enhance_again_confirm)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmAgain = false
                            screenModel.forceReupscale()
                        },
                    ) {
                        Text(stringResource(MKMR.strings.reader_sheet_enhance_again))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmAgain = false }) {
                        Text(stringResource(MR.strings.action_cancel))
                    }
                },
            )
        }

        // The indicator, the slider strip and the preload live in "Image enhancement › While you
        // read" (R2.6); this tab only links there.
    }

    SettingRow(
        title = stringResource(MKMR.strings.reader_sheet_enhance_configure),
        control = SettingRowControl.Navigation,
        onClick = onOpenEnhancementSettings,
        style = SettingRowDefaults.sheetStyle(),
        leading = { Spacer(modifier = Modifier.size(24.dp)) },
        trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null) },
    )
}

// endregion

// region Shared rows

@Composable
private fun SheetLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(
            start = SettingsItemsPaddings.Horizontal,
            end = SettingsItemsPaddings.Horizontal,
            top = 8.dp,
        ),
    )
}

/**
 * Connected buttons that apply on tap and show the current value. [glyphs] replaces the visible
 * label with a short symbol (the reading direction arrows); the full label stays the spoken name.
 */
@Composable
private fun <T> SheetSegmentedRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    glyphs: List<String>? = null,
) {
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 8.dp),
    ) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
            ) {
                val glyph = glyphs?.getOrNull(index)
                if (glyph != null) {
                    Text(
                        text = glyph,
                        modifier = Modifier.clearAndSetSemantics { contentDescription = label },
                    )
                } else {
                    Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** A row that shows the current value and opens the full list; a choice applies at once. */
@Composable
private fun <T> SheetChoiceRow(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    SettingRow(
        title = title,
        summary = options.firstOrNull { it.first == selected }?.second,
        control = SettingRowControl.Navigation,
        onClick = { open = true },
        style = SettingRowDefaults.sheetStyle(),
        leading = { Spacer(modifier = Modifier.size(24.dp)) },
    )
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    options.forEach { (value, label) ->
                        RadioItem(
                            label = label,
                            selected = value == selected,
                            onClick = {
                                onSelect(value)
                                open = false
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false }) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            },
        )
    }
}

// endregion

private val DIRECTION_GLYPHS = listOf("→", "←", "↓")
private val HANDLE_DISMISS_DISTANCE = 56.dp
private const val HANDLE_DISMISS_VELOCITY = 1500f
