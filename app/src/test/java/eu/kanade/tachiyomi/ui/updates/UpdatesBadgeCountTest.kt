package eu.kanade.tachiyomi.ui.updates

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — F-31: the Updates badge counts the list's "Today" rows (see `UpdatesBadgeCount.kt`). */
class UpdatesBadgeCountTest {

    private val midnight = 1_000_000L
    private val yesterday = midnight - 10
    private val morning = midnight + 100
    private val noon = midnight + 200

    @Test
    fun `before any visit the badge equals the Today group`() {
        updatesBadgeCount(listOf(yesterday, morning, noon), lastSeenAt = 0, startOfToday = midnight) shouldBe 2
    }

    @Test
    fun `chapters of earlier days never count`() {
        updatesBadgeCount(listOf(yesterday, yesterday - 5), lastSeenAt = 0, startOfToday = midnight) shouldBe 0
    }

    @Test
    fun `a visit clears what was already there`() {
        updatesBadgeCount(listOf(morning, noon), lastSeenAt = morning, startOfToday = midnight) shouldBe 1
        updatesBadgeCount(listOf(morning, noon), lastSeenAt = noon, startOfToday = midnight) shouldBe 0
    }

    @Test
    fun `a visit yesterday does not hide today's chapters`() {
        updatesBadgeCount(listOf(morning, noon), lastSeenAt = yesterday, startOfToday = midnight) shouldBe 2
    }
}
