package eu.kanade.tachiyomi.util.waifu2x.progress

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — batch K: the detailed indicator's "Cap. 333" (mockup V18). */
class ShortChapterNumberTest {

    @Test
    fun `a chapter word and a number give the number`() {
        shortChapterNumber("Chapter 333") shouldBe "333"
        shortChapterNumber("Ch. 12.5 - Special") shouldBe "12.5"
        shortChapterNumber("Capítulo 7") shouldBe "7"
        shortChapterNumber("cap.10") shouldBe "10"
    }

    @Test
    fun `other names give nothing`() {
        shortChapterNumber("Special Forces (6)") shouldBe null
        shortChapterNumber("Vol. 2 Chapter 3") shouldBe null
    }
}
