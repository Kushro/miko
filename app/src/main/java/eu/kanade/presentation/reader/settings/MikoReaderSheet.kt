package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.ImportContacts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LeadingIconTab
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.graphics.alpha
import androidx.core.graphics.blue
import androidx.core.graphics.green
import androidx.core.graphics.red
import eu.kanade.domain.manga.model.readerOrientation
import eu.kanade.domain.manga.model.readingMode
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.reader.UpscaleProgressSheet
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsActivity
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.HeadingItem
import tachiyomi.presentation.core.components.RadioItem
import tachiyomi.presentation.core.components.SettingRow
import tachiyomi.presentation.core.components.SettingRowControl
import tachiyomi.presentation.core.components.SettingRowDefaults
import tachiyomi.presentation.core.components.SettingsChipRow
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import java.text.NumberFormat
import java.util.Locale
import java.util.WeakHashMap
import kotlin.math.roundToInt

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
    // Batch G (mockups 15-17): the reader's overlay theme maps `bodyLarge` to `bodySmall` (KMK,
    // for its own captions), which made every row label smaller than its value. The sheet gets
    // the standard `bodyLarge` back.
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        shapes = MaterialTheme.shapes,
        typography = MaterialTheme.typography.copy(bodyLarge = Typography().bodyLarge),
    ) {
        MikoReaderSheetContent(onDismissRequest, onShowMenus, onHideMenus, screenModel, legacyPage)
    }
}

@Composable
private fun MikoReaderSheetContent(
    onDismissRequest: () -> Unit,
    onShowMenus: () -> Unit,
    onHideMenus: () -> Unit,
    screenModel: ReaderSettingsScreenModel,
    legacyPage: Int?,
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
    // Batch K: 60 % of the whole window (screenHeightDp leaves the system bars out: 54.7 %)
    val windowHeightPx = LocalWindowInfo.current.containerSize.height
    val heightDp = readerSheetHeightDp(with(LocalDensity.current) { windowHeightPx.toDp() }.value.toInt())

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
            // Batch G (mockups 15-17): icon and label side by side
            LeadingIconTab(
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
                // F-17: the mockup's menu_book / brightness_6 / image
                icon = {
                    when (tab) {
                        // Batch L (mockup 15): an outlined open book (Outlined.MenuBook draws a solid page)
                        MikoReaderSheetTab.READING -> Icon(Icons.Outlined.ImportContacts, null)
                        MikoReaderSheetTab.DISPLAY -> Icon(Icons.Outlined.Brightness6, null)
                        MikoReaderSheetTab.ENHANCE -> Icon(Icons.Outlined.Image, null)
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

    // F-17: mockup 15 heads the scope with "Mode and rotation"; the type row needs no label of
    // its own (its two buttons say "Pages" and "Strip").
    SheetSectionHeading(stringResource(MKMR.strings.reader_sheet_mode_rotation))
    SheetSegmentedRow(
        options = listOf(
            ReaderSheetScope.SERIES to stringResource(MKMR.strings.reader_sheet_scope_series),
            ReaderSheetScope.ALL to stringResource(MKMR.strings.reader_sheet_scope_all),
        ),
        selected = scope,
        onSelect = { scope = it },
    )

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
        SheetSwitchRow(
            label = stringResource(MKMR.strings.reader_sheet_gaps),
            checked = choice.gaps,
            onToggle = { writer.setReadingMode(scope, choice.copy(gaps = !choice.gaps).toReadingMode()) },
        )
    }

    if (scope == ReaderSheetScope.SERIES) {
        // F-17: one line that says what the default is, and the way back to it.
        DefaultModeLine(
            modeName = stringResource(resolvedDefault.stringRes),
            automatic = automatic,
            inUse = seriesMode == ReadingMode.DEFAULT,
            onUseDefault = { writer.setReadingMode(ReaderSheetScope.SERIES, ReadingMode.DEFAULT) },
        )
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
        // Batch F (mockup 15): "Rotación" and "Predeterminada", not the upstream "Original"
        title = stringResource(MKMR.strings.reader_sheet_rotation),
        options = orientationOptions.map {
            it to if (it == ReaderOrientation.DEFAULT) {
                stringResource(MKMR.strings.reader_sheet_rotation_default)
            } else {
                stringResource(it.stringRes)
            }
        },
        selected = orientation,
        onSelect = { writer.setOrientation(scope, it) },
    )

    // Only the active mode's group, five rows at most; the rest is in Settings › Reader. F-17:
    // headed by the mode, with its scope on the right.
    val strip = viewerIsWebtoon == true
    SheetSectionHeading(
        text = stringResource(
            if (strip) MKMR.strings.reader_sheet_group_strip else MKMR.strings.reader_sheet_type_pages,
        ),
        scope = stringResource(MKMR.strings.reader_sheet_scope_all),
    )
    if (strip) {
        StripRows(preferences, continuousVertical = effectiveSeriesMode == ReadingMode.CONTINUOUS_VERTICAL)
    } else {
        PagedRows(preferences)
    }

    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
    val primary = MaterialTheme.colorScheme.primary
    val linkStyle = readingRowStyle()
    SettingRow(
        title = stringResource(MKMR.strings.reader_sheet_all_settings),
        control = SettingRowControl.Navigation,
        onClick = onOpenAllSettings,
        style = linkStyle.copy(titleStyle = linkStyle.titleStyle.copy(color = primary)),
        trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = primary) },
    )
}

