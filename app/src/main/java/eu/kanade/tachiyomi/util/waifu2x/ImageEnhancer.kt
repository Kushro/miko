package eu.kanade.tachiyomi.util.waifu2x

import android.content.Context
import android.graphics.Bitmap
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.bitmapConfig
import eu.kanade.tachiyomi.data.coil.chapterId
import eu.kanade.tachiyomi.data.coil.customDecoder
import eu.kanade.tachiyomi.data.coil.enhanced
import eu.kanade.tachiyomi.data.coil.mangaId
import eu.kanade.tachiyomi.data.coil.pageIndex
import eu.kanade.tachiyomi.data.coil.pageVariant
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.waifu2x.progress.FailCause
import eu.kanade.tachiyomi.util.waifu2x.progress.PageState
import eu.kanade.tachiyomi.util.waifu2x.progress.PauseReason
import eu.kanade.tachiyomi.util.waifu2x.progress.SkipReason
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleFailureCapture
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleProgressStore
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleResult
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleTrafficTarget
import eu.kanade.tachiyomi.util.waifu2x.progress.classifyUpscaleFailure
import eu.kanade.tachiyomi.util.waifu2x.schedule.UpscaleProtection
import eu.kanade.tachiyomi.util.waifu2x.schedule.UpscaleSchedule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import logcat.LogPriority
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okio.Buffer
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.source.service.SourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.PriorityBlockingQueue
import java.util.concurrent.atomic.AtomicInteger

object ImageEnhancer {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val pendingRequests = ConcurrentHashMap<String, Unit>()
    private val preferences by lazy { Injekt.get<ReaderPreferences>() }
    private val getManga by lazy { Injekt.get<GetManga>() }
    private val sourceManager by lazy { Injekt.get<SourceManager>() }

    // MIKO --> R2.1: progress lives in UpscaleProgressStore. The per-page records and the
    // session counters this object used to keep (re-sorted on every change, read by the reader
    // sheet and the hub) are gone; every surface reads the store's projections instead.
    private val progressStore by lazy { Injekt.get<UpscaleProgressStore>() }
    // MIKO <--

    // MIKO --> R2.8
    /** True while any page is queued or being enhanced; the protection pause only counts frames then. */
    val hasPendingWork: Boolean get() = pendingRequests.isNotEmpty()

    /** Waits out the protection pause and a pause the user set on the chapter being read (R2.4). */
    private suspend fun awaitNotPaused() {
        UpscaleProtection.awaitClear()
        progressStore.snapshot.first { s ->
            s.activeChapterId?.let { s.chapters[it]?.paused } != PauseReason.USER
        }
    }
    // MIKO <--

    // Priority Queue order:
    // 1. Current visible primary page
    // 2. Current visible secondary page in double-page mode
    // 3. Other promoted/high-priority requests
    // 4. Normal preload requests
    // Then Distance from Target ASC, Seq ASC
    private val queue = PriorityBlockingQueue<EnhanceRequest>()
    private val seqGenerator = AtomicInteger(0)

    @Volatile
    private var lastResetTime = 0L

    /** The remote batch request in flight, cancelled when its session goes away. */
    @Volatile
    private var activeBatchJob: Job? = null

    @Volatile
    private var isFirstRequestAfterReset = false

    @Volatile
    private var initialTargetEnqueued = false

    // Current page the user is viewing. Used to prioritize requests closest to this page.
    @Volatile
    var targetPageIndex: Int = 0

    @Volatile
    private var targetPageVariant: String = ""

    @Volatile
    private var targetSecondaryPageIndex: Int = -1

    @Volatile
    private var targetSecondaryPageVariant: String = ""

