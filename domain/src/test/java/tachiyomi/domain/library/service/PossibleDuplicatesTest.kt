package tachiyomi.domain.library.service

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — F-24: "Possible duplicate" by title similarity. */
class PossibleDuplicatesTest {

    @Test
    fun `titles that only differ in punctuation or spacing are possible duplicates`() {
        val candidates = listOf(1L to "Solo-Leveling", 2L to "One Piece", 3L to "Solo Levelling")

        PossibleDuplicates.similarIds("Solo Leveling", candidates, exclude = emptySet()) shouldContainExactly
            listOf(1L, 3L)
    }

    @Test
    fun `excluded ids and unrelated titles are left out`() {
        val candidates = listOf(1L to "Solo Leveling", 2L to "Omniscient Reader")

        PossibleDuplicates.similarIds("Solo Leveling", candidates, exclude = setOf(1L)).shouldBeEmpty()
    }

    @Test
    fun `a symbol-only title matches nothing`() {
        PossibleDuplicates.similarIds("!!!", listOf(1L to "!!!"), exclude = emptySet()).shouldBeEmpty()
    }

    @Test
    fun `only titles the name check would miss are labelled possible duplicates`() {
        PossibleDuplicates.isSimilarOnly("Solo Leveling", "Solo Leveling: Ragnarok") shouldBe false
        PossibleDuplicates.isSimilarOnly("Solo Leveling", "Solo-Leveling") shouldBe true
    }
}
