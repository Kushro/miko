package eu.kanade.presentation.more.settings.screen.tree

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.screen.SettingsAdvancedScreen
import eu.kanade.presentation.more.settings.screen.SettingsAppearanceScreen
import eu.kanade.presentation.more.settings.screen.SettingsBrowseScreen
import eu.kanade.presentation.more.settings.screen.SettingsConnectionScreen
import eu.kanade.presentation.more.settings.screen.SettingsDataScreen
import eu.kanade.presentation.more.settings.screen.SettingsDownloadScreen
import eu.kanade.presentation.more.settings.screen.SettingsEhScreen
import eu.kanade.presentation.more.settings.screen.SettingsEmbeddedProvidersScreen
import eu.kanade.presentation.more.settings.screen.SettingsKeiyoushiScreen
import eu.kanade.presentation.more.settings.screen.SettingsLibraryScreen
import eu.kanade.presentation.more.settings.screen.SettingsMangadexScreen
import eu.kanade.presentation.more.settings.screen.SettingsSecurityScreen
import eu.kanade.presentation.more.settings.screen.SettingsTrackingScreen
import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsCoverScreen
import eu.kanade.presentation.more.settings.screen.tree.SettingsTree.Section
import eu.kanade.presentation.more.settings.screen.tree.SettingsTree.Slot
import eu.kanade.presentation.more.settings.screen.tree.SettingsTree.SourceGroup
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.i18n.stringResource
import cafe.adriel.voyager.core.screen.Screen as VoyagerScreen

/** An inherited row, as `Preference.PreferenceGroup` stores them. */
internal typealias SettingsRow = Preference.PreferenceItem<out Any, out Any>

/** Title of each page; stable, so the settings search can index pages by it. */
val SettingsPage.titleRes: StringResource
    get() = when (this) {
        SettingsPage.APPEARANCE -> MR.strings.pref_category_appearance
        SettingsPage.LIBRARY -> MR.strings.pref_category_library
        // Batch F (mockup 19): "Lector"; upstream's Spanish says "Visor"
        SettingsPage.READER -> MKMR.strings.settings_reader_title
        SettingsPage.ENHANCEMENT -> MKMR.strings.upscaling_hub_title
        SettingsPage.DOWNLOADS -> MR.strings.pref_category_downloads
        SettingsPage.BROWSE_SOURCES -> MKMR.strings.settings_browse_sources
        SettingsPage.BROWSE_ENHANCEMENTS -> MKMR.strings.settings_browse_enhancements
        SettingsPage.BROWSE_SUGGESTIONS -> MKMR.strings.settings_browse_suggestions
        SettingsPage.BROWSE_ADULT -> MKMR.strings.settings_browse_adult
        SettingsPage.BROWSE_ACCOUNTS -> MKMR.strings.settings_browse_accounts
        SettingsPage.TRACKING -> MKMR.strings.settings_root_tracking
        SettingsPage.DATA -> MKMR.strings.settings_root_data
        SettingsPage.SECURITY -> MR.strings.pref_category_security
        SettingsPage.ADVANCED -> MR.strings.pref_category_advanced
        SettingsPage.ABOUT -> MR.strings.pref_category_about
    }

/** Title of each root entry; "Explore and sources" is the only root that is not one page. */
val SettingsRoot.titleRes: StringResource
    get() = when (this) {
        SettingsRoot.BROWSE -> MKMR.strings.settings_root_browse
        else -> SettingsPage.entries.first { it.root == this }.titleRes
    }

private val SettingsPage.summaryRes: StringResource?
    get() = when (this) {
        SettingsPage.BROWSE_SOURCES -> MKMR.strings.settings_browse_sources_summary
        SettingsPage.BROWSE_ENHANCEMENTS -> MKMR.strings.settings_browse_enhancements_summary
        SettingsPage.BROWSE_SUGGESTIONS -> MKMR.strings.settings_browse_suggestions_summary
        SettingsPage.BROWSE_ADULT -> MKMR.strings.settings_browse_adult_summary
        else -> null
    }