/**
 * "Automatic: vertical strip." and the way back to it, as one line (mockup 15). While the series
 * already uses the default, the action shows a check and is announced as selected.
 */
@Composable
private fun DefaultModeLine(modeName: String, automatic: Boolean, inUse: Boolean, onUseDefault: () -> Unit) {
    val locale = remember { Locale.getDefault() }
    val name = modeName.replaceFirstChar { it.lowercase(locale) }
    val line = stringResource(
        if (automatic) MKMR.strings.reader_sheet_default_line_auto else MKMR.strings.reader_sheet_default_line,
        name,
    )
    val link = stringResource(MKMR.strings.reader_sheet_use_default)
    val linkColor = if (inUse) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
    val currentOnUseDefault by rememberUpdatedState(onUseDefault)
    // Batch K/L (mockup 15): one text, the link flowing on the same line as the sentence (a
    // separate element wrapped onto its own line); once the series follows the default it is
    // dimmed. The whole line is a 48 dp target with the same action for touch and TalkBack.
    val text = remember(line, link, linkColor) {
        buildAnnotatedString {
            append(line)
            append(' ')
            withLink(
                LinkAnnotation.Clickable(
                    tag = "use-default",
                    styles = TextLinkStyles(SpanStyle(color = linkColor, fontWeight = FontWeight.Medium)),
                ) { currentOnUseDefault() },
            ) { append(link) }
        }
    }
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClickLabel = link, onClick = onUseDefault)
            .semantics { selected = inUse }
            .padding(horizontal = SettingsItemsPaddings.Horizontal),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A switch row of the Reading tab (mockup 15 draws them as switches). */
@Composable
private fun SheetSwitchRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    SettingRow(
        title = label,
        control = SettingRowControl.Switch(checked),
        onClick = onToggle,
        style = readingRowStyle(),
        trailing = { Switch(checked = checked, onCheckedChange = null) },
    )
}

@Composable
private fun SheetSwitchRow(label: String, pref: Preference<Boolean>) {
    val checked by pref.collectAsState()
    SheetSwitchRow(label = label, checked = checked, onToggle = { pref.set(!checked) })
}