    data class EnhanceRequest(
        val context: Context,
        val mangaId: Long,
        val chapterId: Long,
        val pageIndex: Int,
        val pageVariant: String,
        /**
         * A source URL ([String]) or the page's raw bytes ([Buffer]).
         *
         * The bytes MUST be read eagerly, at enqueue time, while the chapter is still referenced —
         * never lazily from here. For archive-backed chapters (CBZ/EPUB, which includes every
         * downloaded chapter) `ReaderPage.stream` reads straight out of an `Os.mmap` region that
         * `ArchivePageLoader.recycle()` unmaps with `Os.munmap` as soon as the chapter is
         * unreferenced; this queue is a process-wide singleton that outlives the reader, so
         * invoking that lambda later reads unmapped memory — a native SIGSEGV no `catch` can
         * intercept, not a recoverable failure.
         */
        val data: Any,
        val priority: Int, // 1 = promoted/high priority, 0 = preload
        val seq: Int = 0,
        val fallbackStream: (() -> InputStream)? = null,
    ) : Comparable<EnhanceRequest> {

        private fun effectivePriority(): Int {
            return when {
                pageIndex == targetPageIndex && pageVariant == targetPageVariant -> 3
                pageIndex == targetSecondaryPageIndex && pageVariant == targetSecondaryPageVariant -> 2
                priority > 0 -> 1
                else -> 0
            }
        }

        override fun compareTo(other: EnhanceRequest): Int {
            // 1. Effective priority based on current visible spread and promotion state.
            val p = other.effectivePriority().compareTo(effectivePriority()) // Descending
            if (p != 0) return p

            // 2. Distance from Target Page (Closer > Farther)
            // Even if multiple pages are "High Priority", the one closest to user focus wins.
            // MIKO --> R2.8: in reading order, so the pages ahead come before the ones behind
            val currentTarget = targetPageIndex
            val d = UpscaleSchedule.rank(pageIndex, currentTarget)
                .compareTo(UpscaleSchedule.rank(other.pageIndex, currentTarget))
            // MIKO <--
            if (d != 0) return d

            // 3. Fallback: FIFO (Older seq first)
            return seq.compareTo(other.seq)
        }
    }

    init {
        // Worker Loop
        scope.launch {
            while (true) {
                try {
                    if (isFirstRequestAfterReset) {
                        val elapsed = System.currentTimeMillis() - lastResetTime
                        if (elapsed < 700) {
                            kotlinx.coroutines.delay(700 - elapsed)
                        }
                        isFirstRequestAfterReset = false
                    }

                    // MIKO --> R2.8: a pause holds new work (the request in flight finishes)
                    awaitNotPaused()
                    // MIKO <--
                    val req = runInterruptible { queue.take() }
                    // Remote batch/URL strategies are driven here: instead of routing each page
                    // through Coil/the decoder one at a time, gather a window of queued pages and
                    // upscale them in a single server request, writing each result to the cache.
                    val strategy = remoteStrategyOrNull()
                    if (strategy != null && strategy != RemoteUpscaleStrategy.IMAGE) {
                        val batch = mutableListOf(req)
                        if (strategy == RemoteUpscaleStrategy.BATCH_IMAGE || strategy == RemoteUpscaleStrategy.BATCH_URL) {
                            // KMK --> group up to 4 queued requests into one server call so a single
                            // batch can't block the queue for too long
                            val window = 4
                            // KMK <--
                            if (window > 1) queue.drainTo(batch, window - 1)
                        }
                        // Run as its own job so release()/reset() can cancel it: that closes the
                        // connection and the server drops the pages it hasn't finished.
                        val job = scope.launch { processBatchRequests(batch) }
                        activeBatchJob = job
                        job.join()
                        activeBatchJob = null
                    } else {
                        processRequest(req)
                    }
                } catch (e: Exception) {
                    // MIKO --> a request cancelled under it (reset, release) is not an error
                    if (e is CancellationException) ensureActive()
                    // MIKO <--
                    if (e !is InterruptedException/* MIKO --> */ && e !is CancellationException/* MIKO <-- */) {
                        logcat(LogPriority.ERROR, e) { "ImageEnhancer: Worker loop error" }
                    }
                }
            }
        }
    }

