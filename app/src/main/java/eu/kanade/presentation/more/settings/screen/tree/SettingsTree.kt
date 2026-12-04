package eu.kanade.presentation.more.settings.screen.tree

/**
 * MIKO — R3.3, the Settings root goes from 13 entries (14 with "Image enhancement") to 11
 * (proposal §3.11). Nothing is moved in the inherited screens: each new entry is a Miko screen
 * that concatenates the rows of the inherited ones, and the few rows that change home are routed
 * here by their stored preference key (or, for rows without one, by a title id the screens layer
 * resolves). Pure: no Compose, no Android, so the whole table is unit-tested.
 *
 * - A row upstream adds to an inherited screen stays in that screen's home ([homeOf]), so it shows
 *   up by itself after a merge.
 * - A keyless row (info text, custom widget) follows the rows of its own group when they all agree
 *   on a page; otherwise it stays home.
 */
enum class SettingsRoot {
    APPEARANCE,
    LIBRARY,
    READER,
    ENHANCEMENT,
    DOWNLOADS,
    BROWSE,
    TRACKING,
    DATA,
    SECURITY,
    ADVANCED,
    ABOUT,
}

/** Where a row is drawn. Pages of [SettingsRoot.BROWSE] are reached from its cover. */
enum class SettingsPage(val root: SettingsRoot) {
    APPEARANCE(SettingsRoot.APPEARANCE),
    LIBRARY(SettingsRoot.LIBRARY),
    READER(SettingsRoot.READER),
    ENHANCEMENT(SettingsRoot.ENHANCEMENT),
    DOWNLOADS(SettingsRoot.DOWNLOADS),
    BROWSE_SOURCES(SettingsRoot.BROWSE),
    BROWSE_ENHANCEMENTS(SettingsRoot.BROWSE),
    BROWSE_SUGGESTIONS(SettingsRoot.BROWSE),
    BROWSE_ADULT(SettingsRoot.BROWSE),
    BROWSE_ACCOUNTS(SettingsRoot.BROWSE),
    TRACKING(SettingsRoot.TRACKING),
    DATA(SettingsRoot.DATA),
    SECURITY(SettingsRoot.SECURITY),
    ADVANCED(SettingsRoot.ADVANCED),
    ABOUT(SettingsRoot.ABOUT),
    ;

    companion object {
        /** The subpages of "Explore and sources", in the order its cover lists them. */
        val BROWSE_SUBPAGES = listOf(
            BROWSE_SOURCES,
            BROWSE_ENHANCEMENTS,
            BROWSE_SUGGESTIONS,
            BROWSE_ADULT,
            BROWSE_ACCOUNTS,
        )
    }
}

/** Every screen that was a root entry of Settings before R3.3. */
enum class LegacySettingsEntry {
    APPEARANCE,
    LIBRARY,
    READER,
    ENHANCEMENT,
    DOWNLOADS,
    TRACKING,
    CONNECTIONS,
    BROWSE,
    DATA,
    SECURITY,
    EH,
    MANGADEX,
    KEIYOUSHI,
    EMBEDDED_PROVIDERS,
    ADVANCED,
    ABOUT,
}

/** How an inherited screen lives in the new tree. */
enum class Placement {
    /** The new root row opens the inherited (or earlier Miko) screen itself, unchanged. */
    OWN_SCREEN,

    /** Its rows are drawn inside a Miko page, next to the rows of other screens. */
    MERGED,

    /** A row on a Miko page opens it (E-Hentai, MangaDex: long screens of their own). */
    LINKED,
}

data class SettingsHome(val page: SettingsPage, val placement: Placement)

object SettingsTree {

    /** The eleven root entries, in the order Settings lists them. */
    val ROOTS: List<SettingsRoot> = SettingsRoot.entries