/** The sheet's list rows: flush with the headings, `bodyLarge` title, summary under it. */
@Composable
private fun readingRowStyle() = SettingRowDefaults.sheetStyle().copy(
    titleStyle = MaterialTheme.typography.bodyLarge,
    summaryStyle = MaterialTheme.typography.bodyMedium,
    summaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** Batch F (mockup 15): the first tap-zone choice reads "Predeterminadas", not "Original". */
@Composable
private fun tapZoneOptions(): List<Pair<Int, String>> = ReaderPreferences.TapZones.mapIndexed { index, res ->
    index to if (index == 0) stringResource(MKMR.strings.reader_sheet_tap_zones_default) else stringResource(res)
}

@Composable
private fun PagedRows(preferences: ReaderPreferences) {
    val navigationMode by preferences.navigationModePager().collectAsState()
    SheetChoiceRow(
        title = stringResource(MR.strings.pref_viewer_nav),
        options = tapZoneOptions(),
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

    SheetSwitchRow(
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
        SheetSwitchRow(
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
        options = tapZoneOptions(),
        selected = navigationMode,
        onSelect = preferences.navigationModeWebtoon()::set,
    )

    val numberFormat = remember { NumberFormat.getPercentInstance() }
    val sidePadding by preferences.webtoonSidePadding().collectAsState()
    SheetSliderRow(
        value = sidePadding,
        valueRange = ReaderPreferences.WEBTOON_PADDING_MIN..ReaderPreferences.WEBTOON_PADDING_MAX,
        label = stringResource(MR.strings.pref_webtoon_side_padding),
        valueString = numberFormat.format(sidePadding / 100f),
        onChange = preferences.webtoonSidePadding()::set,
    )

    SheetSwitchRow(
        label = stringResource(MR.strings.pref_crop_borders),
        pref = if (continuousVertical) {
            preferences.cropBordersContinuousVertical()
        } else {
            preferences.cropBordersWebtoon()
        },
    )

    SheetSwitchRow(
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
    // Batch G (mockup 17): trailing switches and the mockup's short labels; the upstream
    // ColorFilterPage stays as it is for the classic dialog.
    DisplayFilterRows(preferences)

    SheetSwitchRow(
        label = stringResource(MR.strings.pref_keep_screen_on),
        pref = preferences.keepScreenOn(),
    )
    SheetSwitchRow(
        label = stringResource(MR.strings.pref_show_page_number),
        pref = preferences.showPageNumber(),
    )
}

/** Batch G (mockup 17): "Brillo personalizado", "Filtro de color" with its sliders, grayscale, invert. */
@Composable
private fun DisplayFilterRows(preferences: ReaderPreferences) {
    val customBrightness by preferences.customBrightness().collectAsState()
    SheetSwitchRow(
        label = stringResource(MKMR.strings.reader_sheet_custom_brightness),
        pref = preferences.customBrightness(),
    )
    // Range [-75, 100]: below 0 a black veil, above 0 that brightness, 0 the system's.
    if (customBrightness) {
        val brightness by preferences.customBrightnessValue().collectAsState()
        SheetSliderRow(
            value = brightness,
            valueRange = -75..100,
            label = stringResource(MKMR.strings.reader_sheet_custom_brightness),
            onChange = { preferences.customBrightnessValue().set(it) },
        )
    }

    val colorFilter by preferences.colorFilter().collectAsState()
    SheetSwitchRow(
        label = stringResource(MKMR.strings.reader_sheet_color_filter),
        pref = preferences.colorFilter(),
    )
    if (colorFilter) {
        val value by preferences.colorFilterValue().collectAsState()
        val channels = listOf(
            Triple(MR.strings.color_filter_r_value, value.red, 16),
            Triple(MR.strings.color_filter_g_value, value.green, 8),
            Triple(MR.strings.color_filter_b_value, value.blue, 0),
            Triple(MR.strings.color_filter_a_value, value.alpha, 24),
        )
        channels.forEach { (label, current, shift) ->
            SheetSliderRow(
                value = current,
                valueRange = 0..255,
                label = stringResource(label),
                onChange = { new ->
                    preferences.colorFilterValue().getAndSet { withChannel(it, new, shift) }
                },
            )
        }
        val mode by preferences.colorFilterMode().collectAsState()
        SettingsChipRow(MR.strings.pref_color_filter_mode) {
            ReaderPreferences.ColorFilterMode.mapIndexed { index, it ->
                FilterChip(
                    selected = mode == index,
                    onClick = { preferences.colorFilterMode().set(index) },
                    label = { Text(stringResource(it.first)) },
                )
            }
        }
    }

    SheetSwitchRow(label = stringResource(MR.strings.pref_grayscale), pref = preferences.grayscale())
    SheetSwitchRow(label = stringResource(MR.strings.pref_inverted_colors), pref = preferences.invertedColors())
}

/**
 * Batch K (mockup 17): label and value on one line, the slider right under it, about 58 dp per
 * row (the settings slider with its value pill took 93 dp). One focus stop: the slider, named by
 * the label and read with the value. Its touch area is the full width and 48 dp tall (R4.8): it
 * overlaps the lower part of the label line, which takes no input, so the pitch stays 58 dp.
 */
@Composable
private fun SheetSliderRow(
    value: Int,
    valueRange: IntRange,
    label: String,
    onChange: (Int) -> Unit,
    valueString: String = value.toString(),
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(SHEET_SLIDER_ROW_HEIGHT)
            .padding(horizontal = SettingsItemsPaddings.Horizontal),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopStart)
                .padding(top = 2.dp)
                .clearAndSetSemantics {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(
                text = valueString,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // The 48 dp target, track centred in it, drawn over the label line's lower edge.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(SHEET_SLIDER_TARGET)
                .align(Alignment.BottomStart),
            contentAlignment = Alignment.Center,
        ) {
            Slider(
                value = value.toFloat(),
                onValueChange = { onChange(it.roundToInt()) },
                valueRange = valueRange.first.toFloat()..valueRange.last.toFloat(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SHEET_SLIDER_TARGET)
                    .semantics {
                        contentDescription = label
                        stateDescription = valueString
                    },
            )
        }
    }
}

/** The row's pitch in the mockup, and the slider's touch target inside it. */
private val SHEET_SLIDER_ROW_HEIGHT = 58.dp
private val SHEET_SLIDER_TARGET = 48.dp

/** [color] with its 8-bit channel at [shift] (16 red, 8 green, 0 blue, 24 alpha) set to [value]. */
internal fun withChannel(color: Int, value: Int, shift: Int): Int =
    ((value and CHANNEL_MASK) shl shift) or (color and (CHANNEL_MASK shl shift).inv())

private const val CHANNEL_MASK = 0xFF

// endregion

// region Enhance: ReaderSheetEnhanceTab.kt (F-02)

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
        // F-17: flush with the headings, a chevron says it opens the list (mockup 15)
        style = readingRowStyle(),
        trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null) },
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