    fun enhance(context: Context, page: ReaderPage, highPriority: Boolean = false) {
        val mangaId = page.chapter.chapter.manga_id ?: -1L
        val chapterId = page.chapter.chapter.id ?: -1L

        if (mangaId == -1L || chapterId == -1L) return

        // For URL strategies, send the source URL so the server downloads it directly. Falls
        // back to the image bytes below when there's no usable http URL (local/downloaded
        // chapters, or localhost placeholders) — the batch worker then routes it as image data.
        val strategy = remoteStrategyOrNull()
        if (strategy == RemoteUpscaleStrategy.URL || strategy == RemoteUpscaleStrategy.BATCH_URL) {
            val usableUrl = page.imageUrl?.takeIf { it.isUsableRemoteUrl() }
            if (usableUrl != null) {
                val fallbackStream = page.enhancementStream ?: page.stream
                enhance(context, mangaId, chapterId, page.index, usableUrl, highPriority, page.enhancementKeySuffix, fallbackStream)
                return
            }
        }

        // Prioritize stream over imageUrl. For online manga, imageUrl can be a placeholder
        // (e.g., https://127.0.0.1/...) while the actual image data is in the stream.
        // Read here and now, on purpose: see the lifetime note on EnhanceRequest.data.
        val data: Any = page.enhancementStream?.let { streamFn ->
            try {
                streamFn().use { Buffer().readFrom(it) }
            } catch (e: Exception) {
                null
            }
        } ?: page.stream?.let { streamFn ->
            try {
                streamFn().use { Buffer().readFrom(it) }
            } catch (e: Exception) {
                null
            }
        } ?: page.imageUrl?.takeIf { it.isUsableRemoteUrl() } ?: return

        enhance(context, mangaId, chapterId, page.index, data, highPriority, page.enhancementKeySuffix)
    }

    fun enhance(context: Context, mangaId: Long, chapterId: Long, pageIndex: Int, data: Any, highPriority: Boolean, pageVariant: String = "", fallbackStream: (() -> InputStream)? = null) {
        val isInitialTargetRequest = !initialTargetEnqueued && pageIndex == targetPageIndex
        if (!highPriority && !initialTargetEnqueued && !isInitialTargetRequest) {
            logcat(LogPriority.DEBUG) {
                "ImageEnhancer: Deferring page $pageIndex/$pageVariant until initial target $targetPageIndex starts"
            }
            return
        }

        val effectiveHighPriority = highPriority || isInitialTargetRequest
        val requestKey = "${mangaId}_${chapterId}_${pageIndex}_$pageVariant"

        if (pendingRequests.containsKey(requestKey)) {
            if (effectiveHighPriority) {
                // Upgrade priority: Remove existing (likely Low) and re-add as High
                val removed = queue.removeIf {
                    it.mangaId == mangaId && it.chapterId == chapterId && it.pageIndex == pageIndex && it.pageVariant == pageVariant
                }
                if (removed) {
                    logcat(LogPriority.DEBUG) { "ImageEnhancer: Upgrading page $pageIndex/$pageVariant to High Priority" }
                    pendingRequests.remove(requestKey)
                    // Proceed to add below
                } else {
                    // Already processing or failed to remove, skip
                    return
                }
            } else {
                // Already pending and we are Low priority, so skip
                return
            }
        }

        if (pendingRequests.putIfAbsent(requestKey, Unit) != null) return

        // MIKO -->
        progressStore.onPageQueued(chapterId, pageIndex)
        // MIKO <--

        // MIKO --> the focused page always comes in high priority: whichever page that is, the
        // gate opens with it. Keyed to the reset's index alone, a chapter opened at a saved page
        // (reset to 0, page 10 focused) held every other page back until page 1 was scrolled to.
        if (isInitialTargetRequest || effectiveHighPriority) {
            initialTargetEnqueued = true
        }
        // MIKO <--

        val priorityLevel = if (effectiveHighPriority) 1 else 0
        val req = EnhanceRequest(context, mangaId, chapterId, pageIndex, pageVariant, data, priorityLevel, seqGenerator.getAndIncrement(), fallbackStream)
        queue.offer(req)

        logcat(LogPriority.DEBUG) { "ImageEnhancer: Enqueued page $pageIndex/$pageVariant (priority=$priorityLevel)" }
    }

    // KMK -->
    /** Bumped on every [reset]; lets a reader release only the session it started (see [release]). */
    private val sessionCounter = AtomicInteger(0)

