package eu.kanade.presentation.more.settings.screen.tree

import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.more.settings.screen.tree.SettingsTree.Section
import eu.kanade.presentation.more.settings.screen.tree.SettingsTree.Slot
import eu.kanade.presentation.more.settings.screen.tree.SettingsTree.SourceGroup
import eu.kanade.presentation.reader.settings.MapPreferenceStore
import exh.source.ExhPreferences
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * MIKO — R3.3: Settings 13 → 11 without editing the inherited screens. Every former root entry has
 * exactly one new home, every moved row is a real row of its screen, and the split keeps every row.
 */
class SettingsTreeTest {

    private fun source(path: String): String = listOf(
        File("src/main/java/$path"),
        File("app/src/main/java/$path"),
    ).first { it.exists() }.readText()

    /** What each `screen = X` of the inherited root list is, in the tree's terms. */
    private val mainListScreens = mapOf(
        "SettingsAppearanceScreen" to LegacySettingsEntry.APPEARANCE,
        "SettingsLibraryScreen" to LegacySettingsEntry.LIBRARY,
        "ReaderSettingsCoverScreen" to LegacySettingsEntry.READER,
        "UpscalingHubScreen" to LegacySettingsEntry.ENHANCEMENT,
        "SettingsDownloadScreen" to LegacySettingsEntry.DOWNLOADS,
        "SettingsTrackingScreen" to LegacySettingsEntry.TRACKING,
        "SettingsConnectionScreen" to LegacySettingsEntry.CONNECTIONS,
        "SettingsBrowseScreen" to LegacySettingsEntry.BROWSE,
        "SettingsDataScreen" to LegacySettingsEntry.DATA,
        "SettingsSecurityScreen" to LegacySettingsEntry.SECURITY,
        "SettingsEhScreen" to LegacySettingsEntry.EH,
        "SettingsMangadexScreen" to LegacySettingsEntry.MANGADEX,
        "SettingsKeiyoushiScreen" to LegacySettingsEntry.KEIYOUSHI,
        "SettingsEmbeddedProvidersScreen" to LegacySettingsEntry.EMBEDDED_PROVIDERS,
        "SettingsAdvancedScreen" to LegacySettingsEntry.ADVANCED,
        "AboutScreen" to LegacySettingsEntry.ABOUT,
    )

    @Test
    fun `the root has eleven entries`() {
        assertEquals(11, SettingsTree.ROOTS.size)
        assertEquals(SettingsRoot.entries.toSet(), SettingsTree.homeOf.values.map { it.page.root }.toSet())
    }

    @Test
    fun `every former root entry has exactly one new home`() {
        assertEquals(LegacySettingsEntry.entries.toSet(), SettingsTree.homeOf.keys)
    }

    @Test
    fun `every screen of the inherited root list is in the table`() {
        // A root row upstream adds in a merge fails here until it gets a home.
        val listed = Regex("""screen = ([A-Z]\w+)""")
            .findAll(source("eu/kanade/presentation/more/settings/screen/SettingsMainScreen.kt"))
            .map { it.groupValues[1] }
            .toSet()
        assertEquals(mainListScreens.keys, listed)
        assertEquals(LegacySettingsEntry.entries.toSet(), mainListScreens.values.toSet())
    }

    @Test
    fun `image enhancement and reader keep their own root entries`() {
        assertEquals(SettingsRoot.READER, SettingsTree.rootOf(LegacySettingsEntry.READER))
        assertEquals(SettingsRoot.ENHANCEMENT, SettingsTree.rootOf(LegacySettingsEntry.ENHANCEMENT))
        assertEquals(Placement.OWN_SCREEN, SettingsTree.homeOf.getValue(LegacySettingsEntry.ENHANCEMENT).placement)
    }

