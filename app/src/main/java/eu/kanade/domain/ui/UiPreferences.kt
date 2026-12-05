package eu.kanade.domain.ui

import androidx.compose.material3.FabPosition
import com.materialkolor.PaletteStyle
import eu.kanade.domain.selection.DEFAULT_ADD_BUTTON_STYLE
import eu.kanade.domain.ui.model.DEFAULT_APP_THEME
import eu.kanade.domain.ui.model.DEFAULT_NAV_PRESET
import eu.kanade.domain.ui.model.NavPreset
import eu.kanade.domain.ui.model.TabletUiMode
import eu.kanade.domain.ui.model.ThemeMode
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import tachiyomi.presentation.core.components.DEFAULT_CHOICE_STYLE
import tachiyomi.presentation.core.components.DEFAULT_SHEET_PLACEMENT
import tachiyomi.presentation.core.components.DEFAULT_SHEET_SIDE_ALIGNMENT
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

class UiPreferences(
    private val preferenceStore: PreferenceStore,
) {

    fun themeMode() = preferenceStore.getEnum("pref_theme_mode_key", ThemeMode.SYSTEM)

    fun appTheme() = preferenceStore.getEnum(
        "pref_app_theme",
        // MIKO --> R4.1: new installs start in "Original"; App start pins MONET on upgrades.
        DEFAULT_APP_THEME,
        // MIKO <--
    )

    fun themeDarkAmoled() = preferenceStore.getBoolean("pref_theme_dark_amoled_key", false)

    // KMK -->
    fun colorTheme() = preferenceStore.getInt("pref_color_theme", 0xFFDF0090.toInt())

    fun customThemeStyle() = preferenceStore.getEnum("pref_custom_theme_style_key", PaletteStyle.Fidelity)

    fun themeCoverBased() = preferenceStore.getBoolean("pref_theme_cover_based_key", true)

    fun themeCoverBasedStyle() = preferenceStore.getEnum("pref_theme_cover_based_style_key", PaletteStyle.Vibrant)

    fun preloadLibraryColor() = preferenceStore.getBoolean("pref_preload_library_color_key", true)
    // KMK <--

    fun relativeTime() = preferenceStore.getBoolean("relative_time_v2", true)

    fun dateFormat() = preferenceStore.getString("app_date_format", "")

    fun tabletUiMode() = preferenceStore.getEnum("tablet_ui_mode", TabletUiMode.AUTOMATIC)

    fun imagesInDescription() = preferenceStore.getBoolean("pref_render_images_description", true)

    // SY -->

    fun expandFilters() = preferenceStore.getBoolean("eh_expand_filters", false)

    fun hideFeedTab() = preferenceStore.getBoolean("hide_latest_tab", false)

    fun feedTabInFront() = preferenceStore.getBoolean("latest_tab_position", false)

    // KMK -->
    fun expandRelatedMangas() = preferenceStore.getBoolean("expand_related_mangas", true)

    fun relatedMangasInOverflow() = preferenceStore.getBoolean("related_mangas_in_overflow", false)

    fun showHomeOnRelatedMangas() = preferenceStore.getBoolean("show_home_on_related_mangas", true)

    fun readButtonPosition() = preferenceStore.getString("reading_button_position", FabPosition.End.toString())

    fun usePanoramaCoverFlow() = preferenceStore.getBoolean("use_panorama_cover_flow", false)

    fun usePanoramaCoverAlways() = preferenceStore.getBoolean("use_panorama_cover_grid", true)

    fun usePanoramaCoverMangaInfo() = preferenceStore.getBoolean("use_panorama_cover_manga_info", false)

    fun topAlignCover() = preferenceStore.getBoolean("top_align_cover", false)
    // KMK <--

    fun recommendsInOverflow() = preferenceStore.getBoolean("recommends_in_overflow", false)

    fun mergeInOverflow() = preferenceStore.getBoolean("merge_in_overflow", true)

    fun previewsRowCount() = preferenceStore.getInt("pref_previews_row_count", 4)

    fun useNewSourceNavigation() = preferenceStore.getBoolean("use_new_source_navigation", true)

    fun bottomBarLabels() = preferenceStore.getBoolean("pref_show_bottom_bar_labels", true)

    fun showNavUpdates() = preferenceStore.getBoolean("pref_show_updates_button", true)

    fun showNavHistory() = preferenceStore.getBoolean("pref_show_history_button", true)

    // SY <--

    // MIKO -->
    /**
     * Layout of the bottom navigation bar / rail; only [NavPreset.CUSTOM] honours the SY switches.
     * R0.13: the default only reaches fresh installs, upgrades are pinned to the old one.
     */
    fun bottomNavPreset() = preferenceStore.getEnum("pref_bottom_nav_preset", DEFAULT_NAV_PRESET)

    /**
     * C18: whether the Miko mascot (the chibi stickers) is drawn on the Favorites screens — the
     * page-preview corner and the empty states. Off, the bookmark-note bubble is still shown.
     */
    fun showMikoChibis() = preferenceStore.getBoolean("pref_show_miko_chibis", true)

    /**
     * Annex Request 1: how the catalog's "Add" button names its destination. Fresh installs get
     * 1e (split button); `AddButtonStyleLegacyMigration` pins CLASSIC on upgrades.
     */
    fun addButtonStyle() = preferenceStore.getEnum("pref_add_button_style", DEFAULT_ADD_BUTTON_STYLE)

    /**
     * Selectable cards: how single-choice lists draw their options. Everyone who never chose gets
     * cards, upgrades included; CLASSIC (the radio rows) stays available as an option.
     */
    fun choiceStyle() = preferenceStore.getEnum("pref_choice_style", DEFAULT_CHOICE_STYLE)

    /**
     * Side sheets: where menus and panels open (Automatic / Bottom / Left / Right). Automatic is
     * the default for everyone, upgrades included; `resolveSheetSide` turns it into an edge.
     */
    fun sheetPlacement() = preferenceStore.getEnum("pref_sheet_placement", DEFAULT_SHEET_PLACEMENT)

    /** Side sheets: vertical alignment of short (Wrap) side sheets: centre, top or bottom. */
    fun sheetSideAlignment() = preferenceStore.getEnum("pref_sheet_side_alignment", DEFAULT_SHEET_SIDE_ALIGNMENT)
    // MIKO <--

    companion object {
        fun dateFormat(format: String): DateTimeFormatter = when (format) {
            "" -> DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)
            else -> DateTimeFormatter.ofPattern(format, Locale.getDefault())
        }
    }
}
