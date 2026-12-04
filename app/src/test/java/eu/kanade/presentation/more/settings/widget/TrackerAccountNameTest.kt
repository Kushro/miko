package eu.kanade.presentation.more.settings.widget

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** MIKO — C3-45: which stored tracker usernames the Tracking list shows. */
class TrackerAccountNameTest {

    @Test
    fun `a real name is shown trimmed`() {
        assertEquals("octavio", TrackerAccountName.displayName(" octavio "))
        assertEquals("user42", TrackerAccountName.displayName("user42"))
    }

    @Test
    fun `ids, placeholders and blanks are not names`() {
        assertNull(TrackerAccountName.displayName("5123456"))
        assertNull(TrackerAccountName.displayName("user"))
        assertNull(TrackerAccountName.displayName("   "))
    }
}
