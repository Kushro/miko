package eu.kanade.presentation.more.settings.screen.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.screen.SettingsReaderScreen
import eu.kanade.presentation.more.settings.screen.UpscalingHubScreen
import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsPartition.Section
import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsPartition.Slot
import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsPartition.SourceGroup
import eu.kanade.presentation.more.settings.screen.upscaleSettingsSummary
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** An inherited row, as `Preference.PreferenceGroup` stores them. */
internal typealias ReaderSettingsItem = Preference.PreferenceItem<out Any, out Any>

/** Title of each page; stable, so the settings search (R3.4) can index pages by it. */
val ReaderSettingsPage.titleRes: StringResource
    get() = when (this) {
        ReaderSettingsPage.COVER -> MR.strings.pref_category_reader
        ReaderSettingsPage.MODE -> MKMR.strings.reader_settings_page_mode
        ReaderSettingsPage.PAGED -> MKMR.strings.reader_settings_page_paged
        ReaderSettingsPage.WEBTOON -> MKMR.strings.reader_settings_page_webtoon
        ReaderSettingsPage.CONTROLS -> MKMR.strings.reader_settings_page_controls
        ReaderSettingsPage.DISPLAY -> MKMR.strings.reader_settings_page_display
        ReaderSettingsPage.LOADING -> MKMR.strings.reader_settings_page_loading
        ReaderSettingsPage.OTHERS -> MKMR.strings.reader_settings_page_others
    }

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
    override fun getTitleRes() = MR.strings.pref_category_reader

    @Composable
    override fun getPreferences(): List<Preference> {
        val navigator = LocalNavigator.currentOrThrow
        val pages = readerSettingsPages()
        val direct = pages[ReaderSettingsPage.COVER].orEmpty().flatMap { it.items }

        val subpageRows = ReaderSettingsPage.SUBPAGES.map { page ->
            Preference.PreferenceItem.TextPreference(
                title = stringResource(page.titleRes),
                subtitle = previewOf(pages[page].orEmpty(), extraTitles = extraTitles(page)),
                onClick = { navigator.push(ReaderSettingsSubpageScreen(page)) },
            )
        }
        val others = pages[ReaderSettingsPage.OTHERS].orEmpty()
        val othersRow = if (others.isNotEmpty()) {
            listOf(
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(ReaderSettingsPage.OTHERS.titleRes),
                    subtitle = previewOf(others, extraTitles = emptyList()),
                    onClick = { navigator.push(ReaderSettingsSubpageScreen(ReaderSettingsPage.OTHERS)) },
                ),
            )
        } else {
            emptyList()
        }

        return direct + subpageRows + othersRow + listOf(
            Preference.PreferenceItem.TextPreference(
                title = stringResource(MKMR.strings.upscaling_hub_title),
                subtitle = upscaleSettingsSummary(),
                onClick = { navigator.push(UpscalingHubScreen()) },
            ),
        )
    }

    /** "Tap zones, Scale type, Crop borders…": the first rows of the page, so it says what is inside. */
    private fun previewOf(sections: List<Section<ReaderSettingsItem>>, extraTitles: List<String>): String {
        val titles = sections.flatMap { it.items }.map { it.title }.filter { it.isNotBlank() } + extraTitles
        val shown = titles.distinct().take(PREVIEW_ROWS)
        return shown.joinToString(", ") + if (titles.size > shown.size) "…" else ""
    }

    @Composable
    private fun extraTitles(page: ReaderSettingsPage): List<String> = when (page) {
        ReaderSettingsPage.WEBTOON -> listOf(stringResource(SYMR.strings.pref_smooth_scroll))
        ReaderSettingsPage.DISPLAY -> listOf(stringResource(MKMR.strings.pref_show_download_notch))
        else -> emptyList()
    }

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
            )
            else -> emptyList()
        }
    }
}
