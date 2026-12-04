package eu.kanade.presentation.category

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R4.6: one name per line when creating, and what deleting a category does. */
class CategoryNamesTest {

    @Test
    fun `a single name is trimmed`() {
        val parsed = parseCategoryNames("  Reading ", existing = emptyList())
        parsed.names shouldContainExactly listOf("Reading")
        parsed.alreadyExisting shouldContainExactly emptyList()
    }

    @Test
    fun `a pasted list gives one name per line, without blanks or repeats`() {
        val parsed = parseCategoryNames("Reading\n\nOn hold\r\nDone\nReading\n  ", existing = emptyList())
        parsed.names shouldContainExactly listOf("Reading", "On hold", "Done")
    }

    @Test
    fun `existing names are skipped and reported`() {
        val parsed = parseCategoryNames("Reading\nDone", existing = listOf("Done"))
        parsed.names shouldContainExactly listOf("Reading")
        parsed.alreadyExisting shouldContainExactly listOf("Done")
    }

    @Test
    fun `an empty field is empty`() {
        parseCategoryNames(" \n ", existing = listOf("Done")).isEmpty shouldBe true
    }

    @Test
    fun `deleting counts the titles and those that end up in Default`() {
        val library = listOf(
            1L to listOf(5L),
            2L to listOf(5L, 6L),
            3L to listOf(6L),
            4L to listOf(5L),
        )
        categoryDeleteImpact(library, 5L) shouldBe CategoryDeleteImpact(titles = 3, toDefault = 2)
        categoryDeleteImpact(library, 7L) shouldBe CategoryDeleteImpact(titles = 0, toDefault = 0)
    }

    @Test
    fun `a title listed once per category is counted once`() {
        val library = listOf(1L to listOf(5L), 1L to listOf(6L))
        categoryDeleteImpact(library, 5L) shouldBe CategoryDeleteImpact(titles = 1, toDefault = 0)
    }
}