    /**
     * Drop everything still queued for [session] if it is the current one. Called when the reader
     * that started the session goes away: the queue is a process-wide singleton, so without this
     * every not-yet-processed page (and its stream lambda → chapter loader) stays referenced and
     * the worker keeps hammering the server for a chapter nobody is reading. A newer session
     * (another reader opened meanwhile) is left untouched.
     */
    fun release(session: Int) {
        if (session != sessionCounter.get()) return
        activeBatchJob?.cancel()
        queue.clear()
        pendingRequests.clear()
        initialTargetEnqueued = false
        // MIKO -->
        progressStore.onQueueDropped()
        // MIKO <--
        logcat(LogPriority.DEBUG) { "ImageEnhancer: Released session $session" }
    }
    // KMK <--

    /** Clears all state for a new chapter and returns the new session token (see [release]). */
    fun reset(initialPageIndex: Int = 0): Int {
        activeBatchJob?.cancel()
        queue.clear()
        pendingRequests.clear()
        targetPageIndex = initialPageIndex
        targetPageVariant = ""
        targetSecondaryPageIndex = -1
        targetSecondaryPageVariant = ""
        seqGenerator.set(0)
        lastResetTime = System.currentTimeMillis()
        isFirstRequestAfterReset = true
        initialTargetEnqueued = false
        // MIKO -->
        progressStore.onQueueDropped()
        // MIKO <--
        // KMK -->
        UpscaleStats.resetSession()
        // KMK <--
        logcat(LogPriority.DEBUG) { "ImageEnhancer: Resetting state to page $initialPageIndex" }
        return sessionCounter.incrementAndGet()
    }

    fun reprioritizeAround(
        pageIndex: Int,
        pageVariant: String = "",
        secondaryPageIndex: Int? = null,
        secondaryPageVariant: String = "",
    ) {
        targetPageIndex = pageIndex
        targetPageVariant = pageVariant
        targetSecondaryPageIndex = secondaryPageIndex ?: -1
        targetSecondaryPageVariant = if (secondaryPageIndex != null) secondaryPageVariant else ""
        val snapshot = mutableListOf<EnhanceRequest>()
        queue.drainTo(snapshot)
        // MIKO --> R2.8: work for pages the reader left well behind is cancelled, not just demoted
        val (farBehind, keep) = snapshot.partition { UpscaleSchedule.isFarBehind(it.pageIndex, pageIndex) }
        farBehind.forEach { req ->
            pendingRequests.remove("${req.mangaId}_${req.chapterId}_${req.pageIndex}_${req.pageVariant}")
            progressStore.onPageSettled(req.chapterId, req.pageIndex)
        }
        snapshot.clear()
        snapshot.addAll(keep)
        // MIKO <--
        if (snapshot.isNotEmpty()) {
            queue.addAll(snapshot)
            logcat(LogPriority.DEBUG) {
                "ImageEnhancer: Reprioritized ${snapshot.size} queued pages around target=$pageIndex/$pageVariant secondary=$targetSecondaryPageIndex/$targetSecondaryPageVariant"
            }
        }
    }

    fun hasRequest(mangaId: Long, chapterId: Long, pageIndex: Int, pageVariant: String = ""): Boolean {
        return pendingRequests.containsKey("${mangaId}_${chapterId}_${pageIndex}_$pageVariant")
    }

    fun isFocusedTarget(pageIndex: Int, pageVariant: String = ""/* MIKO --> */, chapterId: Long? = null/* MIKO <-- */): Boolean {
        // MIKO --> R2.8: page 3 of the next chapter is not the focused page 3 of the current one
        if (chapterId != null && progressStore.snapshot.value.activeChapterId.let { it != null && it != chapterId }) {
            return false
        }
        // MIKO <--
        return (pageIndex == targetPageIndex && pageVariant == targetPageVariant) ||
            (pageIndex == targetSecondaryPageIndex && pageVariant == targetSecondaryPageVariant)
    }

