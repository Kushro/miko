package eu.kanade.tachiyomi.util.waifu2x.progress

import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.upscale.model.UpscaleHistoryCounts
import tachiyomi.domain.upscale.model.UpscaleHistoryEntry
import tachiyomi.domain.upscale.model.UpscaleHistoryOrigin
import java.time.LocalDate
import java.time.ZoneOffset

/** MIKO — F-10: the history rows of "Enhancement progress" (mockup 10). */
class UpscaleHistoryRowsTest {

    private val zone = ZoneOffset.UTC
    private val day = 86_400_000L

    // 2026-12-04 22:52 UTC
    private val now = LocalDate.of(2026, 12, 4).atStartOfDay(zone).toInstant().toEpochMilli() + 22 * 3_600_000L

    private fun entry(
        id: Long = 1L,
        total: Int = 16,
        done: Int = 16,
        failed: Int = 0,
        skipped: Int = 0,
        mode: Int = EnhancementMode.REMOTE,
        activeMs: Long = 51_000L,
        startedAt: Long = now - 60_000L,
        finishedAt: Long? = now,
        lastError: String? = null,
    ) = UpscaleHistoryEntry(
        id = id,
        chapterId = id,
        mangaId = 1L,
        mangaTitle = "Nano Machine",
        chapterName = "Cap. $id",
        origin = UpscaleHistoryOrigin.READER,
        mode = mode,
        model = null,
        counts = UpscaleHistoryCounts(total, done, failed, skipped),
        activeMs = activeMs,
        startedAt = startedAt,
        updatedAt = finishedAt ?: startedAt,
        finishedAt = finishedAt,
        lastError = lastError,
    )

    @Test
    fun `each row leads with its state`() {
        historyRowKind(entry()) shouldBe HistoryRowKind.DONE
        historyRowKind(entry(total = 40, done = 37, failed = 2, skipped = 1)) shouldBe HistoryRowKind.FAILED
        historyRowKind(entry(total = 11, done = 0, lastError = FailCause.CONNECTION_REFUSED.name)) shouldBe
            HistoryRowKind.OFFLINE
        historyRowKind(entry(total = 40, done = 10)) shouldBe HistoryRowKind.PARTIAL
        historyRowKind(entry(done = 10, finishedAt = null)) shouldBe HistoryRowKind.IN_PROGRESS
        // Skipped pages count as handled.
        historyRowKind(entry(total = 18, done = 17, skipped = 1)) shouldBe HistoryRowKind.DONE
        // A page error that is not about the server stays a failure with a count.
        historyRowKind(entry(total = 11, done = 4, failed = 7, lastError = FailCause.SERVER_ERROR.name)) shouldBe
            HistoryRowKind.FAILED
    }

    @Test
    fun `batch K a finished chapter is done even while its session is open`() {
        historyRowKind(entry(total = 20, done = 20, finishedAt = null)) shouldBe HistoryRowKind.DONE
        historyRowKind(entry(total = 20, done = 19, skipped = 1, finishedAt = null)) shouldBe HistoryRowKind.DONE
    }

    @Test
    fun `batch K a server that went away is offline, not a count of errors`() {
        historyRowKind(entry(total = 19, done = 1, failed = 10, lastError = FailCause.CONNECTION_REFUSED.name)) shouldBe
            HistoryRowKind.OFFLINE
        historyRowKind(entry(total = 11, done = 4, failed = 7, lastError = FailCause.TIMEOUT.name)) shouldBe
            HistoryRowKind.OFFLINE
        // Some pages done and nothing failed: the reader was closed early.
        historyRowKind(entry(total = 19, done = 4, lastError = FailCause.TIMEOUT.name)) shouldBe
            HistoryRowKind.PARTIAL
    }

    @Test
    fun `retry is offered only on failed and offline rows`() {
        HistoryRowKind.entries.filter { it.canRetry() } shouldBe listOf(HistoryRowKind.FAILED, HistoryRowKind.OFFLINE)
    }

    @Test
    fun `rows are grouped by the local day they ended, in order`() {
        val today1 = entry(id = 1, finishedAt = now - 1_000L)
        val today2 = entry(id = 2, finishedAt = now - 3_600_000L)
        val yesterday = entry(id = 3, finishedAt = now - day)
        val older = entry(id = 4, finishedAt = now - 5 * day)
        // An open row is placed by its start.
        val open = entry(id = 5, finishedAt = null, startedAt = now - 2_000L)

        val days = groupHistoryByDay(listOf(open, today1, today2, yesterday, older), now, zone)

        days.map { it.daysAgo } shouldBe listOf(0L, 1L, 5L)
        days[0].entries.map { it.id } shouldBe listOf(5L, 1L, 2L)
        days[1].entries.map { it.id } shouldBe listOf(3L)
        days[2].date shouldBe LocalDate.of(2026, 11, 29)
    }

    @Test
    fun `batch F one chapter read in several sittings is one row a day, its newest`() {
        val newest = entry(id = 1, finishedAt = now - 1_000L)
        val earlier = entry(id = 2, finishedAt = now - 60_000L).copy(chapterId = 1L)
        val earliest = entry(id = 3, finishedAt = now - 120_000L).copy(chapterId = 1L)
        val other = entry(id = 4, finishedAt = now - 180_000L)

        val days = groupHistoryByDay(listOf(newest, earlier, earliest, other), now, zone)

        days.single().entries.map { it.id } shouldBe listOf(1L, 4L)
    }

    @Test
    fun `batch G the summary adds up only the rows the list shows`() {
        val newest = entry(id = 1, done = 16, finishedAt = now - 1_000L)
        val earlier = entry(id = 2, done = 16, finishedAt = now - 60_000L).copy(chapterId = 1L)

        val rows = visibleHistoryRows(listOf(newest, earlier), now, zone)

        rows.map { it.id } shouldBe listOf(1L)
        historySummaries(rows).single().pages shouldBe 16
    }

    @Test
    fun `the summary counts pages per mode and averages only timed finished sessions`() {
        val summaries = historySummaries(
            listOf(
                entry(id = 1, total = 40, done = 40, activeMs = 160_000L),
                entry(id = 2, total = 26, done = 26, activeMs = 117_000L),
                // Open: counted in pages, not in the average.
                entry(id = 3, total = 10, done = 4, finishedAt = null, activeMs = 99_000L),
                entry(id = 4, total = 5, done = 5, mode = EnhancementMode.LOCAL, activeMs = 0L),
                // Nothing enhanced: no line for the mode.
                entry(id = 5, total = 5, done = 0, mode = 9, activeMs = 0L),
            ),
        )

        summaries shouldBe listOf(
            HistoryModeSummary(EnhancementMode.REMOTE, pages = 70, avgMsPerPage = 277_000L / 66),
            HistoryModeSummary(EnhancementMode.LOCAL, pages = 5, avgMsPerPage = null),
        )
    }
}
