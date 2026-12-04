package eu.kanade.presentation.activity

import androidx.compose.runtime.Immutable

// MIKO — the "In progress" section of Activity (F-04, proposal §2.2.5 b): the long jobs that
// already exist (recommendation search, library update, downloads, enhancement of downloaded
// chapters) as one row each. Independent of Android so the counting is unit-tested.
// See docs/features/library/en.md ("Activity screen").

enum class RunningJobKind {
    RECOMMENDATIONS,
    LIBRARY_UPDATE,
    DOWNLOADS,
    ENHANCEMENT,
}

/** "12 of 40": [done] never exceeds [total]. */
@Immutable
data class JobProgress(val done: Int, val total: Int) {
    val fraction: Float get() = if (total <= 0) 0f else done.coerceIn(0, total).toFloat() / total
}

/** What the row says next to the count. */
@Immutable
sealed interface JobDetail {
    /** A title or chapter name: "K - Return of Kings". */
    data class Item(val name: String) : JobDetail

    /** Downloaded chapter being enhanced: "Overgeared · Chapter 12". */
    data class Chapter(val mangaTitle: String, val chapterName: String) : JobDetail
}

/**
 * One row of "In progress". [progress] is null while the total is not known yet (the bar is then
 * indeterminate). [ready] is a finished job whose result waits to be opened (recommendations).
 */
@Immutable
data class RunningJob(
    val kind: RunningJobKind,
    val progress: JobProgress?,
    val detail: JobDetail?,
    val paused: Boolean = false,
    val canPause: Boolean = false,
    val canCancel: Boolean = false,
    val ready: Boolean = false,
)

/** Rows in a stable order: what the user started first, then the background work. */
fun orderRunningJobs(jobs: List<RunningJob>): List<RunningJob> = jobs.sortedBy { it.kind.ordinal }

/**
 * Counts a download run. The queue only holds what is left, so the total is the queue's size when
 * the run started plus anything added since; it resets once the queue is empty.
 */
@Immutable
data class DownloadRunCounter(val total: Int = 0, val remaining: Int = 0) {

    fun next(remainingNow: Int): DownloadRunCounter = when {
        remainingNow <= 0 -> DownloadRunCounter()
        remainingNow > remaining -> DownloadRunCounter(total + (remainingNow - remaining), remainingNow)
        else -> copy(remaining = remainingNow)
    }

    val progress: JobProgress? get() = if (total <= 0) null else JobProgress(total - remaining, total)
}

/** The labelled buttons of an "In progress" row. */
enum class JobAction { PAUSE, RESUME, CANCEL, VIEW }

/** Buttons of [job], in order: "Pause"/"Resume" then "Cancel"; a ready job only has "View". */
fun RunningJob.actions(): List<JobAction> = when {
    ready -> listOf(JobAction.VIEW)
    else -> buildList {
        if (canPause) add(if (paused) JobAction.RESUME else JobAction.PAUSE)
        if (canCancel) add(JobAction.CANCEL)
    }
}