    // KMK --> Holder/queue deduplication
    /**
     * Wait for the prefetch queue to produce the cached result of a page it owns, so page
     * holders don't fire a duplicate server request for work the batch worker is already
     * doing (each bound holder used to upscale its page individually *in addition to* the
     * queue's batch — doubling server GPU load for every preloaded page).
     *
     * Returns the cached file once the queue's worker writes it, or null when the caller
     * should upscale the page itself:
     * - the page is (or becomes) the focused target — visible pages keep the fast
     *   individual path instead of waiting out a whole batch round-trip;
     * - the page failed or was skipped (MIKO R2.8: the caller only retries the focused page);
     * - the queue finished/dropped the request without producing a cache entry;
     * - the queue held the page for [timeoutMs].
     */
    suspend fun awaitQueuedResult(
        mangaId: Long,
        chapterId: Long,
        pageIndex: Int,
        configHash: String,
        pageVariant: String = "",
        graceMs: Long = 1_500,
        timeoutMs: Long = 45_000,
    ): File? {
        // The queue never accepts pages without DB ids (see enhance()).
        if (mangaId == -1L || chapterId == -1L) return null

        fun cached(): File? =
            ImageEnhancementCache.getCachedImage(mangaId, chapterId, pageIndex, configHash, pageVariant)

        // MIKO --> R2.8: the holder follows its own page's slot in the progress store (an
        // in-memory read) instead of stat-ing the cache every 500 ms, and a page that is not the
        // focused one never gives up after a grace period to send its own request: it waits for
        // the queue, which works ahead of the reader in reading order. The wait ends when the
        // page is done, failed or skipped, when the queue drops it (far behind), when it becomes
        // the focused page (the caller then takes the fast individual path), or when the queue
        // held it for [timeoutMs]. [graceMs] is kept for callers; the grace no longer ends the wait.
        if (isFocusedTarget(pageIndex, pageVariant, chapterId)) return cached()

        var ownedSince: Long? = null
        while (true) {
            when (progressStore.snapshot.value.chapters[chapterId]?.pages?.getOrNull(pageIndex)) {
                PageState.DONE -> cached()?.let { return it }
                PageState.SKIPPED, PageState.FAILED -> return null
                // No entry for this chapter (not the active one yet): only the disk can tell.
                null -> cached()?.let { return it }
                else -> Unit
            }
            if (isFocusedTarget(pageIndex, pageVariant, chapterId)) return null
            val now = System.currentTimeMillis()
            if (hasRequest(mangaId, chapterId, pageIndex, pageVariant)) {
                val since = ownedSince ?: now.also { ownedSince = it }
                if (now - since >= timeoutMs) return null
            } else if (ownedSince != null) {
                // Finished or dropped. The cache write happens before the pending flag is
                // cleared, so one last look settles whether it succeeded.
                return cached()
            }
            delay(if (ownedSince != null) 500 else 250)
        }
        // MIKO <--
    }
    // KMK <--

    private suspend fun processRequest(req: EnhanceRequest) {
        val key = "${req.mangaId}_${req.chapterId}_${req.pageIndex}_${req.pageVariant}"
        try {
            // MIKO -->
            progressStore.onPageStarted(req.chapterId, req.pageIndex)
            // MIKO <--
            logcat(LogPriority.DEBUG) { "ImageEnhancer: Processing page ${req.pageIndex}/${req.pageVariant} (priority=${req.priority})" }
            val request = ImageRequest.Builder(req.context)
                .data(req.data)
                .memoryCachePolicy(CachePolicy.DISABLED)
                .customDecoder(true)
                .enhanced(true)
                .mangaId(req.mangaId)
                .chapterId(req.chapterId)
                .pageIndex(req.pageIndex)
                .pageVariant(req.pageVariant)
                // MIKO --> R2.8: nobody displays this bitmap; skip the hardware copy (an upload)
                .bitmapConfig(Bitmap.Config.ARGB_8888)
                // MIKO <--
                .build()

            // MIKO --> The decoder reports this page's result (done, skipped or failed with its
            // cause): a remote failure falls back to the original there, so the Coil job itself
            // "succeeds" and can't tell us anything (C2-01).
            SingletonImageLoader.get(req.context).enqueue(request).job.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            progressStore.onPageResult(req.chapterId, req.pageIndex, UpscaleResult.Failed(FailCause.DECODE, e.message))
            throw e
        } finally {
            pendingRequests.remove(key)
            // No result reached the store (cancelled, or a path that reports nothing): no state.
            progressStore.onPageSettled(req.chapterId, req.pageIndex)
            // MIKO <--
        }
    }

