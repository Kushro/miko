package eu.kanade.presentation.more.settings.screen.reader

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** MIKO — F-26: every subpage of Settings › Reader has the mockup's line on the cover. */
class ReaderSettingsCoverTest {

    @Test
    fun `each subpage has its own summary`() {
        val summaries = ReaderSettingsPage.SUBPAGES.map { it.summaryRes }
        assertEquals(emptyList<ReaderSettingsPage>(), ReaderSettingsPage.SUBPAGES.filter { it.summaryRes == null })
        assertEquals(summaries.size, summaries.toSet().size)
    }

    @Test
    fun `the catch-all page lists its rows instead`() {
        assertNull(ReaderSettingsPage.OTHERS.summaryRes)
    }
}
