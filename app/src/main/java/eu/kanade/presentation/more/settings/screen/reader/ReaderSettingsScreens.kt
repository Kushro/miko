package eu.kanade.presentation.more.settings.screen.reader

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.Cached
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.ImportContacts
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.rememberSheetSide
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.screen.SettingsReaderScreen
import eu.kanade.presentation.more.settings.screen.UpscalingHubScreen
import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsPartition.Section
import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsPartition.Slot
import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsPartition.SourceGroup
import eu.kanade.presentation.more.settings.screen.upscaleSettingsSummary
import eu.kanade.presentation.more.settings.widget.ListPreferenceWidget
import eu.kanade.presentation.more.settings.widget.SettingsHubRow
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** An inherited row, as `Preference.PreferenceGroup` stores them. */
internal typealias ReaderSettingsItem = Preference.PreferenceItem<out Any, out Any>

/** Title of each page; stable, so the settings search (R3.4) can index pages by it. */
val ReaderSettingsPage.titleRes: StringResource
    get() = when (this) {
        // Batch F (mockup 18): "Lector"; upstream's Spanish says "Visor"
        ReaderSettingsPage.COVER -> MKMR.strings.settings_reader_title
        ReaderSettingsPage.MODE -> MKMR.strings.reader_settings_page_mode
        ReaderSettingsPage.PAGED -> MKMR.strings.reader_settings_page_paged
        ReaderSettingsPage.WEBTOON -> MKMR.strings.reader_settings_page_webtoon
        ReaderSettingsPage.CONTROLS -> MKMR.strings.reader_settings_page_controls
        ReaderSettingsPage.DISPLAY -> MKMR.strings.reader_settings_page_display
        ReaderSettingsPage.LOADING -> MKMR.strings.reader_settings_page_loading
        ReaderSettingsPage.OTHERS -> MKMR.strings.reader_settings_page_others
    }

// MIKO --> F-26 (mockup 18): the cover's icon and line for each page.
val ReaderSettingsPage.icon: ImageVector
    get() = when (this) {
        ReaderSettingsPage.COVER -> Icons.AutoMirrored.Outlined.MenuBook
        ReaderSettingsPage.MODE -> Icons.Outlined.ScreenRotation
        ReaderSettingsPage.PAGED -> Icons.Outlined.AutoStories
        ReaderSettingsPage.WEBTOON -> Icons.Outlined.ViewDay
        ReaderSettingsPage.CONTROLS -> Icons.Outlined.TouchApp
        ReaderSettingsPage.DISPLAY -> Icons.Outlined.Brightness6
        ReaderSettingsPage.LOADING -> Icons.Outlined.Cached
        ReaderSettingsPage.OTHERS -> Icons.Outlined.Tune
    }

/** What the page holds, as the mockup says it; null shows the page's first row titles instead. */
val ReaderSettingsPage.summaryRes: StringResource?
    get() = when (this) {
        ReaderSettingsPage.MODE -> MKMR.strings.reader_settings_page_mode_summary
        ReaderSettingsPage.PAGED -> MKMR.strings.reader_settings_page_paged_summary
        ReaderSettingsPage.WEBTOON -> MKMR.strings.reader_settings_page_webtoon_summary
        ReaderSettingsPage.CONTROLS -> MKMR.strings.reader_settings_page_controls_summary
        ReaderSettingsPage.DISPLAY -> MKMR.strings.reader_settings_page_display_summary
        ReaderSettingsPage.LOADING -> MKMR.strings.reader_settings_page_loading_summary
        ReaderSettingsPage.COVER, ReaderSettingsPage.OTHERS -> null
    }
// MIKO <--

/** Every reader settings screen, cover first; the list R3.4 adds to the search index. */
val readerSettingsSearchScreens: List<SearchableSettings>
    get() = listOf(ReaderSettingsCoverScreen) +
        (ReaderSettingsPage.SUBPAGES + ReaderSettingsPage.OTHERS).map(::ReaderSettingsSubpageScreen)

