package eu.kanade.tachiyomi.data.activity

import eu.kanade.presentation.activity.JobDetail
import eu.kanade.presentation.activity.JobProgress
import eu.kanade.presentation.activity.RunningJobKind
import eu.kanade.tachiyomi.source.model.SManga
import exh.recs.batch.SearchStatus
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — F-04: the "In progress" row of a recommendation search, per search status. */
class RecommendationRowTest {

    @Test
    fun `processing shows the count, the title and pause and cancel`() {
        val manga = SManga.create().apply { title = "K - Return of Kings" }
        val row = recommendationRow(SearchStatus.Processing(manga, current = 1, total = 2), paused = false)!!

        row.kind shouldBe RunningJobKind.RECOMMENDATIONS
        row.progress shouldBe JobProgress(1, 2)
        row.detail shouldBe JobDetail.Item("K - Return of Kings")
        row.canPause shouldBe true
        row.canCancel shouldBe true
        recommendationRow(SearchStatus.Processing(manga, 1, 2), paused = true)!!.paused shouldBe true
    }

    @Test
    fun `starting has no count yet, and finished results wait to be viewed`() {
        recommendationRow(SearchStatus.Initializing, paused = false)!!.progress shouldBe null
        recommendationRow(SearchStatus.Finished.WithResults(emptyList()), paused = false)!!.ready shouldBe true
    }

    @Test
    fun `nothing running means no row`() {
        recommendationRow(SearchStatus.Idle, paused = false) shouldBe null
        recommendationRow(SearchStatus.Cancelling, paused = false) shouldBe null
        recommendationRow(SearchStatus.Finished.WithoutResults, paused = false) shouldBe null
        recommendationRow(SearchStatus.Error("x"), paused = false) shouldBe null
    }
}