/** The stored key of a row that has one; sliders, text rows and custom rows have none. */
internal fun Preference.PreferenceItem<*, *>.storedKey(): String? = when (this) {
    is Preference.PreferenceItem.SwitchPreference -> preference.key()
    is Preference.PreferenceItem.ListPreference<*> -> preference.key()
    is Preference.PreferenceItem.MultiSelectListPreference -> preference.key()
    is Preference.PreferenceItem.EditTextPreference -> preference.key()
    else -> null
}

/** Title ids of the keyless rows that [SettingsTree.movedRows] moves, by their shown title. */
@Composable
private fun settingsTreeTitleIds(): Map<String, String> = mapOf(
    stringResource(MR.strings.pref_storage_location) to SettingsTree.ROW_STORAGE_LOCATION,
    stringResource(MKMR.strings.pref_recommendation_system) to SettingsTree.ROW_RECOMMENDATION_SYSTEM,
)

/**
 * Group titles the tree changes, by the stored key of a row in the group. Browse has two groups
 * called "Sources"; the second one is about extensions and the catalog (C3-39).
 */
@Composable
private fun settingsTreeRetitles(): Map<String, String> = mapOf(
    KEY_SOURCE_MODE to stringResource(MKMR.strings.settings_group_extensions_catalog),
)

internal const val KEY_SOURCE_MODE = "source_mode"

/**
 * An inherited screen as groups of identified rows. Consecutive loose rows form one untitled group,
 * so an info line follows the row above it; disabled groups are dropped, as `PreferenceScreen`
 * does not draw them either.
 */
internal fun toSourceGroups(
    preferences: List<Preference>,
    titleIds: Map<String, String>,
    retitles: Map<String, String>,
): List<SourceGroup<SettingsRow>> {
    val groups = mutableListOf<SourceGroup<SettingsRow>>()
    var loose = mutableListOf<Slot<SettingsRow>>()
    fun flushLoose() {
        if (loose.isNotEmpty()) {
            groups += SourceGroup(title = null, slots = loose)
            loose = mutableListOf()
        }
    }
    fun SettingsRow.toSlot() = Slot(this, storedKey() ?: titleIds[title])
    preferences.forEach { preference ->
        when (preference) {
            is Preference.PreferenceGroup -> {
                flushLoose()
                if (preference.enabled) {
                    val slots = preference.preferenceItems.map { it.toSlot() }
                    val title = slots.firstNotNullOfOrNull { slot -> slot.id?.let(retitles::get) } ?: preference.title
                    groups += SourceGroup(title = title, slots = slots)
                }
            }
            is Preference.PreferenceItem<*, *> -> {
                @Suppress("UNCHECKED_CAST")
                loose += (preference as SettingsRow).toSlot()
            }
        }
    }
    flushLoose()
    return groups
}

internal fun List<Section<SettingsRow>>.toPreferences(): List<Preference> = flatMap { section ->
    if (section.title != null) {
        listOf(Preference.PreferenceGroup(title = section.title, preferenceItems = section.items.toImmutableList()))
    } else {
        section.items
    }
}

/** The rows of a merged inherited screen, exactly as that screen builds them. */
@Composable
internal fun legacyPreferences(entry: LegacySettingsEntry): List<Preference> = when (entry) {
    LegacySettingsEntry.APPEARANCE -> SettingsAppearanceScreen.getPreferences()
    LegacySettingsEntry.DOWNLOADS -> SettingsDownloadScreen.getPreferences()
    LegacySettingsEntry.TRACKING -> SettingsTrackingScreen.getPreferences()
    LegacySettingsEntry.CONNECTIONS -> SettingsConnectionScreen.getPreferences()
    LegacySettingsEntry.BROWSE -> SettingsBrowseScreen.getPreferences()
    LegacySettingsEntry.DATA -> SettingsDataScreen.getPreferences()
    LegacySettingsEntry.KEIYOUSHI -> SettingsKeiyoushiScreen.getPreferences()
    // Its explanation and "nothing yet" row repeat Keiyoushi's; only its own groups join the page.
    LegacySettingsEntry.EMBEDDED_PROVIDERS ->
        SettingsEmbeddedProvidersScreen.getPreferences().filterIsInstance<Preference.PreferenceGroup>()
    LegacySettingsEntry.ADVANCED -> SettingsAdvancedScreen.getPreferences()
    // Screens that keep their own screen or are linked are never merged.
    LegacySettingsEntry.LIBRARY,
    LegacySettingsEntry.READER,
    LegacySettingsEntry.ENHANCEMENT,
    LegacySettingsEntry.SECURITY,
    LegacySettingsEntry.EH,
    LegacySettingsEntry.MANGADEX,
    LegacySettingsEntry.ABOUT,
    -> emptyList()
}

