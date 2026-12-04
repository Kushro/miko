package eu.kanade.tachiyomi.ui.reader

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — the page a chapter picked in the reader's chapter list opens at (phone retest 2, bug 1). */
class ChapterJumpTest {

    @Test
    fun `an unread chapter opens at its saved page`() {
        ChapterJump.startPage(read = false, lastPageRead = 2, preserveReadingPosition = false) shouldBe 2
        ChapterJump.startPage(read = false, lastPageRead = 0, preserveReadingPosition = false) shouldBe 0
    }

    @Test
    fun `a read chapter opens at page 1 unless the reading position is preserved`() {
        ChapterJump.startPage(read = true, lastPageRead = 15, preserveReadingPosition = false) shouldBe 0
        ChapterJump.startPage(read = true, lastPageRead = 15, preserveReadingPosition = true) shouldBe 15
    }

    @Test
    fun `a negative saved page opens at page 1`() {
        ChapterJump.startPage(read = false, lastPageRead = -1, preserveReadingPosition = false) shouldBe 0
    }
}
