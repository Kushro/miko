package eu.kanade.domain.ui.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * MIKO — the 2E button's icon choice (see `NavFabIcon` in `NavStyle.kt`).
 */
class NavFabIconTest {

    @Test
    fun `stored names stay stable`() {
        assertEquals(listOf("MIKO", "UMBRELLA", "SECTION"), NavFabIcon.entries.map { it.name })
    }

    @Test
    fun `no badge anywhere draws no dot`() {
        NavFabIcon.entries.forEach { icon ->
            assertFalse(showsFabBadgeDot(icon, currentHasBadge = false, othersHaveBadges = false))
        }
    }

    @Test
    fun `another destination's badge always draws the dot`() {
        NavFabIcon.entries.forEach { icon ->
            assertTrue(showsFabBadgeDot(icon, currentHasBadge = false, othersHaveBadges = true))
        }
    }

    @Test
    fun `the current destination's badge needs the dot only when its icon is not shown`() {
        assertTrue(showsFabBadgeDot(NavFabIcon.MIKO, currentHasBadge = true, othersHaveBadges = false))
        assertTrue(showsFabBadgeDot(NavFabIcon.UMBRELLA, currentHasBadge = true, othersHaveBadges = false))
        assertFalse(showsFabBadgeDot(NavFabIcon.SECTION, currentHasBadge = true, othersHaveBadges = false))
    }
}
