package eu.kanade.presentation.more.settings.screen.tree

import androidx.compose.runtime.Composable
import eu.kanade.presentation.more.link.LinkSettingsScreen
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.screen.UpscalingHubScreen
import eu.kanade.presentation.more.settings.screen.UpscalingHubSection
import eu.kanade.presentation.more.settings.screen.UpscalingHubSections
import eu.kanade.presentation.more.settings.screen.about.AboutScreen
import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsCoverScreen
import eu.kanade.presentation.more.settings.screen.reader.readerSettingsSearchScreens
import eu.kanade.presentation.more.settings.screen.tree.SettingsSearchMatcher.Entry
import eu.kanade.presentation.more.settings.screen.tree.SettingsSearchMatcher.Kind
import eu.kanade.tachiyomi.ui.link.LinkScreen
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource
import cafe.adriel.voyager.core.screen.Screen as VoyagerScreen

/**
 * MIKO — R3.4: what the settings search looks through, built in the order of the new tree
 * (proposal §3.11): every root page, the reader subpages, the subpages of "Explore and sources",
 * and the sections and controls of "Image enhancement". Each result opens the page that now holds
 * the row, never the flat inherited screen.
 *
 * Screen titles and group titles are entries of their own, so "tema" finds the Theme group even
 * though its picker is a custom row without a title (C3-21).
 */
@Composable
internal fun settingsSearchIndex(isLtr: Boolean): List<Entry<VoyagerScreen>> {
    val index = SearchIndexBuilder(
        isLtr = isLtr,
        settingsLabel = stringResource(MR.strings.label_settings),
        // The theme picker sits in a group called "Colour scheme" in Spanish ("Esquema de colores").
        groupKeywords = mapOf(
            stringResource(MR.strings.pref_category_theme) to stringResource(MKMR.strings.settings_search_theme_keywords),
            // MIKO --> side sheets
            stringResource(MKMR.strings.pref_group_sheet_placement) to
                stringResource(MKMR.strings.settings_search_sheet_placement_keywords),
            // MIKO <--
        ),
    )

    // Every merged inherited screen is built once and split over its pages.
    val merged = LegacySettingsEntry.entries
        .filter { SettingsTree.homeOf.getValue(it).placement == Placement.MERGED }
        .associateWith { settingsTreeSections(it) }
    fun pageRows(page: SettingsPage): List<Preference> =
        SettingsTree.sourcesOf[page].orEmpty()
            .flatMap { merged[it]?.get(page).orEmpty() }
            .toPreferences()

    SettingsTree.ROOTS.forEach { root ->
        val rootTitle = stringResource(root.titleRes)
        when (root) {
            SettingsRoot.READER -> {
                // The cover and the six subpages (R3.2), so a reader row opens its own subpage.
                readerSettingsSearchScreens.forEach { screen ->
                    val path = if (screen == ReaderSettingsCoverScreen) {
                        listOf(rootTitle)
                    } else {
                        listOf(rootTitle, stringResource(screen.getTitleRes()))
                    }
                    index.addScreen(screen, path, screen.getPreferences())
                }
            }
            SettingsRoot.ENHANCEMENT -> {
                index.addScreen(
                    route = UpscalingHubScreen(),
                    path = listOf(rootTitle),
                    preferences = emptyList(),
                    // "upscaling" is what the screen was called before R2.6.
                    keywords = stringResource(MKMR.strings.settings_search_enhancement_keywords),
                )
                UpscalingHubSection.entries.forEach { section ->
                    index.addHubSection(
                        route = UpscalingHubScreen(section.key),
                        path = listOf(rootTitle),
                        title = stringResource(section.titleRes),
                        labels = UpscalingHubSections.searchLabels
                            .filter { it.second == section }
                            .map { stringResource(it.first) },
                    )
                }
            }
            SettingsRoot.BROWSE -> {
                index.addScreen(
                    route = SettingsBrowseTreeScreen,
                    path = listOf(rootTitle),
                    preferences = SettingsBrowseTreeScreen.getPreferences(),
                )
                val accounts = hasAccountSources()
                val subpages = SettingsPage.BROWSE_SUBPAGES.filter { it != SettingsPage.BROWSE_ACCOUNTS || accounts }
                subpages.forEach { page ->
                    val path = listOf(rootTitle, stringResource(page.titleRes))
                    index.addScreen(SettingsBrowseSubpageScreen(page), path, pageRows(page))
                    SettingsTree.linksOf[page].orEmpty().forEach { entry ->
                        val screen = ownSearchableScreen(entry)?.takeIf(SearchableSettings::isEnabled)
                        if (screen != null) {
                            val linkPath = path + stringResource(screen.getTitleRes())
                            index.addScreen(screen, linkPath, screen.getPreferences())
                        }
                    }
                }
            }
            SettingsRoot.ABOUT -> index.addScreen(AboutScreen(), listOf(rootTitle), emptyList())
            else -> {
                val page = SettingsPage.entries.first { it.root == root }
                val own = SettingsTree.homeOf.entries
                    .firstOrNull { it.value.page == page && it.value.placement == Placement.OWN_SCREEN }
                    ?.key
                    ?.let(::ownSearchableScreen)
                if (own != null) {
                    index.addScreen(own, listOf(rootTitle), own.getPreferences())
                } else {
                    page.screen()?.let { index.addScreen(it, listOf(rootTitle), pageRows(page)) }
                }
            }
        }
    }
    // MIKO --> Link lives in More, not in the Settings root: "Link" opens its screen and the
    // rows of Link settings open that page (docs/features/link/en.md).
    val moreTitle = stringResource(MR.strings.label_more)
    val linkTitle = stringResource(MKMR.strings.link_title)
    index.addScreen(
        route = LinkScreen(),
        path = listOf(moreTitle, linkTitle),
        preferences = emptyList(),
        keywords = stringResource(MKMR.strings.link_search_keywords),
    )
    index.addScreen(
        route = LinkSettingsScreen,
        path = listOf(moreTitle, linkTitle, stringResource(LinkSettingsScreen.getTitleRes())),
        preferences = LinkSettingsScreen.getPreferences(),
    )
    // MIKO <--
    return index.entries
}