/** The inherited reader screen, split into pages. */
@Composable
private fun readerSettingsPages(): Map<ReaderSettingsPage, List<Section<ReaderSettingsItem>>> {
    val inherited = SettingsReaderScreen.getPreferences()
    val groups = inherited.map { preference ->
        when (preference) {
            is Preference.PreferenceGroup -> SourceGroup(
                title = preference.title,
                slots = preference.preferenceItems.map {
                    val key = it.preferenceKey()
                    Slot<ReaderSettingsItem>(it.withMikoLabels(key), key)
                },
            )
            is Preference.PreferenceItem<*, *> -> {
                @Suppress("UNCHECKED_CAST")
                val item = preference as ReaderSettingsItem
                val key = item.preferenceKey()
                SourceGroup(title = null, slots = listOf(Slot(item.withMikoLabels(key), key)))
            }
        }
    }
    return ReaderSettingsPartition.partition(groups)
}

/** Miko labels for an inherited row whose title or summary has no Spanish upstream. */
internal data class ReaderRowLabels(val title: StringResource, val subtitle: StringResource? = null)

/**
 * Inherited rows whose KMR/SYMR strings exist only in English (the phone test of phase 3 saw them
 * in English on a Spanish phone), by preference key. `SettingsReaderScreen` stays untouched: the
 * subpages swap the labels when they flatten it.
 */
internal val readerRowLabelOverrides: Map<String, ReaderRowLabels> = mapOf(
    "reader_navigation_smaller_tap_zone" to ReaderRowLabels(MKMR.strings.reader_pref_smaller_tap_zones),
    "pref_force_horz_seekbar" to ReaderRowLabels(
        MKMR.strings.reader_pref_force_horizontal_seekbar,
        MKMR.strings.reader_pref_force_horizontal_seekbar_summary,
    ),
    "pref_show_vert_seekbar_landscape" to ReaderRowLabels(
        MKMR.strings.reader_pref_vertical_seekbar_landscape,
        MKMR.strings.reader_pref_vertical_seekbar_landscape_summary,
    ),
    "pref_left_handed_vertical_seekbar" to ReaderRowLabels(
        MKMR.strings.reader_pref_left_handed_seekbar,
        MKMR.strings.reader_pref_left_handed_seekbar_summary,
    ),
    KEY_LANDSCAPE_ZOOM_TYPE to ReaderRowLabels(MKMR.strings.reader_pref_wide_images_zoom),
    "pref_webtoon_scale_type_key" to ReaderRowLabels(MKMR.strings.reader_pref_webtoon_smart_scale),
    "pref_webtoon_smart_scale_long_strip_gap" to ReaderRowLabels(MKMR.strings.reader_pref_webtoon_smart_scale_gaps),
)

private const val KEY_LANDSCAPE_ZOOM_TYPE = "landscape_zoom_type"

/** The row with its Miko labels when [readerRowLabelOverrides] has its key; otherwise unchanged. */
@Composable
private fun ReaderSettingsItem.withMikoLabels(key: String?): ReaderSettingsItem {
    val labels = key?.let(readerRowLabelOverrides::get) ?: return this
    val title = stringResource(labels.title)
    val subtitle = labels.subtitle?.let { stringResource(it) }
    return when (this) {
        is Preference.PreferenceItem.SwitchPreference -> copy(title = title, subtitle = subtitle ?: this.subtitle)
        is Preference.PreferenceItem.ListPreference<*> -> if (key == KEY_LANDSCAPE_ZOOM_TYPE) {
            // Its "Double zoom" entry (KMR.scale_type_double) has no Spanish either.
            @Suppress("UNCHECKED_CAST")
            val list = this as Preference.PreferenceItem.ListPreference<ReaderPreferences.LandscapeZoomScaleType>
            val double = stringResource(MKMR.strings.reader_pref_zoom_double)
            list.copy(
                title = title,
                entries = list.entries.mapValues { (type, label) ->
                    if (type == ReaderPreferences.LandscapeZoomScaleType.DOUBLE) double else label
                }.toImmutableMap(),
            )
        } else {
            @Suppress("UNCHECKED_CAST")
            (this as Preference.PreferenceItem.ListPreference<Any>).copy(title = title)
        }
        else -> this
    }
}

