package eu.kanade.tachiyomi.util.waifu2x.progress

import android.app.Application
import android.os.SystemClock
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.ImageEnhancementCache
import eu.kanade.tachiyomi.util.waifu2x.RemoteUpscaler
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> R2.1
/** Which pages of a chapter the enhancement cache already holds for one configuration. */
data class UpscaleCacheScan(val done: Set<Int>, val skipped: Set<Int>)

/** The disk side of the store, replaceable in tests. */
interface UpscaleCacheProbe {
    fun scan(mangaId: Long, chapterId: Long, variants: List<String>, configHash: String): UpscaleCacheScan

    /** Calls [listener] after cache files are deleted: a chapter id, or null for "any chapter". */
    fun watchInvalidation(listener: (chapterId: Long?) -> Unit)
}

object ImageEnhancementCacheProbe : UpscaleCacheProbe {
    override fun scan(mangaId: Long, chapterId: Long, variants: List<String>, configHash: String): UpscaleCacheScan {
        ImageEnhancementCache.init(Injekt.get<Application>())
        val done = mutableSetOf<Int>()
        val skipped = mutableSetOf<Int>()
        variants.forEachIndexed { index, variant ->
            when {
                ImageEnhancementCache.isCached(mangaId, chapterId, index, configHash, variant) -> done += index
                ImageEnhancementCache.isSkipped(mangaId, chapterId, index, configHash, variant) -> skipped += index
            }
        }
        return UpscaleCacheScan(done, skipped)
    }

    override fun watchInvalidation(listener: (chapterId: Long?) -> Unit) {
        ImageEnhancementCache.onInvalidated = listener
    }
}

/**
 * Process-wide store of image-enhancement progress, one entry per chapter, fed by events the
 * enhancer queue, the remote upscaler (through the decoder and the batch worker) and the page
 * holders push. Every surface reads projections of [snapshot] (see `UpscaleProjections.kt`); none
 * of them polls the disk (C2-02). A singleton because the enhancer queue outlives the reader.
 *
 * Events for a chapter without an entry are dropped: only the reader (and, with R2.5, the
 * download enhancer) opens entries.
 */