    /** Each former root entry → its one new home. */
    val homeOf: Map<LegacySettingsEntry, SettingsHome> = mapOf(
        LegacySettingsEntry.APPEARANCE to SettingsHome(SettingsPage.APPEARANCE, Placement.MERGED),
        LegacySettingsEntry.LIBRARY to SettingsHome(SettingsPage.LIBRARY, Placement.OWN_SCREEN),
        LegacySettingsEntry.READER to SettingsHome(SettingsPage.READER, Placement.OWN_SCREEN),
        LegacySettingsEntry.ENHANCEMENT to SettingsHome(SettingsPage.ENHANCEMENT, Placement.OWN_SCREEN),
        LegacySettingsEntry.DOWNLOADS to SettingsHome(SettingsPage.DOWNLOADS, Placement.MERGED),
        LegacySettingsEntry.TRACKING to SettingsHome(SettingsPage.TRACKING, Placement.MERGED),
        LegacySettingsEntry.CONNECTIONS to SettingsHome(SettingsPage.TRACKING, Placement.MERGED),
        LegacySettingsEntry.BROWSE to SettingsHome(SettingsPage.BROWSE_SOURCES, Placement.MERGED),
        LegacySettingsEntry.DATA to SettingsHome(SettingsPage.DATA, Placement.MERGED),
        LegacySettingsEntry.SECURITY to SettingsHome(SettingsPage.SECURITY, Placement.OWN_SCREEN),
        LegacySettingsEntry.EH to SettingsHome(SettingsPage.BROWSE_ACCOUNTS, Placement.LINKED),
        LegacySettingsEntry.MANGADEX to SettingsHome(SettingsPage.BROWSE_ACCOUNTS, Placement.LINKED),
        LegacySettingsEntry.KEIYOUSHI to SettingsHome(SettingsPage.BROWSE_ENHANCEMENTS, Placement.MERGED),
        LegacySettingsEntry.EMBEDDED_PROVIDERS to SettingsHome(SettingsPage.BROWSE_ENHANCEMENTS, Placement.MERGED),
        LegacySettingsEntry.ADVANCED to SettingsHome(SettingsPage.ADVANCED, Placement.MERGED),
        LegacySettingsEntry.ABOUT to SettingsHome(SettingsPage.ABOUT, Placement.OWN_SCREEN),
    )

    /** Title id of Data's "Storage location" row, which has no preference key of its own. */
    const val ROW_STORAGE_LOCATION = "title:pref_storage_location"

    /** Title id of Advanced's "Suggestion system" row (a dialog, no preference key). */
    const val ROW_RECOMMENDATION_SYSTEM = "title:pref_recommendation_system"

    /** Rows that leave their screen's home, by screen: stored key (or title id) → page. */
    val movedRows: Map<LegacySettingsEntry, Map<String, SettingsPage>> = mapOf(
        LegacySettingsEntry.APPEARANCE to mapOf(
            // "Recommendations in the overflow menu" joins the other suggestion settings.
            "recommends_in_overflow" to SettingsPage.BROWSE_SUGGESTIONS,
        ),
        LegacySettingsEntry.BROWSE to mapOf(
            "related_mangas" to SettingsPage.BROWSE_SUGGESTIONS,
            "expand_related_mangas" to SettingsPage.BROWSE_SUGGESTIONS,
            "related_mangas_in_overflow" to SettingsPage.BROWSE_SUGGESTIONS,
            "show_home_on_related_mangas" to SettingsPage.BROWSE_SUGGESTIONS,
            "show_nsfw_source" to SettingsPage.BROWSE_ADULT,
            "show_adult_built_in_sources" to SettingsPage.BROWSE_ADULT,
        ),
        LegacySettingsEntry.ADVANCED to mapOf(
            ROW_RECOMMENDATION_SYSTEM to SettingsPage.BROWSE_SUGGESTIONS,
            // The E-Hentai switch lived in Advanced › Developer tools (C3-37, §3.11 row 6).
            "eh_is_hentai_enabled" to SettingsPage.BROWSE_ADULT,
        ),
        LegacySettingsEntry.DATA to mapOf(
            // Downloads owns everything about downloaded files, its location included.
            ROW_STORAGE_LOCATION to SettingsPage.DOWNLOADS,
        ),
    )