/** The stored key of an item that has one; sliders, text rows and custom rows have none. */
private fun Preference.PreferenceItem<*, *>.preferenceKey(): String? = when (this) {
    is Preference.PreferenceItem.SwitchPreference -> preference.key()
    is Preference.PreferenceItem.ListPreference<*> -> preference.key()
    is Preference.PreferenceItem.MultiSelectListPreference -> preference.key()
    is Preference.PreferenceItem.EditTextPreference -> preference.key()
    else -> null
}

private fun List<Section<ReaderSettingsItem>>.toPreferences(): List<Preference> = flatMap { section ->
    if (section.title != null) {
        listOf(Preference.PreferenceGroup(title = section.title, preferenceItems = section.items.toImmutableList()))
    } else {
        section.items
    }
}

/**
 * Settings › Reader: "Default reading mode" as a direct row, one row per subpage with a preview of
 * what it holds, "Other settings" when an upstream row has no page yet, and a link to "Image
 * enhancement" (its home is the Settings root since R2.6; the link keeps it one tap from here).
 */
object ReaderSettingsCoverScreen : SearchableSettings {
    private fun readResolve(): Any = ReaderSettingsCoverScreen

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MKMR.strings.settings_reader_title

    @Composable
    override fun getPreferences(): List<Preference> {
        val navigator = LocalNavigator.currentOrThrow
        val pages = readerSettingsPages()
        // MIKO --> F-26 (mockup 18): icons, a fixed line saying what each page holds, and dividers
        // around the subpages.
        // Batch F (mockup 18): the default-mode row reads "Default reading mode" over its value
        val defaultModeTitle = stringResource(MKMR.strings.reader_settings_default_mode)
        val direct = pages[ReaderSettingsPage.COVER].orEmpty().flatMap { it.items }
            .map { it.withCoverIcon(defaultModeTitle) }

        val subpageRows = ReaderSettingsPage.SUBPAGES.map { page ->
            coverRow(
                title = stringResource(page.titleRes),
                subtitle = page.summaryRes?.let { stringResource(it) }
                    ?: previewOf(pages[page].orEmpty()),
                icon = page.icon,
                onClick = { navigator.push(ReaderSettingsSubpageScreen(page)) },
            )
        }
        val others = pages[ReaderSettingsPage.OTHERS].orEmpty()
        val othersRow = if (others.isNotEmpty()) {
            listOf(
                coverRow(
                    title = stringResource(ReaderSettingsPage.OTHERS.titleRes),
                    subtitle = previewOf(others),
                    icon = ReaderSettingsPage.OTHERS.icon,
                    onClick = { navigator.push(ReaderSettingsSubpageScreen(ReaderSettingsPage.OTHERS)) },
                ),
            )
        } else {
            emptyList()
        }

        return direct + coverDivider() + subpageRows + othersRow + coverDivider() + listOf(
            coverRow(
                title = stringResource(MKMR.strings.upscaling_hub_title),
                subtitle = upscaleSettingsSummary(),
                icon = Icons.Outlined.Image,
                onClick = { navigator.push(UpscalingHubScreen()) },
            ),
        )
        // MIKO <--
    }

    /** "Tap zones, Scale type, Crop borders…": the first rows of the page, so it says what is inside. */
    private fun previewOf(sections: List<Section<ReaderSettingsItem>>): String {
        val titles = sections.flatMap { it.items }.map { it.title }.filter { it.isNotBlank() }
        val shown = titles.distinct().take(PREVIEW_ROWS)
        return shown.joinToString(", ") + if (titles.size > shown.size) "…" else ""
    }

    // MIKO --> F-26: the cover's rows draw an icon and a chevron, which TextPreference can't.
    // The title stays on the CustomPreference, so the settings search still finds the row.
    private fun coverRow(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) =
        Preference.PreferenceItem.CustomPreference(title = title) {
            // Batch K (mockup 18): the hub row, 14 sp summary and about 66 dp
            SettingsHubRow(
                title = title,
                subtitle = subtitle,
                icon = icon,
                trailing = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onClick = onClick,
            )
        }

    /** A full-width divider; an empty title keeps it out of the settings search. */
    private fun coverDivider() = listOf(
        Preference.PreferenceItem.CustomPreference(title = "") {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        },
    )