private class SearchIndexBuilder(
    private val isLtr: Boolean,
    private val settingsLabel: String,
    /** Group title → other names it answers to. */
    private val groupKeywords: Map<String, String>,
) {
    val entries = mutableListOf<Entry<VoyagerScreen>>()

    private fun crumbs(path: List<String>) = SettingsSearchMatcher.breadcrumbs(path, isLtr)

    /** The screen itself, its group titles and its rows. */
    fun addScreen(
        route: VoyagerScreen,
        path: List<String>,
        preferences: List<Preference>,
        keywords: String? = null,
    ) {
        val parent = path.dropLast(1).ifEmpty { listOf(settingsLabel) }
        entries += Entry(route, path.last(), null, crumbs(parent), Kind.SCREEN, highlightKey = null, keywords = keywords)
        preferences.forEach { preference ->
            when (preference) {
                is Preference.PreferenceGroup -> {
                    if (!preference.enabled) return@forEach
                    val items = preference.preferenceItems.filter { it.enabled }
                    if (preference.title.isNotBlank()) {
                        entries += Entry(
                            route = route,
                            title = preference.title,
                            summary = null,
                            breadcrumbs = crumbs(path),
                            kind = Kind.GROUP,
                            highlightKey = items.firstOrNull { it.title.isNotBlank() }?.title,
                            keywords = groupKeywords[preference.title],
                        )
                    }
                    items.forEach { addRow(route, path + preference.title, it) }
                }
                is Preference.PreferenceItem<*, *> -> if (preference.enabled) addRow(route, path, preference)
            }
        }
    }

    private fun addRow(route: VoyagerScreen, path: List<String>, item: Preference.PreferenceItem<*, *>) {
        if (item is Preference.PreferenceItem.InfoPreference) return
        // Tracker rows draw the tracker's name but carry an empty title.
        val title = (item as? Preference.PreferenceItem.TrackerPreference)?.tracker?.name ?: item.title
        if (title.isBlank()) return
        entries += Entry(
            route = route,
            title = title,
            summary = item.subtitle?.toString(),
            breadcrumbs = crumbs(path.filter { it.isNotBlank() }),
            kind = Kind.ROW,
            highlightKey = item.title.takeIf { it.isNotBlank() },
        )
    }

    /** A section of "Image enhancement" and the controls inside it, all opening at the section. */
    fun addHubSection(route: VoyagerScreen, path: List<String>, title: String, labels: List<String>) {
        entries += Entry(route, title, null, crumbs(path), Kind.GROUP, highlightKey = null)
        labels.forEach { label ->
            entries += Entry(route, label, null, crumbs(path + title), Kind.ROW, highlightKey = null)
        }
    }
}
