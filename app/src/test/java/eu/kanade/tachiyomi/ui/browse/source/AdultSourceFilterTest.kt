package eu.kanade.tachiyomi.ui.browse.source

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * MIKO — unit tests for the adult built-in source rule (see `AdultSourceFilter.kt`).
 */
class AdultSourceFilterTest {

    private val adultIds = setOf(1L, 2L)

    private fun filter(showAdultBuiltIns: Boolean = false, chosen: Set<Long> = emptySet()) = AdultSourceFilter(
        showAdultBuiltIns = showAdultBuiltIns,
        chosenSourceIds = chosen,
        isAdultBuiltIn = { it in adultIds },
    )

    @Test
    fun `adult built-ins are hidden by default`() {
        assertFalse(filter().isVisible(1L))
        assertTrue(filter().isVisible(3L))
    }

    @Test
    fun `showing adult built-ins reveals them`() {
        assertTrue(filter(showAdultBuiltIns = true).isVisible(1L))
    }

    @Test
    fun `a pinned or preset source is never hidden`() {
        assertTrue(filter(chosen = setOf(2L)).isVisible(2L))
        assertFalse(filter(chosen = setOf(2L)).isVisible(1L))
    }

    @Test
    fun `the pure rule only hides adult built-ins nobody chose`() {
        assertTrue(isAdultSourceHidden(isAdultBuiltIn = true, isChosenByUser = false, showAdultBuiltIns = false))
        assertFalse(isAdultSourceHidden(isAdultBuiltIn = false, isChosenByUser = false, showAdultBuiltIns = false))
        assertFalse(isAdultSourceHidden(isAdultBuiltIn = true, isChosenByUser = true, showAdultBuiltIns = false))
        assertFalse(isAdultSourceHidden(isAdultBuiltIn = true, isChosenByUser = false, showAdultBuiltIns = true))
    }

    @Test
    fun `chosen ids merge pins and preset members and skip malformed entries`() {
        assertEquals(
            setOf(10L, 20L, 30L),
            userChosenSourceIds(
                pinnedSourceIds = setOf("10", "not-a-number"),
                membership = setOf("20|Manga", "30|a|b", "no-separator", "|Empty", "x|Bad"),
            ),
        )
    }
}