    // KMK --> Remote batch/URL strategies (only used when enhancementMode == REMOTE)
    /** The active remote upscale strategy, or null when remote mode isn't selected. */
    private fun remoteStrategyOrNull(): Int? =
        if (preferences.enhancementMode().get() == EnhancementMode.REMOTE) preferences.remoteUpscaleStrategy().get() else null

    private suspend fun getSourceHeaders(mangaId: Long): Map<String, String> {
        val manga = getManga.await(mangaId) ?: return emptyMap()
        val source = sourceManager.get(manga.source) as? HttpSource ?: return emptyMap()
        return buildMap { for (i in 0 until source.headers.size) put(source.headers.name(i), source.headers.value(i)) }
    }

    /**
     * Upscale a window of queued pages in a single server request and write each result to the
     * disk cache (which the page holders and decoder read on their fast path). URL-typed requests
     * go to /upscale/batch/url; byte-typed ones (image strategy, or URL fallback) to /upscale/batch.
     */
    private suspend fun processBatchRequests(batch: List<EnhanceRequest>) {
        val context = batch.first().context
        val host = preferences.remoteUpscalerHost().get()
        val port = preferences.remoteUpscalerPort().get()
        ImageEnhancementCache.init(context)
        val configHash = ImageEnhancementCache.getRemoteConfigHash(host, port)

        val first = batch.first()
        val completedBatchKeys = mutableSetOf<String>()
        // MIKO -->
        batch.forEach { req -> progressStore.onPageStarted(req.chapterId, req.pageIndex) }
        val capture = UpscaleFailureCapture()
        // F-34: a batch's bytes count for its first page's chapter (a batch is one chapter's pages)
        val traffic = UpscaleTrafficTarget(first.chapterId)
        // A page the server answered without an image: the cause the upscaler recorded, if any.
        fun failed(req: EnhanceRequest) = progressStore.onPageResult(
            req.chapterId,
            req.pageIndex,
            capture.failure ?: UpscaleResult.Failed(FailCause.SERVER_ERROR),
        )
        // MIKO <--
        try {
            logcat(LogPriority.DEBUG) { "ImageEnhancer: Batch-processing ${batch.size} page(s) via remote strategy" }

            // KMK -->
            val batchStart = System.currentTimeMillis()
            var batchSuccessCount = 0
            var batchBytesOut = 0L
            // KMK <--

            val sourceHeaders = getSourceHeaders(first.mangaId)

            val urlReqs = batch.filter { it.data is String }
            val byteReqs = batch.filter { it.data is Buffer }

            // Results stream in as the server finishes each page, so a page is cached (and the
            // holder waiting in awaitQueuedResult shows it) without waiting for the rest.
            fun onResult(req: EnhanceRequest, image: ByteArray) {
                // KMK -->
                val bytes = saveBatchResult(req, configHash, image)
                if (bytes > 0L) {
                    batchSuccessCount++
                    batchBytesOut += bytes
                    val k = "${req.mangaId}_${req.chapterId}_${req.pageIndex}_${req.pageVariant}"
                    completedBatchKeys.add(k)
                    // MIKO -->
                    progressStore.onPageResult(req.chapterId, req.pageIndex, UpscaleResult.Done())
                    // MIKO <--
                } else {
                    // MIKO -->
                    progressStore.onPageResult(req.chapterId, req.pageIndex, UpscaleResult.Failed(FailCause.DECODE))
                    // MIKO <--
                }
                // KMK <--
            }

            if (urlReqs.isNotEmpty()) {
                val fallbackByteReqs = mutableListOf<Pair<EnhanceRequest, ByteArray>>()
                // MIKO --> withContext(capture): the upscaler records why a request failed
                withContext(capture + traffic) {
                    RemoteUpscaler.streamBatchUrl(urlReqs.map { it.data as String }, host, port, sourceHeaders) { i, image ->
                        val req = urlReqs[i]
                        if (image != null) {
                            onResult(req, image)
                        } else if (req.fallbackStream != null) {
                            try {
                                val bytes = req.fallbackStream.invoke().use { Buffer().readFrom(it).readByteArray() }
                                fallbackByteReqs.add(req to bytes)
                            } catch (e: Exception) {
                                logcat(LogPriority.WARN) { "ImageEnhancer: page ${req.pageIndex}: fallback stream expired or unreadable, skipping" }
                                failed(req)
                            }
                        } else {
                            failed(req)
                        }
                    }
                }
                if (fallbackByteReqs.isNotEmpty()) {
                    logcat(LogPriority.WARN) { "ImageEnhancer: ${fallbackByteReqs.size} URL item(s) failed server-side download, retrying with bytes" }
                    withContext(capture + traffic) {
                        RemoteUpscaler.streamBatch(fallbackByteReqs.map { it.second }, host, port) { i, image ->
                            if (image != null) onResult(fallbackByteReqs[i].first, image) else failed(fallbackByteReqs[i].first)
                        }
                    }
                }
                // MIKO <--
            }
            if (byteReqs.isNotEmpty()) {
                val images = byteReqs.map { (it.data as Buffer).readByteArray() }
                // MIKO -->
                // L19: a page the output limit would shrink back to about its own size (read from
                // its header) is skipped before the request instead of sent with the others.
                val sent = byteReqs.indices.filterNot { i ->
                    val req = byteReqs[i]
                    val label = "page ${req.pageIndex} of chapter ${req.chapterId}"
                    RemoteUpscaleSkip.shouldSkip(images[i], host, port, label).also { skip ->
                        if (skip) {
                            progressStore.onPageResult(req.chapterId, req.pageIndex, UpscaleResult.Skipped(SkipReason.TOO_LARGE))
                        }
                    }
                }
                if (sent.isNotEmpty()) {
                    withContext(capture + traffic) {
                        RemoteUpscaler.streamBatch(sent.map { images[it] }, host, port) { i, image ->
                            val req = byteReqs[sent[i]]
                            if (image != null) onResult(req, image) else failed(req)
                        }
                    }
                }
                // MIKO <--
            }
            // KMK -->
            UpscaleStats.recordBatch(UpscaleStats.MODE_REMOTE, batchSuccessCount, System.currentTimeMillis() - batchStart, batchBytesOut)
            // KMK <--
        } catch (e: CancellationException) {
            // Released/reset mid-batch: the reader no longer needs these pages, so it isn't a failure.
            logcat(LogPriority.DEBUG) { "ImageEnhancer: Batch of ${batch.size} page(s) cancelled" }
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "ImageEnhancer: Batch processing failed" }
            // MIKO --> One failed request marks every page it carried that has no result yet
            val cause = classifyUpscaleFailure(e)
            val failure = UpscaleResult.Failed(cause, if (cause.isServerUnreachable) "$host:$port" else e.message)
            batch.filter { "${it.mangaId}_${it.chapterId}_${it.pageIndex}_${it.pageVariant}" !in completedBatchKeys }
                .groupBy({ it.chapterId }, { it.pageIndex })
                .forEach { (chapterId, pages) -> progressStore.onBatchResult(chapterId, pages, failure) }
            // MIKO <--
        } finally {
            batch.forEach { req ->
                val k = "${req.mangaId}_${req.chapterId}_${req.pageIndex}_${req.pageVariant}"
                pendingRequests.remove(k)
                // MIKO --> cancelled, or a page the stream never answered: no state
                progressStore.onPageSettled(req.chapterId, req.pageIndex)
                // MIKO <--
            }
        }
    }

    /**
     * Save raw batch result bytes to cache (see [ImageEnhancementCache.saveServerResult]).
     * Returns the byte count written on success, or 0 on failure.
     */
    private fun saveBatchResult(req: EnhanceRequest, configHash: String, bytes: ByteArray): Long {
        // KMK -->
        return try {
            val saved = ImageEnhancementCache.saveServerResult(req.mangaId, req.chapterId, req.pageIndex, configHash, bytes, req.pageVariant)
            saved?.length() ?: 0L
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "ImageEnhancer: Failed to cache batch result for page ${req.pageIndex}" }
            0L
        }
        // KMK <--
    }
    // KMK <--
}
