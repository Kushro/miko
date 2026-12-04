package eu.kanade.presentation.more.settings.screen.tree

import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsCoverScreen
import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsPage
import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsPartition
import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsSubpageScreen
import eu.kanade.presentation.more.settings.screen.reader.readerSettingsSearchScreens
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * MIKO — R3.4: what the settings search indexes. A reader row has to open the subpage that holds
 * it, so every page that owns a key is indexed exactly once.
 */
class SettingsSearchTreeTest {

    private val readerPagesIndexed: List<ReaderSettingsPage> =
        readerSettingsSearchScreens.map { screen ->
            if (screen == ReaderSettingsCoverScreen) {
                ReaderSettingsPage.COVER
            } else {
                (screen as ReaderSettingsSubpageScreen).page
            }
        }

    @Test
    fun `every reader key is reachable from the search`() {
        val unreachable = ReaderSettingsPartition.pageOfKey.filterValues { it !in readerPagesIndexed }
        assertEquals(emptyMap<String, ReaderSettingsPage>(), unreachable)
        // The rows the subpages add themselves (they are not in the inherited screen).
        assertTrue(ReaderSettingsPartition.KEY_SMOOTH_AUTO_SCROLL in ReaderSettingsPartition.keysOf(ReaderSettingsPage.WEBTOON))
        assertTrue(ReaderSettingsPartition.KEY_DOWNLOAD_NOTCH in ReaderSettingsPartition.keysOf(ReaderSettingsPage.DISPLAY))
    }

    @Test
    fun `every reader page is indexed once and the catch-all too`() {
        assertEquals(readerPagesIndexed.size, readerPagesIndexed.toSet().size)
        assertEquals(ReaderSettingsPage.entries.toSet(), readerPagesIndexed.toSet())
    }

    @Test
    fun `every reader key belongs to exactly one page`() {
        val keys = ReaderSettingsPage.entries.flatMap { ReaderSettingsPartition.keysOf(it) }
        assertEquals(keys.size, keys.toSet().size)
        assertEquals(ReaderSettingsPartition.pageOfKey.keys, keys.toSet())
    }

    @Test
    fun `every page of the tree has one screen to open from a result`() {
        val pages = SettingsPage.entries.filter { it != SettingsPage.ENHANCEMENT && it != SettingsPage.ABOUT }
        val screens = pages.map { it.screen() }
        assertTrue(screens.none { it == null })
        assertEquals(screens.size, screens.toSet().size, "two pages open the same screen")
    }
}
