package eu.kanade.presentation.more.settings.screen.reader

import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsPartition.Section
import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsPartition.Slot
import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsPartition.SourceGroup
import eu.kanade.presentation.reader.settings.MapPreferenceStore
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import java.io.File

/**
 * MIKO — R3.2: Settings › Reader split into a cover and six subpages without editing
 * `SettingsReaderScreen.kt`.
 */
class ReaderSettingsPartitionTest {

    /**
     * Every `readerPreferences.x()` the inherited screen reads, as stored keys. Read from the source
     * so a row added upstream shows up here without anyone updating a list by hand.
     */
    private val inheritedKeys: List<String> by lazy {
        val source = listOf(
            File("src/main/java/$SCREEN_PATH"),
            File("app/src/main/java/$SCREEN_PATH"),
        ).first { it.exists() }.readText()
            // Rows commented out upstream (SY's `pageTransitions`) are not in the list.
            .replace(Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL), "")
            .lines()
            .filterNot { it.trimStart().startsWith("//") }
            .joinToString("\n")
        val preferences = ReaderPreferences(MapPreferenceStore())
        Regex("""\breader(?:Preferences|Pref)\.(\w+)\(\)""")
            .findAll(source)
            .map { it.groupValues[1] }
            .distinct()
            .map { name ->
                (ReaderPreferences::class.java.getMethod(name).invoke(preferences) as Preference<*>).key()
            }
            .toList()
    }

    @Test
    fun `every row of the inherited reader screen has a page of its own`() {
        assertTrue(inheritedKeys.size > 60, "parsed ${inheritedKeys.size} keys")
        val unassigned = inheritedKeys.filter { it !in ReaderSettingsPartition.pageOfKey }
        assertEquals(emptyList<String>(), unassigned, "add these keys to ReaderSettingsPartition.pageOfKey")
    }

    @Test
    fun `every inherited row lands in exactly one page`() {
        val groups = inheritedKeys.map { SourceGroup(title = null, slots = listOf(Slot(it, it))) }
        val placed = ReaderSettingsPartition.partition(groups).values.flatten().flatMap(Section<String>::items)

        assertEquals(inheritedKeys.sorted(), placed.sorted())
        assertEquals(placed.size, placed.toSet().size)
    }

    @Test
    fun `no subpage has more than eighteen rows`() {
        ReaderSettingsPage.SUBPAGES.forEach { page ->
            val rows = ReaderSettingsPartition.keysOf(page).size
            assertTrue(rows in 1..18, "$page has $rows rows")
        }
    }

    @Test
    fun `an unknown key added upstream falls into other settings`() {
        val groups = listOf(
            SourceGroup("Display", listOf(Slot("theme", "pref_reader_theme_key"), Slot("new", "pref_new_upstream"))),
        )

        val pages = ReaderSettingsPartition.partition(groups)

        assertEquals(listOf("new"), pages.getValue(ReaderSettingsPage.OTHERS).flatMap { it.items })
        assertEquals(listOf("theme"), pages.getValue(ReaderSettingsPage.DISPLAY).flatMap { it.items })
    }

    @Test
    fun `a keyless row takes the page of its keyed neighbour`() {
        val eInk = SourceGroup(
            "E-Ink",
            listOf(
                Slot("flash", "pref_reader_flash"),
                Slot("duration slider", null),
                Slot("interval slider", null),
                Slot("flash colour", "pref_reader_flash_mode"),
            ),
        )
        val leadingKeyless = SourceGroup(
            "Webtoon",
            listOf(Slot("padding slider", null), Slot("crop", "crop_borders_webtoon")),
        )

        val pages = ReaderSettingsPartition.partition(listOf(eInk, leadingKeyless))

        assertEquals(
            listOf(Section("E-Ink", listOf("flash", "duration slider", "interval slider", "flash colour"))),
            pages[ReaderSettingsPage.DISPLAY],
        )
        assertEquals(listOf("padding slider", "crop"), pages.getValue(ReaderSettingsPage.WEBTOON).single().items)
    }

    @Test
    fun `a loose keyless row with no neighbour goes to other settings`() {
        val pages = ReaderSettingsPartition.partition(listOf(SourceGroup(null, listOf(Slot("link", null)))))

        assertEquals(listOf("link"), pages.getValue(ReaderSettingsPage.OTHERS).single().items)
    }

    @Test
    fun `a group spread over pages keeps its title only where most of it lives`() {
        val fork = SourceGroup(
            "Fork settings",
            listOf(
                Slot("retry", "eh_reader_instant_retry"),
                Slot("auto webtoon", "eh_use_auto_webtoon"),
                Slot("layout", "page_layout"),
                Slot("archive", "archive_reader_mode"),
            ),
        )
        val display = SourceGroup(
            "Display",
            listOf(
                Slot("orientation", "pref_default_orientation_type_key"),
                Slot("theme", "pref_reader_theme_key"),
                Slot("fullscreen", "fullscreen"),
            ),
        )

        val pages = ReaderSettingsPartition.partition(listOf(fork, display))

        assertEquals(
            listOf(Section(null, listOf("retry")), Section(null, listOf("archive"))),
            pages[ReaderSettingsPage.LOADING],
        )
        assertEquals(listOf(Section(null, listOf("layout"))), pages[ReaderSettingsPage.PAGED])
        assertEquals(
            listOf(Section(null, listOf("auto webtoon")), Section(null, listOf("orientation"))),
            pages[ReaderSettingsPage.MODE],
        )
        assertEquals(listOf(Section("Display", listOf("theme", "fullscreen"))), pages[ReaderSettingsPage.DISPLAY])
    }

    @Test
    fun `the sheet-only rows are searchable from their subpage`() {
        val webtoon = ReaderSettingsPartition.keysOf(ReaderSettingsPage.WEBTOON)
        val display = ReaderSettingsPartition.keysOf(ReaderSettingsPage.DISPLAY)

        assertTrue(ReaderSettingsPartition.KEY_SMOOTH_AUTO_SCROLL in webtoon)
        assertTrue(ReaderSettingsPartition.KEY_DOWNLOAD_NOTCH in display)
    }

    @Test
    fun `every relabelled row is still in the inherited screen`() {
        // A key renamed upstream would silently bring the English label back.
        val missing = readerRowLabelOverrides.keys - inheritedKeys.toSet()
        assertTrue(missing.isEmpty(), "Relabelled keys no longer in SettingsReaderScreen: $missing")
    }

    private companion object {
        const val SCREEN_PATH = "eu/kanade/presentation/more/settings/screen/SettingsReaderScreen.kt"
    }
}