    /**
     * The merged screens that fill each Miko page, in drawing order. Kept explicit (and checked
     * against [homeOf] and [movedRows] by the tests) so the order on a page is a decision, not a
     * side effect of enum order.
     */
    val sourcesOf: Map<SettingsPage, List<LegacySettingsEntry>> = mapOf(
        SettingsPage.APPEARANCE to listOf(LegacySettingsEntry.APPEARANCE),
        SettingsPage.DOWNLOADS to listOf(LegacySettingsEntry.DATA, LegacySettingsEntry.DOWNLOADS),
        SettingsPage.BROWSE_SOURCES to listOf(LegacySettingsEntry.BROWSE),
        SettingsPage.BROWSE_ENHANCEMENTS to listOf(
            LegacySettingsEntry.KEIYOUSHI,
            LegacySettingsEntry.EMBEDDED_PROVIDERS,
        ),
        SettingsPage.BROWSE_SUGGESTIONS to listOf(
            LegacySettingsEntry.ADVANCED,
            LegacySettingsEntry.BROWSE,
            LegacySettingsEntry.APPEARANCE,
        ),
        SettingsPage.BROWSE_ADULT to listOf(LegacySettingsEntry.BROWSE, LegacySettingsEntry.ADVANCED),
        SettingsPage.TRACKING to listOf(LegacySettingsEntry.TRACKING, LegacySettingsEntry.CONNECTIONS),
        SettingsPage.DATA to listOf(LegacySettingsEntry.DATA),
        SettingsPage.ADVANCED to listOf(LegacySettingsEntry.ADVANCED),
    )

    /** The screens a page links to (one row each), in order. */
    val linksOf: Map<SettingsPage, List<LegacySettingsEntry>> =
        homeOf.entries
            .filter { it.value.placement == Placement.LINKED }
            .groupBy({ it.value.page }, { it.key })

    /** The root a former entry now lives under. */
    fun rootOf(entry: LegacySettingsEntry): SettingsRoot = homeOf.getValue(entry).page.root

    /** Page of one identified row of [entry]; its screen's home unless the row moved. */
    fun pageOf(entry: LegacySettingsEntry, rowId: String): SettingsPage =
        movedRows[entry]?.get(rowId) ?: homeOf.getValue(entry).page

    /** One row of an inherited screen with its id: the stored key, a title id, or null. */
    data class Slot<T>(val item: T, val id: String?)

    /** One inherited group (or a run of loose top-level rows, [title] null), in screen order. */
    data class SourceGroup<T>(val title: String?, val slots: List<Slot<T>>)

    /** What a page draws for one source screen: a run of rows, titled or not. */
    data class Section<T>(val title: String?, val items: List<T>)

    /**
     * Splits the groups of one merged screen over the pages its rows belong to, keeping the
     * inherited order. A group keeps its title on the page where all of it lands, and on its
     * screen's home page when it is split; rows that move out of a split group join their page
     * untitled.
     */
    fun <T> partition(entry: LegacySettingsEntry, groups: List<SourceGroup<T>>): Map<SettingsPage, List<Section<T>>> {
        val home = homeOf.getValue(entry).page
        val result = linkedMapOf<SettingsPage, MutableList<Section<T>>>()
        groups.forEach { group ->
            val pages = resolvePages(entry, group.slots)
            val single = pages.distinct().singleOrNull()
            var runPage: SettingsPage? = null
            var run = mutableListOf<T>()
            fun flush() {
                val page = runPage ?: return
                val title = group.title.takeIf { page == single || page == home }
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

    /** Each slot's page: its id's, else the page every identified sibling agrees on, else home. */
    internal fun <T> resolvePages(entry: LegacySettingsEntry, slots: List<Slot<T>>): List<SettingsPage> {
        val home = homeOf.getValue(entry).page
        val identified = slots.mapNotNull { slot -> slot.id?.let { pageOf(entry, it) } }.distinct()
        val keylessPage = identified.singleOrNull() ?: home
        return slots.map { slot -> slot.id?.let { pageOf(entry, it) } ?: keylessPage }
    }
}
