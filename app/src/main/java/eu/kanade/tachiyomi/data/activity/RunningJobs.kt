package eu.kanade.tachiyomi.data.activity

import android.content.Context
import eu.kanade.presentation.activity.DownloadRunCounter
import eu.kanade.presentation.activity.JobDetail
import eu.kanade.presentation.activity.JobProgress
import eu.kanade.presentation.activity.RunningJob
import eu.kanade.presentation.activity.RunningJobKind
import eu.kanade.presentation.activity.orderRunningJobs
import eu.kanade.tachiyomi.data.LibraryUpdateStatus
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.library.LibraryUpdateJob
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadEnhancePhase
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadUpscaleProgress
import exh.recs.batch.RankedSearchResults
import exh.recs.batch.RecommendationSearchHelper
import exh.recs.batch.SearchStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import uy.kohesive.injekt.injectLazy

// MIKO -->
/**
 * F-04 (proposal §2.2.5 b–c): the long jobs that already exist, as the rows of Activity's
 * "In progress" section and the status dot on More. Nothing here runs a job: it reads the state
 * each job already publishes and calls the pause / resume / cancel each one already has.
 *
 * - Recommendation search: the library tab's [RecommendationSearchHelper], attached once by the
 *   tab ([attachRecommendations]); pause holds it between titles.
 * - Library update: [LibraryUpdateStatus] plus the "12 of 40" count its notifier reports
 *   ([onLibraryUpdateProgress]); cancel stops the worker.
 * - Downloads: the download queue; pause, resume and cancel are the queue's own.
 * - Enhancement of downloaded chapters: [DownloadUpscaleProgress]; it follows its download.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RunningJobs(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val downloadManager: DownloadManager by injectLazy()
    private val libraryUpdateStatus: LibraryUpdateStatus by injectLazy()

    private val recommendationHelper = MutableStateFlow<RecommendationSearchHelper?>(null)
    private var cancelRecommendation: (() -> Unit)? = null
    private val libraryUpdateProgress = MutableStateFlow<JobProgress?>(null)

    /** Called by the library tab with its helper; the helper lives as long as the tab. */
    fun attachRecommendations(helper: RecommendationSearchHelper, cancel: () -> Unit) {
        cancelRecommendation = cancel
        recommendationHelper.value = helper
        startNotifications()
    }

    private val notifier by lazy { RunningJobsNotifier(context) }

    @Volatile
    private var notifying = false

    /**
     * Batch E (§2.2.5 d): the search gets a notification with "Pause" and "Cancel" while it runs,
     * so it can be followed and stopped from outside the app. Started once, for the process.
     */
    @Synchronized
    private fun startNotifications() {
        if (notifying) return
        notifying = true
        scope.launch {
            recommendationJob().distinctUntilChanged().collect { notifier.update(it) }
        }
    }

    /** Called by the library update notifier each time it shows "current of total". */
    fun onLibraryUpdateProgress(current: Int, total: Int) {
        libraryUpdateProgress.value = JobProgress(current, total)
    }

    val jobs: StateFlow<List<RunningJob>> by lazy {
        combine(recommendationJob(), libraryUpdateJob(), downloadJob(), enhancementJob()) { a, b, c, d ->
            orderRunningJobs(listOfNotNull(a, b, c, d))
        }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())
    }

    /** True while at least one job runs or waits: the dot on More. */
    val hasJobs: StateFlow<Boolean> by lazy {
        jobs.map { it.isNotEmpty() }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)
    }

    fun pause(kind: RunningJobKind) {
        when (kind) {
            RunningJobKind.RECOMMENDATIONS -> recommendationHelper.value?.paused?.value = true
            RunningJobKind.DOWNLOADS -> downloadManager.pauseDownloads()
            else -> Unit
        }
    }

    fun resume(kind: RunningJobKind) {
        when (kind) {
            RunningJobKind.RECOMMENDATIONS -> recommendationHelper.value?.paused?.value = false
            // A manual start, like the queue screen's button.
            RunningJobKind.DOWNLOADS -> downloadManager.startDownloads(force = true)
            else -> Unit
        }
    }

    fun cancel(kind: RunningJobKind) {
        when (kind) {
            RunningJobKind.RECOMMENDATIONS -> {
                val helper = recommendationHelper.value ?: return
                cancelRecommendation?.invoke()
                helper.paused.value = false
                helper.status.value = SearchStatus.Idle
            }
            RunningJobKind.DOWNLOADS -> downloadManager.clearQueue()
            RunningJobKind.LIBRARY_UPDATE -> scope.launch {
                try {
                    LibraryUpdateJob.stop(context)
                } catch (e: Exception) {
                    logcat(LogPriority.WARN, e) { "Could not stop the library update" }
                }
            }
            RunningJobKind.ENHANCEMENT -> Unit
        }
    }

    /** The results of a finished recommendation search, once; the job leaves the list. */
    fun takeRecommendationResults(): List<RankedSearchResults>? {
        val helper = recommendationHelper.value ?: return null
        val finished = helper.status.value as? SearchStatus.Finished.WithResults ?: return null
        helper.status.value = SearchStatus.Idle
        return finished.results
    }

    private fun recommendationJob(): Flow<RunningJob?> = recommendationHelper.flatMapLatest { helper ->
        helper ?: return@flatMapLatest flowOf(null)
        combine(helper.status, helper.paused) { status, paused -> recommendationRow(status, paused) }
    }

    private fun libraryUpdateJob(): Flow<RunningJob?> = combine(
        libraryUpdateStatus.isRunning.onEach { running -> if (!running) libraryUpdateProgress.value = null },
        libraryUpdateProgress,
    ) { running, progress ->
        if (!running) {
            null
        } else {
            RunningJob(
                kind = RunningJobKind.LIBRARY_UPDATE,
                progress = progress?.takeIf { it.total > 0 },
                detail = null,
                canCancel = true,
            )
        }
    }

    private fun downloadJob(): Flow<RunningJob?> {
        val queue = downloadManager.queueState
        val counter = queue.map { it.size }.scan(DownloadRunCounter()) { counter, size -> counter.next(size) }
        return combine(queue, counter, downloadManager.isDownloaderRunning) { downloads, run, running ->
            val current = downloads.firstOrNull() ?: return@combine null
            RunningJob(
                kind = RunningJobKind.DOWNLOADS,
                progress = run.progress,
                detail = JobDetail.Chapter(current.manga.title, current.chapter.name),
                paused = !running,
                canPause = true,
                canCancel = true,
            )
        }
    }

    private fun enhancementJob(): Flow<RunningJob?> = DownloadUpscaleProgress.activity().map { list ->
        list.firstNotNullOfOrNull { activity ->
            val phase = activity.phase as? DownloadEnhancePhase.Enhancing ?: return@firstNotNullOfOrNull null
            RunningJob(
                kind = RunningJobKind.ENHANCEMENT,
                progress = JobProgress(phase.finished, phase.total),
                detail = JobDetail.Chapter(activity.mangaTitle, activity.chapterName),
            )
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/** Pure: the "In progress" row of a recommendation search, or null when nothing is running. */
internal fun recommendationRow(status: SearchStatus, paused: Boolean): RunningJob? = when (status) {
    SearchStatus.Initializing -> RunningJob(
        kind = RunningJobKind.RECOMMENDATIONS,
        progress = null,
        detail = null,
        canCancel = true,
    )
    is SearchStatus.Processing -> RunningJob(
        kind = RunningJobKind.RECOMMENDATIONS,
        progress = JobProgress(status.current, status.total),
        detail = JobDetail.Item(status.manga.title),
        paused = paused,
        canPause = true,
        canCancel = true,
    )
    is SearchStatus.Finished.WithResults -> RunningJob(
        kind = RunningJobKind.RECOMMENDATIONS,
        progress = null,
        detail = null,
        ready = true,
    )
    else -> null
}
// MIKO <--