/** The screen an [Placement.OWN_SCREEN] or [Placement.LINKED] entry opens, when it is searchable. */
internal fun ownSearchableScreen(entry: LegacySettingsEntry): SearchableSettings? = when (entry) {
    LegacySettingsEntry.LIBRARY -> SettingsLibraryScreen
    LegacySettingsEntry.SECURITY -> SettingsSecurityScreen
    LegacySettingsEntry.EH -> SettingsEhScreen
    LegacySettingsEntry.MANGADEX -> SettingsMangadexScreen
    LegacySettingsEntry.READER -> ReaderSettingsCoverScreen
    else -> null
}

/** One merged screen, split over the pages its rows now belong to. */
@Composable
internal fun settingsTreeSections(entry: LegacySettingsEntry): Map<SettingsPage, List<Section<SettingsRow>>> {
    val titleIds = settingsTreeTitleIds() + settingsTreeRowTitleIds()
    val retitles = settingsTreeRetitles()
    val overrides = settingsTreeRowOverrides()
    val groups = toSourceGroups(legacyPreferences(entry), titleIds, retitles).map { group ->
        group.copy(
            slots = group.slots.map { slot ->
                val override = slot.id?.let(overrides::get) ?: return@map slot
                slot.copy(item = override(slot.item))
            },
        )
    }
    return SettingsTree.partition(entry, groups)
}

/** Everything one Miko page draws: its share of each merged screen, then its links. */
@Composable
internal fun settingsTreePage(page: SettingsPage): List<Preference> {
    val merged = SettingsTree.sourcesOf[page].orEmpty()
        .flatMap { entry -> settingsTreeSections(entry)[page].orEmpty() }
        .toPreferences()
    return merged + settingsTreeLinks(page)
}

/** Rows that open a linked screen (E-Hentai, MangaDex), only while that screen is enabled. */
@Composable
private fun settingsTreeLinks(page: SettingsPage): List<Preference> {
    val navigator = LocalNavigator.currentOrThrow
    return SettingsTree.linksOf[page].orEmpty()
        .mapNotNull { entry -> ownSearchableScreen(entry)?.takeIf { it.isEnabled() }?.let { entry to it } }
        .map { (entry, screen) ->
            Preference.PreferenceItem.TextPreference(
                title = stringResource(screen.getTitleRes()),
                subtitle = linkSummary(entry)?.let { stringResource(it) },
                onClick = { navigator.push(screen) },
            )
        }
}

private fun linkSummary(entry: LegacySettingsEntry): StringResource? = when (entry) {
    LegacySettingsEntry.EH -> SYMR.strings.pref_ehentai_summary
    LegacySettingsEntry.MANGADEX -> SYMR.strings.pref_mangadex_summary
    else -> null
}

/** True when "Sources with an account" has something to show. */
internal fun hasAccountSources(): Boolean =
    SettingsTree.linksOf[SettingsPage.BROWSE_ACCOUNTS].orEmpty()
        .any { ownSearchableScreen(it)?.isEnabled() == true }

/**
 * A Miko page of the new tree. Each root page is its own object, so the two-pane layout can tell
 * them apart by class like it does for the inherited screens.
 */
abstract class SettingsTreePageScreen(val page: SettingsPage) : SearchableSettings {

    override val key: ScreenKey
        get() = "settings_tree_${page.name}"

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = page.titleRes

    @Composable
    override fun getPreferences(): List<Preference> = settingsTreePage(page)

