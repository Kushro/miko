// MIKO --> Link: database and download changes turned into WebSocket events.
package eu.kanade.tachiyomi.link.backend

import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.link.LinkPreferences
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.link.api.LinkEvent
import java.util.concurrent.ConcurrentHashMap

/**
 * Backend events (api.md, "WebSocket"). Every source is debounced or batched so a bulk edit of a
 * thousand titles is one `library.changed`, and download progress is at most two events per
 * second per chapter. Events carry ids only; titles hidden by the hidden-categories rule are left
 * out. Collect [flow] once and share it (the backend does).
 */
@OptIn(FlowPreview::class)
class LinkEvents(
    private val getLibraryManga: GetLibraryManga,
    private val getCategories: GetCategories,
    private val getHistory: GetHistory,
    private val downloadManager: DownloadManager,
    private val linkPreferences: LinkPreferences,
    private val basePreferences: BasePreferences,
    private val libraryPreferences: LibraryPreferences,
    private val readerPreferences: ReaderPreferences,
    private val sourcePreferences: SourcePreferences,
    private val sourceManager: SourceManager,
) {

    /**
     * The last library the event stream saw (null until it runs). Cheap reads that tolerate a
     * debounce of staleness, such as the duplicate cards, use it instead of re-running the view.
     */
    @Volatile
    var latestLibrary: List<LibraryManga>? = null
        private set

    /** Events the backend raises itself (progress saved by a browser, a refreshed title). */
    private val local = MutableSharedFlow<LinkEvent>(extraBufferCapacity = LOCAL_BUFFER)

    /** Library titles the web may not see, refreshed by the library stream. */
    @Volatile
    private var hiddenMangaIds: Set<Long> = emptySet()

    /** Progress a browser just saved, so the history stream does not echo it as the phone's. */
    private val browserWrites = ConcurrentHashMap<Long, ProgressKey>()

    private data class ProgressKey(val page: Long, val read: Boolean)

    fun emit(event: LinkEvent) {
        local.tryEmit(event)
    }

    /** Called before a browser's progress is written; see [browserWrites]. */
    fun rememberBrowserProgress(chapterId: Long, page: Int, read: Boolean) {
        browserWrites[chapterId] = ProgressKey(page.toLong(), read)
    }

    fun flow(): Flow<LinkEvent> = merge(
        local,
        libraryEvents(),
        categoryEvents(),
        phoneProgressEvents(),
        downloadQueueEvents(),
        downloadProgressEvents(),
        settingsEvents(),
        sourcesEvents(),
    )
        // One add, refresh or bulk edit is at most one event per title.
        .conflateChanges(CONFLATE_MS)
        .flowOn(Dispatchers.IO)

    /** `library.changed` with the ids whose row changed (membership, counters, details). */
    private fun libraryEvents(): Flow<LinkEvent> = channelFlow {
        var previous: Map<Long, LibraryManga>? = null
        getLibraryManga.subscribe()
            .debounce(DEBOUNCE_MS)
            .collect { list ->
                val visibility = LinkLibraryVisibility(
                    showHidden = linkPreferences.showHiddenCategories().get(),
                    categories = getCategories.await(),
                )
                latestLibrary = list
                val current = list.associateBy { it.id }
                hiddenMangaIds = current.values
                    .filterNot { visibility.isMangaVisible(favorite = true, categoryIds = it.categories) }
                    .mapTo(mutableSetOf()) { it.id }
                val before = previous
                previous = current
                if (before == null) return@collect

                val changed = changedIds(before, current)
                    .filter { id ->
                        val wasVisible = before[id]?.let { visibility.isMangaVisible(true, it.categories) } ?: false
                        val isVisible = current[id]?.let { visibility.isMangaVisible(true, it.categories) } ?: false
                        wasVisible || isVisible
                    }
                if (changed.isEmpty()) return@collect
                send(LinkEvent.LibraryChanged(if (changed.size > MAX_IDS_PER_EVENT) emptyList() else changed))
                changed
                    .filter { id -> before[id]?.manga != current[id]?.manga && current[id] != null }
                    .takeIf { it.size <= MAX_MANGA_CHANGED }
                    ?.forEach { send(LinkEvent.MangaChanged(it)) }
            }
    }

    private fun categoryEvents(): Flow<LinkEvent> = getCategories.subscribe()
        .distinctUntilChanged()
        .drop(1)
        .debounce(DEBOUNCE_MS)
        .map { LinkEvent.CategoriesChanged }

    /**
     * `chapter.progress` from the phone's reader. The history query re-runs whenever a chapter row
     * changes, and the chapter being read is at its top; the most recent entries are diffed.
     */
    private fun phoneProgressEvents(): Flow<LinkEvent> = channelFlow {
        var previous: Map<Long, Triple<Long, Long, Boolean>>? = null
        getHistory.subscribe(query = "", unfinishedManga = null, unfinishedChapter = null, nonLibraryEntries = null)
            .debounce(DEBOUNCE_MS)
            .collect { history ->
                val current = history.take(RECENT_HISTORY).associate {
                    it.chapterId to Triple(it.mangaId, it.lastPageRead, it.read)
                }
                val before = previous
                previous = current
                if (before == null) return@collect
                current.forEach { (chapterId, state) ->
                    if (before[chapterId] == state) return@forEach
                    val (mangaId, page, read) = state
                    val fromBrowser = browserWrites[chapterId]
                    if (fromBrowser != null && fromBrowser == ProgressKey(page, read)) {
                        browserWrites.remove(chapterId)
                        return@forEach
                    }
                    if (mangaId in hiddenMangaIds) return@forEach
                    send(LinkEvent.ChapterProgress(mangaId, chapterId, page.toInt(), read, deviceId = null))
                }
            }
    }

    private fun downloadQueueEvents(): Flow<LinkEvent> = combine(
        downloadManager.queueState,
        downloadManager.isDownloaderRunning,
    ) { queue, running -> queue.map { it.chapter.id } to running }
        .distinctUntilChanged()
        .drop(1)
        .debounce(DEBOUNCE_MS)
        .map { (_, running) -> LinkEvent.DownloadQueueChanged(running) }

    /** At most one `download.progress` per chapter every [PROGRESS_INTERVAL_MS]: the latest state wins. */
    private fun downloadProgressEvents(): Flow<LinkEvent> = channelFlow {
        val pending = LinkedHashMap<Long, Download>()
        launch {
            merge(downloadManager.statusFlow(), downloadManager.progressFlow()).collect { download ->
                synchronized(pending) { pending[download.chapter.id] = download }
            }
        }
        while (isActive) {
            delay(PROGRESS_INTERVAL_MS)
            val batch = synchronized(pending) { pending.values.toList().also { pending.clear() } }
            batch.forEach { download ->
                if (download.manga.id in hiddenMangaIds) return@forEach
                send(
                    LinkEvent.DownloadProgress(
                        mangaId = download.manga.id,
                        chapterId = download.chapter.id,
                        state = downloadStateOf(download.status),
                        progress = download.progress.coerceIn(0, 100),
                    ),
                )
            }
        }
    }

    /** Any setting `WebSettingsDto` carries; the hidden-categories one also makes the web refetch the library. */
    private fun settingsEvents(): Flow<LinkEvent> = merge(
        linkPreferences.showHiddenCategories().changes().drop(1).map { },
        linkPreferences.saveProgress().changes().drop(1).map { },
        linkPreferences.updateTrackers().changes().drop(1).map { },
        linkPreferences.autoStopMinutes().changes().drop(1).map { },
        basePreferences.incognitoMode().changes().drop(1).map { },
        libraryPreferences.defaultCategory().changes().drop(1).map { },
        readerPreferences.defaultReadingMode().changes().drop(1).map { },
        readerPreferences.preloadSize().changes().drop(1).map { },
        sourcePreferences.showNsfwSource().changes().drop(1).map { },
    )
        .debounce(DEBOUNCE_MS)
        .map { LinkEvent.SettingsChanged }

    /**
     * `sources.changed`: presets and their members, the active preset, pins, enabled and disabled
     * sources, languages, the NSFW setting, the search filter, and installed sources.
     */
    private fun sourcesEvents(): Flow<LinkEvent> = merge(
        sourcePreferences.sourcesTabCategories().changes().drop(1).map { },
        sourcePreferences.sourcesTabSourcesInCategories().changes().drop(1).map { },
        sourcePreferences.activeSourcePreset().changes().drop(1).map { },
        sourcePreferences.pinnedSources().changes().drop(1).map { },
        sourcePreferences.disabledSources().changes().drop(1).map { },
        sourcePreferences.enabledLanguages().changes().drop(1).map { },
        sourcePreferences.showNsfwSource().changes().drop(1).map { },
        sourcePreferences.showAdultBuiltInSources().changes().drop(1).map { },
        sourcePreferences.globalSearchPinnedState().changes().drop(1).map { },
        sourceManager.sources.map { sources -> sources.map { it.id }.toSet() }.distinctUntilChanged().drop(1).map { },
    )
        .debounce(DEBOUNCE_MS)
        .map { LinkEvent.SourcesChanged }

    private companion object {
        const val CONFLATE_MS = 300L
        const val DEBOUNCE_MS = 300L
        const val PROGRESS_INTERVAL_MS = 500L
        const val LOCAL_BUFFER = 64
        const val RECENT_HISTORY = 10
        const val MAX_IDS_PER_EVENT = 500
        const val MAX_MANGA_CHANGED = 20
    }
}

/** Ids added, removed or changed between two library snapshots. */
internal fun changedIds(before: Map<Long, LibraryManga>, after: Map<Long, LibraryManga>): List<Long> =
    (before.keys + after.keys).filter { before[it] != after[it] }
// MIKO <--
