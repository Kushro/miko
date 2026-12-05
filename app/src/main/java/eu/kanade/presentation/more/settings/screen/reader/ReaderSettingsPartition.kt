package eu.kanade.presentation.more.settings.screen.reader

/**
 * Settings › Reader is split into a cover and six subpages (proposal §2.5.3) without moving a
 * single inherited row: `SettingsReaderScreen.getPreferences()` is flattened and every item is
 * assigned to a page by its preference key with this table.
 *
 * - Items without a key (sliders, plain text rows) take the page of the nearest keyed item of
 *   their own group (the one before them, else the one after).
 * - Anything the table does not know lands in [ReaderSettingsPage.OTHERS], so a row that upstream
 *   adds in a merge shows up there by itself instead of disappearing.
 *
 * Pure: no Compose, no Android, so the whole assignment is unit-tested.
 */
enum class ReaderSettingsPage {
    /** Rows drawn directly on the cover ("Default reading mode"). */
    COVER,
    MODE,
    PAGED,
    WEBTOON,
    CONTROLS,
    DISPLAY,
    LOADING,

    /** The catch-all; its entry on the cover appears only when it has rows. */
    OTHERS,
    ;

    companion object {
        /** The six subpages, in the order the cover lists them. */
        val SUBPAGES = listOf(MODE, PAGED, WEBTOON, CONTROLS, DISPLAY, LOADING)
    }
}

object ReaderSettingsPartition {

    /** Preference key → page. Keys are the stored keys, so they never change (backups). */
    val pageOfKey: Map<String, ReaderSettingsPage> = buildMap {
        fun assign(page: ReaderSettingsPage, vararg keys: String) = keys.forEach { put(it, page) }

        assign(ReaderSettingsPage.COVER, "pref_default_reading_mode_key")
        assign(
            ReaderSettingsPage.MODE,
            "pref_double_tap_anim_speed",
            "pref_show_reading_mode",
            "reader_navigation_overlay_on_start",
            "pref_default_orientation_type_key",
            "skip_read",
            "skip_filtered",
            "skip_dupe",
            "always_show_chapter_transition",
            "eh_use_auto_webtoon",
            "eh_preserve_reading_position",
        )
        assign(
            ReaderSettingsPage.PAGED,
            "reader_navigation_mode_pager",
            "reader_tapping_inverted",
            "pref_image_scale_type_key",
            "pref_zoom_start_key",
            "crop_borders",
            "pref_enable_transitions_pager_key",
            "landscape_zoom",
            "landscape_zoom_type",
            "paged_disable_zoom_in",
            "pref_enable_double_tap_zoom_paged",
            "navigate_pan",
            "pref_dual_page_split",
            "pref_dual_page_invert",
            "pref_dual_page_rotate",
            "pref_dual_page_rotate_invert",
            "page_layout",
            "invert_double_pages",
            "center_margin_type",
        )
        assign(
            ReaderSettingsPage.WEBTOON,
            "reader_navigation_mode_webtoon",
            "reader_tapping_inverted_webtoon",
            "pref_webtoon_scale_type_key",
            "pref_webtoon_smart_scale_long_strip_gap",
            "webtoon_side_padding",
            "reader_hide_threshold",
            "crop_borders_webtoon",
            "pref_dual_page_split_webtoon",
            "pref_dual_page_invert_webtoon",
            "pref_dual_page_rotate_webtoon",
            "pref_dual_page_rotate_invert_webtoon",
            "pref_enable_double_tap_zoom_webtoon",
            "pref_enable_pinch_to_zoom_webtoon",
            "webtoon_disable_zoom_out",
            "pref_enable_transitions_webtoon_key",
            "continuous_vertical_tapping_by_page",
            "crop_borders_continues_vertical",
            KEY_SMOOTH_AUTO_SCROLL,
        )
        assign(
            ReaderSettingsPage.CONTROLS,
            "reader_navigation_smaller_tap_zone",
            "pref_force_horz_seekbar",
            "pref_show_vert_seekbar_landscape",
            "pref_left_handed_vertical_seekbar",
            "reader_volume_keys",
            "reader_volume_keys_inverted",
            "reader_long_tap",
            "create_folder_per_manga",
            "reader_bottom_buttons",
        )
        assign(
            ReaderSettingsPage.DISPLAY,
            "pref_reader_theme_key",
            "fullscreen",
            "cutout_short",
            "pref_keep_screen_on_key",
            "pref_show_page_number_key",
            "pref_reader_flash",
            "pref_reader_flash_duration",
            "pref_reader_flash_interval",
            "pref_reader_flash_mode",
            KEY_DOWNLOAD_NOTCH,
            // MIKO --> side sheets
            KEY_DOCKED_COMMENTS,
            // MIKO <--
        )
        assign(
            ReaderSettingsPage.LOADING,
            "eh_preload_size",
            "eh_reader_threads",
            "eh_cache_size",
            "eh_aggressive_page_loading",
            "eh_reader_instant_retry",
            "archive_reader_mode",
        )
    }