    @Test
    fun `absorbed entries live under their new roots`() {
        assertEquals(SettingsRoot.TRACKING, SettingsTree.rootOf(LegacySettingsEntry.CONNECTIONS))
        assertEquals(SettingsRoot.BROWSE, SettingsTree.rootOf(LegacySettingsEntry.KEIYOUSHI))
        assertEquals(SettingsRoot.BROWSE, SettingsTree.rootOf(LegacySettingsEntry.EMBEDDED_PROVIDERS))
        assertEquals(SettingsRoot.BROWSE, SettingsTree.rootOf(LegacySettingsEntry.EH))
        assertEquals(SettingsRoot.BROWSE, SettingsTree.rootOf(LegacySettingsEntry.MANGADEX))
    }

    @Test
    fun `the pages a screen fills are exactly the ones listed for drawing`() {
        val expected = buildSet {
            SettingsTree.homeOf
                .filter { it.value.placement == Placement.MERGED }
                .forEach { (entry, home) -> add(home.page to entry) }
            SettingsTree.movedRows.forEach { (entry, rows) -> rows.values.forEach { add(it to entry) } }
        }
        val listed = SettingsTree.sourcesOf.flatMap { (page, entries) -> entries.map { page to it } }

        assertEquals(expected, listed.toSet())
        assertEquals(listed.size, listed.toSet().size, "a screen is listed twice on one page")
    }

    @Test
    fun `rows only move out of merged screens`() {
        SettingsTree.movedRows.keys.forEach { entry ->
            assertEquals(Placement.MERGED, SettingsTree.homeOf.getValue(entry).placement, "$entry")
        }
    }

    @Test
    fun `suggestions are on one page`() {
        val suggestionRows = SettingsTree.movedRows.values
            .flatMap { it.entries }
            .filter { it.value == SettingsPage.BROWSE_SUGGESTIONS }
            .map { it.key }
            .toSet()
        assertEquals(
            setOf(
                SettingsTree.ROW_RECOMMENDATION_SYSTEM,
                "related_mangas",
                "expand_related_mangas",
                "related_mangas_in_overflow",
                "show_home_on_related_mangas",
                "recommends_in_overflow",
            ),
            suggestionRows,
        )
    }

    @Test
    fun `every moved key is a stored key its screen really shows`() {
        val store = MapPreferenceStore()
        val source = SourcePreferences(store)
        val ui = UiPreferences(store)
        val exh = ExhPreferences(store)
        // key → (screen file, accessor the screen calls, key that accessor stores)
        val checks = listOf(
            Triple("SettingsAppearanceScreen", "uiPreferences.recommendsInOverflow()", ui.recommendsInOverflow().key()),
            Triple("SettingsBrowseScreen", "sourcePreferences.relatedMangas()", source.relatedMangas().key()),
            Triple("SettingsBrowseScreen", "uiPreferences.expandRelatedMangas()", ui.expandRelatedMangas().key()),
            Triple("SettingsBrowseScreen", "uiPreferences.relatedMangasInOverflow()", ui.relatedMangasInOverflow().key()),
            Triple("SettingsBrowseScreen", "uiPreferences.showHomeOnRelatedMangas()", ui.showHomeOnRelatedMangas().key()),
            Triple("SettingsBrowseScreen", "sourcePreferences.showNsfwSource()", source.showNsfwSource().key()),
            Triple(
                "SettingsBrowseScreen",
                "sourcePreferences.showAdultBuiltInSources()",
                source.showAdultBuiltInSources().key(),
            ),
            Triple("SettingsAdvancedScreen", "exhPreferences.isHentaiEnabled()", exh.isHentaiEnabled().key()),
            Triple("SettingsBrowseScreen", "sourcePreferences.sourceMode()", source.sourceMode().key()),
        )
        val movedKeys = SettingsTree.movedRows.values.flatMap { it.keys }.filterNot { it.startsWith("title:") }
        assertEquals(movedKeys.toSet(), checks.map { it.third }.toSet() - KEY_SOURCE_MODE)
        assertTrue(KEY_SOURCE_MODE in checks.map { it.third })
        checks.forEach { (screen, accessor, _) ->
            val text = source("eu/kanade/presentation/more/settings/screen/$screen.kt")
            assertTrue(accessor in text, "$screen no longer calls $accessor")
        }
    }

