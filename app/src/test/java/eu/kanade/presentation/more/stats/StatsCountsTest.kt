package eu.kanade.presentation.more.stats

import eu.kanade.presentation.more.stats.data.StatsCounts
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R4.4 (STA-01): "Started" counts opened titles, "With downloads" partial ones. */
class StatsCountsTest {

    @Test
    fun `an opened title is started before any chapter is marked read`() {
        StatsCounts.isStarted(readCount = 0, lastRead = 1_700_000_000_000) shouldBe true
        StatsCounts.isStarted(readCount = 2, lastRead = 0) shouldBe true
        StatsCounts.isStarted(readCount = 0, lastRead = 0) shouldBe false
    }

    @Test
    fun `one downloaded chapter is enough`() {
        StatsCounts.hasDownloads(1) shouldBe true
        StatsCounts.hasDownloads(0) shouldBe false
    }
}
