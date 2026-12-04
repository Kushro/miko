package eu.kanade.tachiyomi.data.download

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId

/** MIKO — F-29: the "Completed today" record of the download queue (see `CompletedDownloads.kt`). */
class CompletedDownloadsTest {

    private val zone = ZoneId.of("Europe/Madrid")

    private fun at(day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun entry(chapterId: Long, completedAt: Long) = CompletedDownload(
        chapterId = chapterId,
        mangaId = 1L,
        mangaTitle = "Nano Machine",
        chapterName = "Cap. $chapterId",
        sourceName = "Asura Scans",
        completedAt = completedAt,
    )

    @Test
    fun `newest first`() {
        var entries = emptyList<CompletedDownload>()
        entries = recordCompletedDownload(entries, entry(329, at(4, 22, 30)), zone)
        entries = recordCompletedDownload(entries, entry(330, at(4, 22, 41)), zone)

        entries.map { it.chapterId } shouldBe listOf(330L, 329L)
    }

    @Test
    fun `a chapter downloaded again is listed once`() {
        var entries = emptyList<CompletedDownload>()
        entries = recordCompletedDownload(entries, entry(329, at(4, 10)), zone)
        entries = recordCompletedDownload(entries, entry(330, at(4, 11)), zone)
        entries = recordCompletedDownload(entries, entry(329, at(4, 12)), zone)

        entries.map { it.chapterId } shouldBe listOf(329L, 330L)
        entries.first().completedAt shouldBe at(4, 12)
    }

    @Test
    fun `a new day drops yesterday's entries`() {
        var entries = emptyList<CompletedDownload>()
        entries = recordCompletedDownload(entries, entry(329, at(3, 23, 59)), zone)
        entries = recordCompletedDownload(entries, entry(330, at(4, 0, 1)), zone)

        entries.map { it.chapterId } shouldBe listOf(330L)
    }

    @Test
    fun `the list is capped`() {
        var entries = emptyList<CompletedDownload>()
        (1L..5L).forEach {
            entries = recordCompletedDownload(entries, entry(it, at(4, 10, it.toInt())), zone, limit = 3)
        }

        entries.map { it.chapterId } shouldBe listOf(5L, 4L, 3L)
    }

    @Test
    fun `today shows only entries of the current day`() {
        val entries = listOf(entry(330, at(4, 9)), entry(329, at(3, 22)))

        completedToday(entries, now = at(4, 12), zone = zone).map { it.chapterId } shouldBe listOf(330L)
        completedToday(entries, now = at(5, 8), zone = zone) shouldBe emptyList()
    }
}