    /**
     * Rows that existed only in the reader sheet and that the subpages add themselves (they are not
     * in `SettingsReaderScreen`); listed so the search index (R3.4) can find them.
     */
    const val KEY_SMOOTH_AUTO_SCROLL = "smooth_auto_scroll"
    const val KEY_DOWNLOAD_NOTCH = "pref_reader_download_notch"

    // MIKO --> side sheets: "Comments pinned beside the page" (ReaderPreferences.dockedComments)
    const val KEY_DOCKED_COMMENTS = "pref_reader_comments_docked"
    // MIKO <--

    /** The stable key list of a page, for the settings search index (R3.4). */
    fun keysOf(page: ReaderSettingsPage): List<String> = pageOfKey.filterValues { it == page }.keys.toList()

    /** One item of the inherited screen, with its preference key when it has one. */
    data class Slot<T>(val item: T, val key: String?)

    /** One inherited group (or a loose top-level item, [title] null), in screen order. */
    data class SourceGroup<T>(val title: String?, val slots: List<Slot<T>>)

    /** What a page draws: a run of items under the inherited group title, or untitled. */
    data class Section<T>(val title: String?, val items: List<T>)

    /** Page of one keyed item; null for a keyless one (decided by its neighbours). */
    fun pageFor(key: String?): ReaderSettingsPage? = key?.let { pageOfKey[it] ?: ReaderSettingsPage.OTHERS }

    /**
     * Assigns every slot to exactly one page, keeping the inherited order. A section keeps its
     * group's title only on the page that holds more than half of that group, so a group whose rows
     * are spread over several pages (SY's "Fork settings") never repeats its header everywhere;
     * its rows join the page's list untitled.
     */
    fun <T> partition(groups: List<SourceGroup<T>>): Map<ReaderSettingsPage, List<Section<T>>> {
        val result = linkedMapOf<ReaderSettingsPage, MutableList<Section<T>>>()
        groups.forEach { group ->
            val pages = resolvePages(group.slots)
            val counts = pages.groupingBy { it }.eachCount()
            val home = counts.entries.firstOrNull { it.value * 2 > pages.size }?.key
            // Consecutive runs per page, so the inherited order inside a page is kept.
            var runPage: ReaderSettingsPage? = null
            var run = mutableListOf<T>()
            fun flush() {
                val page = runPage ?: return
                val title = group.title.takeIf { page == home }
                result.getOrPut(page) { mutableListOf() }.add(Section(title, run))
                run = mutableListOf()
            }
            group.slots.forEachIndexed { index, slot ->
                val page = pages[index]
                if (page != runPage) {
                    flush()
                    runPage = page
                }
                run.add(slot.item)
            }
            flush()
        }
        return result
    }

    /** Each slot's page: its key's, else the previous keyed sibling's, else the next one's. */
    internal fun <T> resolvePages(slots: List<Slot<T>>): List<ReaderSettingsPage> {
        val own = slots.map { pageFor(it.key) }
        return own.mapIndexed { index, page ->
            page
                ?: own.subList(0, index).lastOrNull { it != null }
                ?: own.subList(index + 1, own.size).firstOrNull { it != null }
                ?: ReaderSettingsPage.OTHERS
        }
    }
}