    /**
     * "Default reading mode" with the book icon of mockup 18 and, batch F, its title (upstream's
     * Spanish reads "Sentido de lectura normal"); other direct rows stay as they are.
     */
    private fun ReaderSettingsItem.withCoverIcon(defaultModeTitle: String): ReaderSettingsItem = when (this) {
        is Preference.PreferenceItem.ListPreference<*> -> {
            @Suppress("UNCHECKED_CAST")
            val item = (this as Preference.PreferenceItem.ListPreference<Any>).copy(
                // Batch N (mockup 18): an outlined book; Outlined.MenuBook draws a solid page
                icon = Icons.Outlined.ImportContacts,
                title = defaultModeTitle,
            )
            // Batch L (mockup 18): drawn as a hub row like the subpage rows (neutral icon, 14 sp
            // summary); the title stays on the CustomPreference for the settings search
            Preference.PreferenceItem.CustomPreference(title = defaultModeTitle) {
                val scope = rememberCoroutineScope()
                val value by item.preference.collectAsState()
                ListPreferenceWidget(
                    value = value,
                    title = item.title,
                    subtitle = item.subtitleProvider(value, item.entries),
                    icon = item.icon,
                    entries = item.entries,
                    onValueChange = { newValue ->
                        scope.launch { if (item.onValueChanged(newValue)) item.preference.set(newValue) }
                    },
                    hubRow = true,
                )
            }
        }
        else -> this
    }
    // MIKO <--

    private const val PREVIEW_ROWS = 3
}

/** One subpage of Settings › Reader: its share of the inherited rows plus the sheet-only rows. */
data class ReaderSettingsSubpageScreen(val page: ReaderSettingsPage) : SearchableSettings {

    override val key: ScreenKey = "reader_settings_${page.name}"

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = page.titleRes

    @Composable
    override fun getPreferences(): List<Preference> {
        val pages = readerSettingsPages()
        val inherited = pages[page].orEmpty().toPreferences()
        return inherited + extraPreferences()
    }

    /** Rows that used to live only in the reader sheet (proposal §2.5.1, "where each control goes"). */
    @Composable
    private fun extraPreferences(): List<Preference> {
        val readerPreferences = remember { Injekt.get<ReaderPreferences>() }
        val navigator = LocalNavigator.currentOrThrow
        return when (page) {
            ReaderSettingsPage.WEBTOON -> listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.smoothAutoScroll(),
                    title = stringResource(SYMR.strings.pref_smooth_scroll),
                ),
            )
            ReaderSettingsPage.DISPLAY -> listOf(
                Preference.PreferenceGroup(
                    title = stringResource(MKMR.strings.reader_settings_page_bar),
                    preferenceItems = persistentListOf(
                        Preference.PreferenceItem.SwitchPreference(
                            preference = readerPreferences.showDownloadNotch(),
                            title = stringResource(MKMR.strings.pref_show_download_notch),
                        ),
                        Preference.PreferenceItem.TextPreference(
                            title = stringResource(MKMR.strings.reader_settings_enhancement_strip),
                            subtitle = stringResource(MKMR.strings.reader_settings_enhancement_strip_summary),
                            onClick = { navigator.push(UpscalingHubScreen()) },
                        ),
                    ),
                ),
                // MIKO --> side sheets: chapter comments pinned beside the page (only when sheets
                // open on a side; at the bottom they stay the regular sheet, and the row says so)
                dockedCommentsGroup(readerPreferences),
                // MIKO <--
            )
            else -> emptyList()
        }
    }

    // MIKO --> side sheets
    @Composable
    private fun dockedCommentsGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        val available = rememberSheetSide().isSide
        return Preference.PreferenceGroup(
            title = stringResource(MKMR.strings.comments),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.dockedComments(),
                    title = stringResource(MKMR.strings.pref_reader_comments_docked),
                    subtitle = stringResource(
                        if (available) {
                            MKMR.strings.pref_reader_comments_docked_summary
                        } else {
                            MKMR.strings.pref_reader_comments_docked_unavailable
                        },
                    ),
                    enabled = available,
                ),
            ),
        )
    }
    // MIKO <--
}