    @Test
    fun `rows without a key are found by their title resource`() {
        val data = source("eu/kanade/presentation/more/settings/screen/SettingsDataScreen.kt")
        val advanced = source("eu/kanade/presentation/more/settings/screen/SettingsAdvancedScreen.kt")
        assertTrue("MR.strings.pref_storage_location)" in data)
        assertTrue("MKMR.strings.pref_recommendation_system)" in advanced)
        assertEquals(SettingsPage.DOWNLOADS, SettingsTree.pageOf(LegacySettingsEntry.DATA, SettingsTree.ROW_STORAGE_LOCATION))
        assertEquals(
            SettingsPage.BROWSE_SUGGESTIONS,
            SettingsTree.pageOf(LegacySettingsEntry.ADVANCED, SettingsTree.ROW_RECOMMENDATION_SYSTEM),
        )
    }

    @Test
    fun `a split group keeps its title at home and its moved rows join the other page untitled`() {
        val groups = listOf(
            SourceGroup(
                "Sources",
                listOf(
                    Slot("related", "related_mangas"),
                    Slot("categories", null),
                    Slot("filter", "sources_tab_categories_filter"),
                ),
            ),
        )

        val pages = SettingsTree.partition(LegacySettingsEntry.BROWSE, groups)

        assertEquals(
            listOf(Section(null, listOf("related"))),
            pages.getValue(SettingsPage.BROWSE_SUGGESTIONS),
        )
        // The keyless row has siblings that disagree, so it stays home.
        assertEquals(
            listOf(Section("Sources", listOf("categories", "filter"))),
            pages.getValue(SettingsPage.BROWSE_SOURCES),
        )
    }

    @Test
    fun `a group that moves whole keeps its title and takes its info line along`() {
        val groups = listOf(
            SourceGroup(
                "Adult content",
                listOf(
                    Slot("nsfw", "show_nsfw_source"),
                    Slot("builtin", "show_adult_built_in_sources"),
                    Slot("info", null),
                ),
            ),
        )

        val pages = SettingsTree.partition(LegacySettingsEntry.BROWSE, groups)

        assertEquals(
            mapOf(SettingsPage.BROWSE_ADULT to listOf(Section("Adult content", listOf("nsfw", "builtin", "info")))),
            pages,
        )
    }

    @Test
    fun `the storage location moves to downloads with its note`() {
        val groups = listOf(
            SourceGroup(null, listOf(Slot("location", SettingsTree.ROW_STORAGE_LOCATION), Slot("note", null))),
            SourceGroup("Backup", listOf(Slot("create", null), Slot("interval", "backup_interval"))),
        )

        val pages = SettingsTree.partition(LegacySettingsEntry.DATA, groups)

        assertEquals(listOf(Section(null, listOf("location", "note"))), pages.getValue(SettingsPage.DOWNLOADS))
        assertEquals(listOf(Section("Backup", listOf("create", "interval"))), pages.getValue(SettingsPage.DATA))
    }

    @Test
    fun `a row upstream adds stays in its screen's home`() {
        val groups = listOf(SourceGroup("New", listOf(Slot("new", "pref_added_upstream"))))

        val pages = SettingsTree.partition(LegacySettingsEntry.ADVANCED, groups)

        assertEquals(mapOf(SettingsPage.ADVANCED to listOf(Section("New", listOf("new")))), pages)
    }

    @Test
    fun `every row lands in exactly one page`() {
        val ids = SettingsTree.movedRows.values.flatMap { it.keys } + listOf(null, "unknown_key", null)
        LegacySettingsEntry.entries
            .filter { SettingsTree.homeOf.getValue(it).placement == Placement.MERGED }
            .forEach { entry ->
                val groups = listOf(SourceGroup("G", ids.mapIndexed { index, id -> Slot(index, id) }))
                val placed = SettingsTree.partition(entry, groups).values.flatten().flatMap(Section<Int>::items)
                assertEquals(ids.indices.toList(), placed.sorted(), "$entry")
            }
    }
}
