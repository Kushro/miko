package eu.kanade.tachiyomi.data.library

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R4.4 (C2-36): the first sync of a title is not news for the badge. */
class NewChapterCountTest {

    @Test
    fun `a title without chapters before the run does not count`() {
        countsAsNewChapters(chaptersBefore = 0) shouldBe false
    }

    @Test
    fun `a title that already had chapters counts`() {
        countsAsNewChapters(chaptersBefore = 120) shouldBe true
    }
}