class UpscaleProgressStore(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    private val cacheProbe: UpscaleCacheProbe = ImageEnhancementCacheProbe,
    /**
     * Batch F: asks the server's `/status`; true when it answers. While the state says
     * "Offline" it is asked every [OFFLINE_RECHECK_MS], so the header and the indicator leave
     * "Sin conexión" once the server is back even if no page is sent meanwhile.
     */
    private val serverProbe: suspend () -> Boolean = ::probeConfiguredServer,
) {
    private val state = MutableStateFlow(UpscaleProgressSnapshot())
    val snapshot: StateFlow<UpscaleProgressSnapshot> = state.asStateFlow()

    private val requeue = MutableSharedFlow<Long>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /**
     * Reader chapters whose cached pages went away (cache cleared, "Enhance again", another
     * model or server), sent once the new scan is applied: the reader queues them again from the
     * reading position at once, instead of on the next page change.
     */
    val requeueRequests: SharedFlow<Long> = requeue.asSharedFlow()

    init {
        cacheProbe.watchInvalidation(::onCacheInvalidated)
        // Batch F: recover from "Offline" on the next answer of /status
        scope.launch {
            state.map { it.server is ServerState.Offline }
                .distinctUntilChanged()
                .collectLatest { offline ->
                    while (offline && isActive) {
                        delay(OFFLINE_RECHECK_MS)
                        if (runCatching { serverProbe() }.getOrDefault(false)) {
                            onServerRecovered()
                        }
                    }
                }
        }
        // The one timer behind "Stalled": runs only while some entry has pending, unpaused work.
        scope.launch {
            state.map { s -> s.chapters.values.any { it.hasActiveWork && it.paused == null } }
                .distinctUntilChanged()
                .collectLatest { active ->
                    while (active && isActive) {
                        delay(STALL_TICK_MS)
                        val now = clock()
                        updateChapters { UpscaleProgressReducer.checkStalled(it, now) }
                    }
                }
        }
    }

    /**
     * Creates (or recreates) the entry of a chapter with one slot per page, then marks what the
     * cache already holds: one read of the disk, off the caller's thread.
     */
    fun onChapterOpened(
        chapterId: Long,
        mangaId: Long,
        mangaTitle: String,
        chapterName: String,
        origin: UpscaleOrigin,
        mode: Int,
        variants: List<String>,
        configHash: String,
        pacing: UpscalePacing,
        /** Rebuilt after a settings change: ask the reader to queue it again ([requeueRequests]). */
        requeue: Boolean = false,
    ) {
        val entry = UpscaleProgressReducer.open(
            chapterId = chapterId,
            mangaId = mangaId,
            mangaTitle = mangaTitle,
            chapterName = chapterName,
            origin = origin,
            mode = mode,
            variants = variants,
            configHash = configHash,
            pacing = pacing,
            now = clock(),
        )
        state.update { s ->
            // A rebuilt entry keeps the reading position (see focusPage); with the same settings
            // it keeps its pages too (UpscaleProgressReducer.reopen).
            val opened = UpscaleProgressReducer.reopen(s.chapters[chapterId], entry)
            s.copy(
                chapters = s.chapters.toPersistentMap().put(chapterId, opened),
                activeChapterId = if (origin == UpscaleOrigin.READER) chapterId else s.activeChapterId,
            )
        }
        // R2.5: a download writes into its own files, never into the reader's cache.
        if (origin == UpscaleOrigin.READER) rescan(chapterId, requeueAfter = requeue)
    }

    fun onPageQueued(chapterId: Long, page: Int) =
        updateChapter(chapterId) { UpscaleProgressReducer.queued(it, page, clock()) }

    fun onPageStarted(chapterId: Long, page: Int) =
        updateChapter(chapterId) { UpscaleProgressReducer.started(it, page, clock()) }

    fun onPageResult(chapterId: Long, page: Int, result: UpscaleResult) {
        val now = clock()
        state.update { s ->
            val entry = s.chapters[chapterId]
            s.copy(
                chapters = entry?.let { s.chapters.toPersistentMap().put(chapterId, UpscaleProgressReducer.result(it, page, result, now)) }
                    ?: s.chapters,
                server = UpscaleProgressReducer.serverAfter(s.server, result),
            )
        }
    }

    fun onBatchResult(chapterId: Long, pages: Collection<Int>, result: UpscaleResult) {
        if (pages.isEmpty()) return
        val now = clock()
        state.update { s ->
            val entry = s.chapters[chapterId]
            s.copy(
                chapters = entry?.let { s.chapters.toPersistentMap().put(chapterId, UpscaleProgressReducer.batchResult(it, pages, result, now)) }
                    ?: s.chapters,
                server = UpscaleProgressReducer.serverAfter(s.server, result),
            )
        }
    }

    /**
     * The work on [page] ended without a result; harmless when a result was already reported.
     * When the page had no state already, its work outlived a rebuild of the entry (settings
     * change, queue reset) and its result went to the entry that was replaced: the disk is read
     * again, so a page that finished meanwhile still counts instead of staying owed forever.
     */
    fun onPageSettled(chapterId: Long, page: Int) {
        val before = state.value.chapters[chapterId]
        updateChapter(chapterId) { UpscaleProgressReducer.settled(it, page, clock()) }
        if (before?.origin == UpscaleOrigin.READER && before.pages.getOrNull(page) == PageState.NONE) {
            rescan(chapterId)
        }
    }

    /** The reader shows [page] of [chapterId]; see [ChapterUpscaleProgress.focusPage]. */
    fun onFocusChanged(chapterId: Long, page: Int) =
        updateChapter(chapterId) { UpscaleProgressReducer.focused(it, page) }

    /** R2.4: the device's texture limit shrank [page]'s result; the sheet says so (C2-23). */
    fun onEffectiveScale(chapterId: Long, page: Int, scale: Float) =
        updateChapter(chapterId) { UpscaleProgressReducer.limited(it, page, scale) }

    /** F-34: what a remote request for the chapter sent and received, for its history row. */
    fun onTraffic(chapterId: Long, sent: Long, received: Long) = updateChapter(chapterId) {
        it.copy(bytesSent = it.bytesSent + sent, bytesReceived = it.bytesReceived + received)
    }

    /** The remote strategy changed: only the reader's pacing moves (see [UpscaleProgressReducer.paced]). */
    fun onPacingChanged(pacing: UpscalePacing) =
        updateChapters { if (it.origin == UpscaleOrigin.READER) UpscaleProgressReducer.paced(it, pacing) else it }

    /** The enhancer queue dropped everything (reset or release). Downloads have no queue there. */
    fun onQueueDropped() {
        val now = clock()
        updateChapters { if (it.origin == UpscaleOrigin.READER) UpscaleProgressReducer.queueDropped(it, now) else it }
    }

    /** Server state from outside the page flow: settings changed, or a check answered (R2.6). */
    fun onServerState(server: ServerState) = state.update { it.copy(server = server) }

    /**
     * Batch F: the server answers again. The state goes back to Ok and the reader's chapters are
     * queued again from the reading position (their failed pages keep "Retry").
     */
    fun onServerRecovered() {
        var readerChapters: List<Long> = emptyList()
        state.update { s ->
            if (s.server !is ServerState.Offline) return@update s
            readerChapters = s.chapters.values.filter { it.origin == UpscaleOrigin.READER }.map { it.chapterId }
            s.copy(server = ServerState.Ok)
        }
        readerChapters.forEach { requeue.tryEmit(it) }
    }

    /** Hook for the "Pause" action (R2.4) and the input-blocking protection (R2.8). */
    fun setPaused(chapterId: Long, reason: PauseReason?) =
        updateChapter(chapterId) { UpscaleProgressReducer.paused(it, reason, clock()) }

    /**
     * Evicts an entry. R2.4 writes the chapter's history row before calling this. With [origin],
     * only an entry of that origin goes: the reader never evicts a download's entry (R2.5).
     */
    fun onChapterClosed(chapterId: Long, origin: UpscaleOrigin? = null) = state.update { s ->
        val entry = s.chapters[chapterId]
        if (entry == null || (origin != null && entry.origin != origin)) {
            s
        } else {
            s.copy(
                chapters = s.chapters.toPersistentMap().remove(chapterId),
                activeChapterId = s.activeChapterId.takeUnless { it == chapterId },
            )
        }
    }

    /**
     * Entries computed with another configuration go back to no state and are scanned again. A
     * download's pages are already written to its files, so its entry keeps them (R2.5).
     */
    fun onConfigChanged(newHash: String) {
        val now = clock()
        val stale = state.value.chapters.values
            .filter { it.origin == UpscaleOrigin.READER && it.configHash != newHash }
            .map { it.chapterId }
        if (stale.isEmpty()) return
        updateChapters {
            if (it.origin == UpscaleOrigin.READER) UpscaleProgressReducer.configChanged(it, newHash, now) else it
        }
        stale.forEach { rescan(it, requeueAfter = true) }
    }

    /** Cache files were deleted; [chapterId] null means any chapter may have lost pages. */
    fun onCacheInvalidated(chapterId: Long?) {
        val now = clock()
        // Only the reader's entries come from the cache; a download's pages live in its files.
        val affected = state.value.chapters.values
            .filter { it.origin == UpscaleOrigin.READER && (chapterId == null || it.chapterId == chapterId) }
            .map { it.chapterId }
        if (affected.isEmpty()) return
        affected.forEach { id -> updateChapter(id) { UpscaleProgressReducer.cacheInvalidated(it, now) } }
        affected.forEach { rescan(it, requeueAfter = true) }
    }

    private fun rescan(chapterId: Long, requeueAfter: Boolean = false) {
        val entry = state.value.chapters[chapterId] ?: return
        scope.launch {
            val scan = runCatching {
                cacheProbe.scan(entry.mangaId, entry.chapterId, entry.variants, entry.configHash)
            }.getOrNull()
            if (scan != null) {
                updateChapter(chapterId) { current ->
                    // The settings may have changed during the scan: that scan no longer applies.
                    if (current.configHash != entry.configHash) {
                        current
                    } else {
                        UpscaleProgressReducer.applyCacheScan(current, scan.done, scan.skipped)
                    }
                }
            }
            // After the scan, so pages it found again are not sent to the server a second time.
            if (requeueAfter && state.value.chapters[chapterId]?.origin == UpscaleOrigin.READER) {
                requeue.tryEmit(chapterId)
            }
        }
    }

    private inline fun updateChapter(chapterId: Long, crossinline transform: (ChapterUpscaleProgress) -> ChapterUpscaleProgress) {
        state.update { s ->
            val entry = s.chapters[chapterId] ?: return@update s
            val next = transform(entry)
            if (next === entry) s else s.copy(chapters = s.chapters.toPersistentMap().put(chapterId, next))
        }
    }

    private inline fun updateChapters(crossinline transform: (ChapterUpscaleProgress) -> ChapterUpscaleProgress) {
        state.update { s ->
            var changed = false
            val next: ImmutableMap<Long, ChapterUpscaleProgress> = s.chapters.mapValues { (_, entry) ->
                transform(entry).also { if (it !== entry) changed = true }
            }.toImmutableMap()
            if (changed) s.copy(chapters = next) else s
        }
    }

    private companion object {
        const val STALL_TICK_MS = 5_000L
    }
}
/** Batch F: how often an offline server is asked again. */
private const val OFFLINE_RECHECK_MS = 15_000L

/** The configured server answers `/status` (remote mode with an address only). */
private suspend fun probeConfiguredServer(): Boolean {
    val preferences = Injekt.get<ReaderPreferences>()
    if (preferences.enhancementMode().get() != EnhancementMode.REMOTE) return false
    val host = preferences.remoteUpscalerHost().get()
    if (host.isBlank()) return false
    return RemoteUpscaler.checkStatus(host, preferences.remoteUpscalerPort().get()) != null
}
// MIKO <--
