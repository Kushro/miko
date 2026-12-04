package tachiyomi.domain.upscale

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.upscale.model.UpscaleHistoryConfig
import tachiyomi.domain.upscale.model.UpscaleHistoryCounts
import tachiyomi.domain.upscale.model.UpscaleHistoryEntry
import tachiyomi.domain.upscale.model.UpscaleHistoryOrigin
import tachiyomi.domain.upscale.model.UpscaleHistoryStats
import tachiyomi.domain.upscale.model.shouldContinueSession
import tachiyomi.domain.upscale.model.upscaleHistoryMinStartedAt
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

/** MIKO — R2.4: image-enhancement history rules (design 2.4.4). */
class UpscaleHistoryTest {

    private fun row(
        id: Long = 1L,
        chapterId: Long = 10L,
        origin: Int = UpscaleHistoryOrigin.READER,
        mode: Int = 3,
        model: String? = "10.0.0.2:8282",
        done: Int = 18,
        failed: Int = 0,
        skipped: Int = 0,
        startedAt: Long = 0L,
        updatedAt: Long = startedAt,
        finishedAt: Long? = startedAt + 72_000L,
        activeMs: Long = (finishedAt ?: updatedAt) - startedAt,
    ) = UpscaleHistoryEntry(
        id = id,
        chapterId = chapterId,
        mangaId = 1L,
        mangaTitle = "Nano Machine",
        chapterName = "Ch. 335",
        origin = origin,
        mode = mode,
        model = model,
        counts = UpscaleHistoryCounts(total = 18, done = done, failed = failed, skipped = skipped),
        activeMs = activeMs,
        startedAt = startedAt,
        updatedAt = updatedAt,
        finishedAt = finishedAt,
        lastError = null,
    )

    // --- continuing a session ---

    @Test
    fun `reopening within 30 minutes with the same settings continues the row`() {
        val previous = row(finishedAt = 1_000L)
        val now = 1_000L + 29.minutes.inWholeMilliseconds
        shouldContinueSession(previous, 10L, UpscaleHistoryOrigin.READER, 3, "10.0.0.2:8282", now) shouldBe true
    }

    @Test
    fun `30 minutes or more later is a new row`() {
        val previous = row(finishedAt = 1_000L)
        val now = 1_000L + UpscaleHistoryConfig.REUSE_WINDOW_MILLIS
        shouldContinueSession(previous, 10L, UpscaleHistoryOrigin.READER, 3, "10.0.0.2:8282", now) shouldBe false
    }

    @Test
    fun `other settings, chapter or origin are a new row`() {
        val previous = row(finishedAt = 1_000L)
        shouldContinueSession(previous, 10L, UpscaleHistoryOrigin.READER, 2, "Real-CUGAN SE", 2_000L) shouldBe false
        shouldContinueSession(previous, 10L, UpscaleHistoryOrigin.READER, 3, "10.0.0.3:8282", 2_000L) shouldBe false
        shouldContinueSession(previous, 11L, UpscaleHistoryOrigin.READER, 3, "10.0.0.2:8282", 2_000L) shouldBe false
        shouldContinueSession(previous, 10L, UpscaleHistoryOrigin.DOWNLOAD, 3, "10.0.0.2:8282", 2_000L) shouldBe false
        shouldContinueSession(null, 10L, UpscaleHistoryOrigin.READER, 3, "10.0.0.2:8282", 2_000L) shouldBe false
    }

    @Test
    fun `an open row is always continued`() {
        val now = 10.days.inWholeMilliseconds
        shouldContinueSession(row(finishedAt = null), 10L, UpscaleHistoryOrigin.READER, 3, "10.0.0.2:8282", now) shouldBe true
    }

    // --- pruning ---

    @Test
    fun `rows older than 30 days fall outside the window`() {
        val now = 100.days.inWholeMilliseconds
        upscaleHistoryMinStartedAt(now) shouldBe 70.days.inWholeMilliseconds
        UpscaleHistoryConfig.MAX_ENTRIES shouldBe 100L
    }

    // --- duration and stats ---

    @Test
    fun `duration is the active time, not the wall time the row spans`() {
        // A row continued after 20 minutes of reading: 2.5 min of work, not 20.
        row(startedAt = 0L, finishedAt = 20.minutes.inWholeMilliseconds, activeMs = 150_000L).durationMs shouldBe 150_000L
        row(startedAt = 1_000L, updatedAt = 11_000L, finishedAt = null, activeMs = 4_000L).durationMs shouldBe 4_000L
        row(activeMs = -5L).durationMs shouldBe 0L
    }

    @Test
    fun `the time per page averages active time only`() {
        val stats = UpscaleHistoryStats.from(
            listOf(
                // 13 pages in 2.5 min of work, inside a row that spans 20 min.
                row(id = 1, done = 13, startedAt = 0L, finishedAt = 20.minutes.inWholeMilliseconds, activeMs = 130_000L),
                // No active time recorded: says nothing about the time per page.
                row(id = 2, done = 5, startedAt = 0L, finishedAt = 60_000L, activeMs = 0L),
            ),
        )
        stats.avgMsPerPage shouldBe 10_000L
        stats.pagesDone shouldBe 18
    }

    @Test
    fun `stats add up the same rows the history lists`() {
        val stats = UpscaleHistoryStats.from(
            listOf(
                row(id = 1, mode = 3, done = 18, startedAt = 0L, finishedAt = 36_000L),
                row(id = 2, mode = 2, done = 10, failed = 2, skipped = 1, startedAt = 0L, finishedAt = 20_000L),
                // Still open: counted, but its time is not averaged.
                row(id = 3, mode = 3, done = 4, startedAt = 0L, updatedAt = 99_000L, finishedAt = null),
            ),
        )
        stats.sessions shouldBe 3
        stats.pagesDone shouldBe 32
        stats.pagesOnServer shouldBe 22
        stats.pagesOnDevice shouldBe 10
        stats.pagesFailed shouldBe 2
        stats.pagesSkipped shouldBe 1
        stats.avgMsPerPage shouldBe 2_000L
    }

    @Test
    fun `no rows, empty stats`() {
        UpscaleHistoryStats.from(emptyList()) shouldBe UpscaleHistoryStats.EMPTY
        UpscaleHistoryStats.EMPTY.avgMsPerPage shouldBe null
    }
}
