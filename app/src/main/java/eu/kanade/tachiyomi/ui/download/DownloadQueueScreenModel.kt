package eu.kanade.tachiyomi.ui.download

import android.app.Application
import android.content.Context
import android.view.MenuItem
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.domain.download.interactor.DownloadLibraryUnreadChapters
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.download.CompletedDownload
import eu.kanade.tachiyomi.data.download.CompletedDownloads
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.download.completedToday
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.databinding.DownloadListBinding
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.util.system.toast
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadUpscaleProgress
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.i18n.miko.MKMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.ZoneId

class DownloadQueueScreenModel(
    private val downloadManager: DownloadManager = Injekt.get(),
    // KMK -->
    private val navigator: Navigator? = null,
    // KMK <--
    // MIKO -->
    private val context: Context = Injekt.get<Application>(),
    private val downloadLibraryUnreadChapters: DownloadLibraryUnreadChapters = Injekt.get(),
    // MIKO <--
) : ScreenModel {

    private val _state = MutableStateFlow(emptyList<DownloadHeaderItem>())
    val state = _state.asStateFlow()

    // MIKO -->
    private val _dialog = MutableStateFlow<Dialog?>(null)
    val dialog = _dialog.asStateFlow()

    sealed interface Dialog {
        data class ConfirmLibraryUnread(val seriesCount: Int) : Dialog
    }

    /** R4.4 (DL-10): a cancel the snackbar can undo; [before] is the queue as it was. */
    class CancelledBatch(
        val cancelled: List<Download>,
        val before: List<Download>,
        val wasRunning: Boolean,
    )

    private val _cancelled = MutableSharedFlow<CancelledBatch>(extraBufferCapacity = 1)
    val cancelled = _cancelled.asSharedFlow()

    /** F-29 (§3.7): chapters the downloader finished today, newest first. */
    val completedTodayState: StateFlow<ImmutableList<CompletedDownload>> = CompletedDownloads.entries
        .map(::completedTodayNow)
        .stateIn(
            screenModelScope,
            SharingStarted.WhileSubscribed(5000),
            completedTodayNow(CompletedDownloads.entries.value),
        )

    private fun completedTodayNow(entries: List<CompletedDownload>): ImmutableList<CompletedDownload> =
        completedToday(entries, System.currentTimeMillis(), ZoneId.systemDefault()).toImmutableList()
    // MIKO <--

    lateinit var controllerBinding: DownloadListBinding

    /**
     * Adapter containing the active downloads.
     */
    var adapter: DownloadAdapter? = null

    /**
     * Map of jobs for active downloads.
     */
    private val progressJobs = mutableMapOf<Download, Job>()

    val listener = object : DownloadAdapter.DownloadItemListener {
        /**
         * Called when an item is released from a drag.
         *
         * @param position The position of the released item.
         */
        override fun onItemReleased(position: Int) {
            val adapter = adapter ?: return
            val downloads = adapter.headerItems.flatMap { header ->
                adapter.getSectionItems(header).map { item ->
                    (item as DownloadItem).download
                }
            }
            reorder(downloads)
        }

        /**
         * Called when the menu item of a download is pressed
         *
         * @param position The position of the item
         * @param menuItem The menu Item pressed
         */
        override fun onMenuItemClick(position: Int, menuItem: MenuItem) {
            val item = adapter?.getItem(position) ?: return
            if (item is DownloadItem) {
                when (menuItem.itemId) {
                    R.id.move_to_top, R.id.move_to_bottom -> {
                        val headerItems = adapter?.headerItems ?: return
                        val newDownloads = mutableListOf<Download>()
                        headerItems.forEach { headerItem ->
                            headerItem as DownloadHeaderItem
                            if (headerItem == item.header) {
                                headerItem.removeSubItem(item)
                                if (menuItem.itemId == R.id.move_to_top) {
                                    headerItem.addSubItem(0, item)
                                } else {
                                    headerItem.addSubItem(item)
                                }
                            }
                            newDownloads.addAll(headerItem.subItems.map { it.download })
                        }
                        reorder(newDownloads)
                    }
                    R.id.move_to_top_series, R.id.move_to_bottom_series -> {
                        val (selectedSeries, otherSeries) = adapter?.currentItems
                            ?.filterIsInstance<DownloadItem>()
                            ?.map(DownloadItem::download)
                            ?.partition { item.download.manga.id == it.manga.id }
                            ?: Pair(emptyList(), emptyList())
                        if (menuItem.itemId == R.id.move_to_top_series) {
                            reorder(selectedSeries + otherSeries)
                        } else {
                            reorder(otherSeries + selectedSeries)
                        }
                    }
                    R.id.cancel_download -> {
                        // MIKO --> R4.4: with "Undo"
                        cancelWithUndo(listOf(item.download))
                        // MIKO <--
                    }
                    R.id.cancel_series -> {
                        val allDownloadsForSeries = adapter?.currentItems
                            ?.filterIsInstance<DownloadItem>()
                            ?.filter { item.download.manga.id == it.download.manga.id }
                            ?.map(DownloadItem::download)
                        if (!allDownloadsForSeries.isNullOrEmpty()) {
                            // MIKO --> R4.4: with "Undo"
                            cancelWithUndo(allDownloadsForSeries)
                            // MIKO <--
                        }
                    }
                    // KMK -->
                    R.id.show_manga -> {
                        val mangaId = item.download.manga.id
                        showManga(mangaId = mangaId)
                    }
                    // KMK <--
                }
            }
        }
    }

    init {
        screenModelScope.launch {
            downloadManager.queueState
                .map { downloads ->
                    downloads
                        .groupBy { it.source }
                        .map { entry ->
                            DownloadHeaderItem(entry.key.id, entry.key.name, entry.value.size).apply {
                                addSubItems(0, entry.value.map { DownloadItem(it, this) })
                            }
                        }
                }
                .collect { newList -> _state.update { newList } }
        }
        // MIKO --> R2.5: the enhancer's progress moves the phase text of enhanced downloads
        screenModelScope.launch {
            DownloadUpscaleProgress.phases().collect { phases -> phases.keys.forEach(::refreshPhase) }
        }
        // MIKO <--
    }

    // MIKO --> R2.5
    private fun refreshPhase(chapterId: Long) {
        if (!::controllerBinding.isInitialized) return
        (controllerBinding.root.findViewHolderForItemId(chapterId) as? DownloadHolder)?.notifyDownloadedPages()
    }
    // MIKO <--

    override fun onDispose() {
        for (job in progressJobs.values) {
            job.cancel()
        }
        progressJobs.clear()
        adapter = null
    }

    val isDownloaderRunning = downloadManager.isDownloaderRunning
        .stateIn(
            screenModelScope,
            SharingStarted.WhileSubscribed(5000),
            // MIKO --> R4.4: start from the real state, so the paused banner doesn't flash on open
            downloadManager.isRunning,
            // MIKO <--
        )

    fun getDownloadStatusFlow() = downloadManager.statusFlow()
    fun getDownloadProgressFlow() = downloadManager.progressFlow()

    fun startDownloads() {
        // MIKO --> manual start from the queue screen: bypass charging/off-peak this once
        downloadManager.startDownloads(force = true)
        // MIKO <--
    }

    // MIKO -->
    /** Opens the confirmation for "Download all unread chapters in library". */
    fun showLibraryUnreadDialog() {
        screenModelScope.launchNonCancellable {
            val seriesCount = downloadLibraryUnreadChapters.libraryCount()
            if (seriesCount == 0) {
                withUIContext { context.toast(MKMR.strings.download_library_unread_nothing) }
                return@launchNonCancellable
            }
            _dialog.update { Dialog.ConfirmLibraryUnread(seriesCount) }
        }
    }

    fun dismissDialog() {
        _dialog.update { null }
    }

    /** Queues every unread, not-yet-downloaded chapter of every library entry. */
    fun downloadLibraryUnread() {
        dismissDialog()
        screenModelScope.launchNonCancellable {
            val queued = downloadLibraryUnreadChapters.await()
            withUIContext {
                if (queued > 0) {
                    context.toast(context.stringResource(MKMR.strings.download_library_unread_queued, queued))
                } else {
                    context.toast(MKMR.strings.download_library_unread_nothing)
                }
            }
        }
    }
    // MIKO <--

    fun pauseDownloads() {
        downloadManager.pauseDownloads()
    }

    fun clearQueue() {
        // MIKO --> R4.4: "Cancel all" can be undone too
        val batch = CancelledBatch(
            cancelled = downloadManager.queueState.value,
            before = downloadManager.queueState.value,
            wasRunning = downloadManager.isRunning,
        )
        // MIKO <--
        downloadManager.clearQueue()
        // MIKO -->
        if (batch.cancelled.isNotEmpty()) _cancelled.tryEmit(batch)
        // MIKO <--
    }

    // MIKO -->
    /** Cancels [downloads] and offers "Undo"; partial pages stay on disk, so undo resumes them. */
    fun cancelWithUndo(downloads: List<Download>) {
        val batch = CancelledBatch(
            cancelled = downloads,
            before = downloadManager.queueState.value,
            wasRunning = downloadManager.isRunning,
        )
        cancel(downloads)
        _cancelled.tryEmit(batch)
    }

    /** Puts a cancelled batch back in its old place in the queue (see [restoreQueueOrder]). */
    fun undoCancel(batch: CancelledBatch) {
        val restored = restoreQueueOrder(batch.before, downloadManager.queueState.value, batch.cancelled)
        if (restored.isEmpty()) return
        downloadManager.reorderQueue(restored)
        if (batch.wasRunning && !downloadManager.isRunning) startDownloads()
    }
    // MIKO <--

    fun reorder(downloads: List<Download>) {
        downloadManager.reorderQueue(downloads)
    }

    fun cancel(downloads: List<Download>) {
        downloadManager.cancelQueuedDownloads(downloads)
    }

    // KMK -->
    fun showManga(mangaId: Long) {
        navigator?.push(MangaScreen(mangaId))
    }
    // KMK <--

    fun <R : Comparable<R>> reorderQueue(selector: (DownloadItem) -> R, reverse: Boolean = false) {
        val adapter = adapter ?: return
        val newDownloads = mutableListOf<Download>()
        adapter.headerItems.forEach { headerItem ->
            headerItem as DownloadHeaderItem
            headerItem.subItems = headerItem.subItems.sortedBy(selector).toMutableList().apply {
                if (reverse) {
                    reverse()
                }
            }
            newDownloads.addAll(headerItem.subItems.map { it.download })
        }
        reorder(newDownloads)
    }

    /**
     * Called when the status of a download changes.
     *
     * @param download the download whose status has changed.
     */
    fun onStatusChange(download: Download) {
        when (download.status) {
            Download.State.DOWNLOADING -> {
                launchProgressJob(download)
                // Initial update of the downloaded pages
                onUpdateDownloadedPages(download)
            }
            Download.State.DOWNLOADED -> {
                cancelProgressJob(download)
                onUpdateProgress(download)
                onUpdateDownloadedPages(download)
            }
            Download.State.ERROR -> cancelProgressJob(download)
            else -> {
                /* unused */
            }
        }
    }

    /**
     * Observe the progress of a download and notify the view.
     *
     * @param download the download to observe its progress.
     */
    private fun launchProgressJob(download: Download) {
        val job = screenModelScope.launch {
            while (download.pages == null) {
                delay(50)
            }

            val progressFlows = download.pages!!.map(Page::progressFlow)
            combine(progressFlows, Array<Int>::sum)
                .distinctUntilChanged()
                .debounce(50)
                .collectLatest {
                    onUpdateProgress(download)
                }
        }

        // Avoid leaking jobs
        progressJobs.remove(download)?.cancel()

        progressJobs[download] = job
    }

    /**
     * Unsubscribes the given download from the progress subscriptions.
     *
     * @param download the download to unsubscribe.
     */
    private fun cancelProgressJob(download: Download) {
        progressJobs.remove(download)?.cancel()
    }

    /**
     * Called when the progress of a download changes.
     *
     * @param download the download whose progress has changed.
     */
    private fun onUpdateProgress(download: Download) {
        getHolder(download)?.notifyProgress()
    }

    /**
     * Called when a page of a download is downloaded.
     *
     * @param download the download whose page has been downloaded.
     */
    fun onUpdateDownloadedPages(download: Download) {
        getHolder(download)?.notifyDownloadedPages()
    }

    /**
     * Returns the holder for the given download.
     *
     * @param download the download to find.
     * @return the holder of the download or null if it's not bound.
     */
    private fun getHolder(download: Download): DownloadHolder? {
        return controllerBinding.root.findViewHolderForItemId(download.chapter.id) as? DownloadHolder
    }
}