    /** The help button of the screen that gives the page its name keeps working. */
    @Composable
    override fun RowScope.AppBarAction() {
        when (page) {
            SettingsPage.TRACKING -> with(SettingsTrackingScreen) { this@AppBarAction.AppBarAction() }
            SettingsPage.DATA -> with(SettingsDataScreen) { this@AppBarAction.AppBarAction() }
            else -> Unit
        }
    }
}

object SettingsAppearanceTreeScreen : SettingsTreePageScreen(SettingsPage.APPEARANCE) {
    @Suppress("unused")
    private fun readResolve(): Any = SettingsAppearanceTreeScreen
}

object SettingsDownloadsTreeScreen : SettingsTreePageScreen(SettingsPage.DOWNLOADS) {
    @Suppress("unused")
    private fun readResolve(): Any = SettingsDownloadsTreeScreen
}

object SettingsTrackingTreeScreen : SettingsTreePageScreen(SettingsPage.TRACKING) {
    @Suppress("unused")
    private fun readResolve(): Any = SettingsTrackingTreeScreen
}

object SettingsDataTreeScreen : SettingsTreePageScreen(SettingsPage.DATA) {
    @Suppress("unused")
    private fun readResolve(): Any = SettingsDataTreeScreen
}

object SettingsAdvancedTreeScreen : SettingsTreePageScreen(SettingsPage.ADVANCED) {
    @Suppress("unused")
    private fun readResolve(): Any = SettingsAdvancedTreeScreen
}

/** One subpage of "Explore and sources". */
data class SettingsBrowseSubpageScreen(val subpage: SettingsPage) : SettingsTreePageScreen(subpage)

/**
 * "Explore and sources": one row per subpage (proposal §3.11 row 6). "Sources with an account"
 * appears only while E-Hentai or MangaDex is enabled.
 */
object SettingsBrowseTreeScreen : SearchableSettings {
    @Suppress("unused")
    private fun readResolve(): Any = SettingsBrowseTreeScreen

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MKMR.strings.settings_root_browse

    @Composable
    override fun getPreferences(): List<Preference> {
        val navigator = LocalNavigator.currentOrThrow
        val accounts = hasAccountSources()
        return SettingsPage.BROWSE_SUBPAGES
            .filter { it != SettingsPage.BROWSE_ACCOUNTS || accounts }
            .map { page ->
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(page.titleRes),
                    subtitle = page.summaryRes?.let { stringResource(it) } ?: accountNames(),
                    onClick = { navigator.push(SettingsBrowseSubpageScreen(page)) },
                )
            }
    }

    /** "E-Hentai, MangaDex": the accounts the subpage holds right now. */
    @Composable
    private fun accountNames(): String =
        SettingsTree.linksOf[SettingsPage.BROWSE_ACCOUNTS].orEmpty()
            .mapNotNull { ownSearchableScreen(it)?.takeIf(SearchableSettings::isEnabled) }
            .map { stringResource(it.getTitleRes()) }
            .joinToString(", ")
}

/** The screen behind each Miko page, for search results and deep links. */
internal fun SettingsPage.screen(): VoyagerScreen? = when (this) {
    SettingsPage.APPEARANCE -> SettingsAppearanceTreeScreen
    SettingsPage.DOWNLOADS -> SettingsDownloadsTreeScreen
    SettingsPage.TRACKING -> SettingsTrackingTreeScreen
    SettingsPage.DATA -> SettingsDataTreeScreen
    SettingsPage.ADVANCED -> SettingsAdvancedTreeScreen
    SettingsPage.BROWSE_SOURCES,
    SettingsPage.BROWSE_ENHANCEMENTS,
    SettingsPage.BROWSE_SUGGESTIONS,
    SettingsPage.BROWSE_ADULT,
    SettingsPage.BROWSE_ACCOUNTS,
    -> SettingsBrowseSubpageScreen(this)
    SettingsPage.LIBRARY -> SettingsLibraryScreen
    SettingsPage.SECURITY -> SettingsSecurityScreen
    SettingsPage.READER -> ReaderSettingsCoverScreen
    SettingsPage.ENHANCEMENT, SettingsPage.ABOUT -> null
}
