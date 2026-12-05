package eu.kanade.presentation.reader

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.presentation.core.components.SHEET_SIDE_PAGE_PEEK_DP

/** MIKO — side sheets: the docked comments panel covers the page, so it leaves most of it visible. */
class ChapterCommentsPanelTest {

    @Test
    fun `a tablet in landscape gets the wide sheet's width`() {
        dockedCommentsWidthDp(windowWidthDp = 1280) shouldBe 560
    }

    @Test
    fun `a tablet in portrait keeps half the window for the page`() {
        dockedCommentsWidthDp(windowWidthDp = 800) shouldBe 400
    }

    @Test
    fun `a phone in landscape keeps half the window for the page`() {
        dockedCommentsWidthDp(windowWidthDp = 891) shouldBe 445
    }

    @Test
    fun `a narrow window still gets a readable panel`() {
        dockedCommentsWidthDp(windowWidthDp = 411) shouldBe DOCKED_COMMENTS_MIN_WIDTH_DP
    }

    @Test
    fun `some of the page always shows`() {
        dockedCommentsWidthDp(windowWidthDp = 336) shouldBe 336 - SHEET_SIDE_PAGE_PEEK_DP
        listOf(336, 360, 411, 600, 800, 891, 1280, 1920).forEach { width ->
            (dockedCommentsWidthDp(width) <= width - SHEET_SIDE_PAGE_PEEK_DP) shouldBe true
        }
    }
}
