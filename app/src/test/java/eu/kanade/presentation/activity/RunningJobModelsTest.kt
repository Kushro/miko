package eu.kanade.presentation.activity

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — F-04: the counting and the buttons of Activity's "In progress" rows. */
class RunningJobModelsTest {

    @Test
    fun `a download run counts what left the queue, including chapters added on the way`() {
        var counter = DownloadRunCounter()
        counter = counter.next(40)
        counter.progress shouldBe JobProgress(0, 40)
        counter = counter.next(28)
        counter.progress shouldBe JobProgress(12, 40)
        // Five more chapters queued mid-run: the total grows, the done count stays.
        counter = counter.next(33)
        counter.progress shouldBe JobProgress(12, 45)
        counter = counter.next(0)
        counter.progress shouldBe null
        counter.next(3).progress shouldBe JobProgress(0, 3)
    }

    @Test
    fun `progress fraction stays within 0 and 1`() {
        JobProgress(1, 2).fraction shouldBe 0.5f
        JobProgress(5, 2).fraction shouldBe 1f
        JobProgress(0, 0).fraction shouldBe 0f
    }

    @Test
    fun `buttons are pause or resume, then cancel, and a ready job only views`() {
        val running = RunningJob(RunningJobKind.RECOMMENDATIONS, null, null, canPause = true, canCancel = true)
        running.actions() shouldContainExactly listOf(JobAction.PAUSE, JobAction.CANCEL)
        running.copy(paused = true).actions() shouldContainExactly listOf(JobAction.RESUME, JobAction.CANCEL)
        RunningJob(RunningJobKind.LIBRARY_UPDATE, null, null, canCancel = true).actions() shouldContainExactly
            listOf(JobAction.CANCEL)
        RunningJob(RunningJobKind.ENHANCEMENT, null, null).actions() shouldBe emptyList()
        running.copy(ready = true).actions() shouldContainExactly listOf(JobAction.VIEW)
    }

    @Test
    fun `rows keep a stable order whatever order the jobs arrive in`() {
        val jobs = listOf(
            RunningJob(RunningJobKind.ENHANCEMENT, null, null),
            RunningJob(RunningJobKind.RECOMMENDATIONS, null, null),
            RunningJob(RunningJobKind.DOWNLOADS, null, null),
        )
        orderRunningJobs(jobs).map { it.kind } shouldContainExactly listOf(
            RunningJobKind.RECOMMENDATIONS,
            RunningJobKind.DOWNLOADS,
            RunningJobKind.ENHANCEMENT,
        )
    }
}
