package eu.kanade.tachiyomi.ui.reader.viewer.pager

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.view.LayoutInflater
import androidx.annotation.ColorInt
import androidx.core.view.isVisible
import eu.kanade.presentation.util.formattedMessage
import eu.kanade.tachiyomi.databinding.ReaderErrorBinding
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.InsertPage
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderPageImageView
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderProgressIndicator
import eu.kanade.tachiyomi.ui.webview.WebViewActivity
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.ImageEnhancementCache
import eu.kanade.tachiyomi.util.waifu2x.ImageEnhancer
import eu.kanade.tachiyomi.util.waifu2x.RemoteUpscaleSkip
import eu.kanade.tachiyomi.util.waifu2x.RemoteUpscaleStrategy
import eu.kanade.tachiyomi.util.waifu2x.RemoteUpscaler
import eu.kanade.tachiyomi.util.waifu2x.UpscaleDeviceRules
import eu.kanade.tachiyomi.util.waifu2x.UpscaleStats
import eu.kanade.tachiyomi.util.waifu2x.isUsableRemoteUrl
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleEvents
import eu.kanade.tachiyomi.util.waifu2x.schedule.UpscaleSchedule
import eu.kanade.tachiyomi.widget.ViewPagerAdapter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import logcat.LogPriority
import okio.Buffer
import okio.BufferedSource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.ImageUtil
import tachiyomi.core.common.util.system.logcat
import tachiyomi.decoder.ImageDecoder
import tachiyomi.i18n.MR
import kotlin.math.max

/**
 * View of the ViewPager that contains a page of a chapter.
 */
@SuppressLint("ViewConstructor")
class PagerPageHolder(
    readerThemedContext: Context,
    val viewer: PagerViewer,
    val page: ReaderPage,
    private var extraPage: ReaderPage? = null,
    // KMK -->
    @ColorInt private val seedColor: Int? = null,
    // KMK <--
) : ReaderPageImageView(readerThemedContext), ViewPagerAdapter.PositionableView {

    /**
     * Item that identifies this view. Needed by the adapter to not recreate views.
     */
    override val item
        get() = page to extraPage

    /**
     * Loading progress bar to indicate the current progress.
     */
    private var progressIndicator: ReaderProgressIndicator? = null // = ReaderProgressIndicator(readerThemedContext)

    /**
     * Error layout to show when the image fails to load.
     */
    private var errorLayout: ReaderErrorBinding? = null

    private val scope = MainScope()

    /**
     * Job for loading the page and processing changes to the page's status.
     */
    private var loadJob: Job? = null

    /**
     * Job for loading the page.
     */
    private var extraLoadJob: Job? = null

    // KMK --> Background remote enhancement job (show original first, then replace with enhanced)
    private var remoteEnhanceJob: Job? = null
    // KMK <--

    init {
        loadJob = scope.launch { loadPageAndProcessStatus(1) }
        // SY -->
        extraLoadJob = scope.launch { loadPageAndProcessStatus(2) }
        // SY <--
    }

    /**
     * Called when this view is detached from the window. Unsubscribes any active subscription.
     */
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        loadJob?.cancel()
        loadJob = null
        extraLoadJob?.cancel()
        extraLoadJob = null
        // KMK -->
        remoteEnhanceJob?.cancel()
        remoteEnhanceJob = null
        // KMK <--
    }

    private fun initProgressIndicator() {
        if (progressIndicator == null) {
            progressIndicator = ReaderProgressIndicator(
                context = context,
                // KMK -->
                seedColor = seedColor,
                // KMK <--
            )
            addView(progressIndicator)
        }
    }

    /**
     * Loads the page and processes changes to the page's status.
     *
     * Returns immediately if the page has no PageLoader.
     * Otherwise, this function does not return. It will continue to process status changes until
     * the Job is cancelled.
     */
    private suspend fun loadPageAndProcessStatus(pageIndex: Int) {
        // SY -->
        val page = if (pageIndex == 1) page else extraPage
        page ?: return
        // SY <--
        val loader = page.chapter.pageLoader ?: return
        supervisorScope {
            launchIO {
                loader.loadPage(page)
            }
            page.statusFlow.collectLatest { state ->
                when (state) {
                    Page.State.Queue -> setQueued()
                    Page.State.LoadPage -> setLoading()
                    Page.State.DownloadImage -> {
                        setDownloading()
                        page.progressFlow.collectLatest { value ->
                            progressIndicator?.setProgress(value)
                        }
                    }
                    Page.State.Ready -> setImage()
                    is Page.State.Error -> setError(state.error)
                }
            }
        }
    }

    /**
     * Called when the page is queued.
     */
    private fun setQueued() {
        initProgressIndicator()
        progressIndicator?.show()
        removeErrorLayout()
    }

    /**
     * Called when the page is loading.
     */
    private fun setLoading() {
        initProgressIndicator()
        progressIndicator?.show()
        removeErrorLayout()
    }

    /**
     * Called when the page is downloading.
     */
    private fun setDownloading() {
        initProgressIndicator()
        progressIndicator?.show()
        removeErrorLayout()
    }

    /**
     * Called when the page is ready.
     */
    private suspend fun setImage() {
        if (extraPage == null) {
            progressIndicator?.setProgress(0)
        } else {
            progressIndicator?.setProgress(95)
        }

        val streamFn = page.stream ?: return
        val streamFn2 = extraPage?.stream

        try {
            val (source, isAnimated, background) = withIOContext {
                streamFn().buffered(16).use { source ->
                    // SY -->
                    if (extraPage != null) {
                        streamFn2?.invoke()
                            ?.buffered(16)
                    } else {
                        null
                    }.use { source2 ->
                        val itemSource = if (viewer.config.dualPageSplit) {
                            process(item.first, Buffer().readFrom(source))
                        } else {
                            mergePages(Buffer().readFrom(source), source2?.let { Buffer().readFrom(it) })
                        }
                        // SY <--
                        val isAnimated = ImageUtil.isAnimatedAndSupported(itemSource)
                        val background = if (!isAnimated && viewer.config.automaticBackground) {
                            ImageUtil.chooseBackground(context, itemSource.peek())
                        } else {
                            null
                        }
                        Triple(itemSource, isAnimated, background)
                    }
                }
            }
            // KMK --> Determine enhancement mode and handle remote "show original first"
            val prefs = viewer.activity.viewModel.readerPreferences
            val enhancementMode = prefs.enhancementMode().get()
            // When "only upscale when downloading" is on, the reader never enhances live — it serves
            // the stored file (pre-upscaled for downloaded chapters, original otherwise).
            val liveEnhancement = enhancementMode != EnhancementMode.NONE && !prefs.enhanceOnDownload().get() &&
                // MIKO --> batch F: server mode with no address waits for the setup, shows the original
                !UpscaleDeviceRules.remoteWaitsForSetup(enhancementMode, prefs.remoteUpscalerHost().get())
            // MIKO <--
            val mangaId = page.chapter.chapter.manga_id ?: -1L
            val chapterId = page.chapter.chapter.id ?: -1L
            val pageVariant = page.enhancementKeySuffix

            // Every display path below shares the same viewer Config; only the enhancement flags differ.
            fun imageConfig(enhanced: Boolean, alreadyUpscaled: Boolean) = Config(
                zoomDuration = viewer.config.doubleTapAnimDuration,
                minimumScaleType = viewer.config.imageScaleType,
                cropBorders = viewer.config.imageCropBorders,
                zoomStartPosition = viewer.config.imageZoomType,
                landscapeZoom = viewer.config.landscapeZoom,
                disableZoomIn = viewer.config.disableZoomIn,
                doubleTapZoom = viewer.config.doubleTapZoom,
                landscapeZoomScaleType = viewer.config.landscapeZoomScaleType,
                enhanced = enhanced,
                mangaId = mangaId,
                chapterId = chapterId,
                pageIndex = page.index,
                alreadyUpscaled = alreadyUpscaled,
            )

            val isRemoteMode = enhancementMode == EnhancementMode.REMOTE && liveEnhancement && !page.alreadyUpscaled && extraPage == null

            if (isRemoteMode) {
                val remoteHost = prefs.remoteUpscalerHost().get()
                val remotePort = prefs.remoteUpscalerPort().get()
                // URL strategies ask the server to download the source image. The visible page
                // always upscales individually (batch is handled by the prefetch queue), so both
                // URL strategies use the single-URL path here.
                val remoteStrategy = prefs.remoteUpscaleStrategy().get()
                val remoteUrl = if (remoteStrategy == RemoteUpscaleStrategy.URL || remoteStrategy == RemoteUpscaleStrategy.BATCH_URL) {
                    page.imageUrl?.takeIf { it.isUsableRemoteUrl() }
                } else {
                    null
                }
                ImageEnhancementCache.init(context)
                val configHash = ImageEnhancementCache.getRemoteConfigHash(remoteHost, remotePort)
                // MIKO --> R2.8: this function runs on the main thread (MainScope); the cache lookup
                // and the read of a whole enhanced page (several MB) used to run there too
                val cachedSource = withIOContext {
                    ImageEnhancementCache.getCachedImage(mangaId, chapterId, page.index, configHash, pageVariant)
                        ?.inputStream()
                        ?.use { Buffer().readFrom(it) }
                }

                if (cachedSource != null) {
                    // MIKO <--
                    // Fast path: serve from cache immediately (no original flash)
                    // KMK -->
                    UpscaleStats.recordCacheHit()
                    // KMK <--
                    // MIKO -->
                    UpscaleEvents.cacheHit(chapterId, page.index)
                    // MIKO <--
                    withUIContext {
                        setImage(cachedSource, false, imageConfig(enhanced = false, alreadyUpscaled = true))
                        if (!isAnimated) pageBackground = background
                        removeErrorLayout()
                    }
                } else {
                    // Phase 1: Show original immediately, save bytes for background job
                    // MIKO --> R2.8: both copies of the original off the main thread
                    val (sourceBytes, original) = withIOContext {
                        source.readByteArray().let { it to Buffer().write(it) }
                    }
                    // MIKO <--
                    withUIContext {
                        setImage(original, isAnimated, imageConfig(enhanced = false, alreadyUpscaled = false))
                        if (!isAnimated) pageBackground = background
                        removeErrorLayout()
                    }
                    // Phase 2: Enhance in background, replace display when done
                    remoteEnhanceJob?.cancel()
                    remoteEnhanceJob = scope.launch(Dispatchers.IO) {
                        try {
                            // KMK --> Defer to the prefetch queue when it already owns this page,
                            // instead of firing a duplicate server request for every bound holder.
                            // Focused (visible) pages skip this and keep the fast individual path.
                            val queuedResult = ImageEnhancer.awaitQueuedResult(
                                mangaId,
                                chapterId,
                                page.index,
                                configHash,
                                pageVariant = pageVariant,
                                timeoutMs = if (remoteStrategy == RemoteUpscaleStrategy.BATCH_IMAGE || remoteStrategy == RemoteUpscaleStrategy.BATCH_URL) {
                                    120_000L
                                } else {
                                    45_000L
                                },
                            )
                            if (queuedResult != null) {
                                val cachedSource = queuedResult.inputStream().use { Buffer().readFrom(it) }
                                // MIKO --> A child job, so waiting for the scroll to stop
                                // doesn't hold back the status and stats below.
                                launch(Dispatchers.Main) {
                                    replaceWithEnhanced(cachedSource, imageConfig(enhanced = false, alreadyUpscaled = true)) { viewer.isScrolling }
                                }
                                // MIKO <--
                                return@launch
                            }
                            // KMK <--
                            // MIKO --> R2.8: only the page on screen sends its own request; the
                            // others (the next chapter's included) wait for the queue's turn
                            if (!UpscaleSchedule.holderMayRequest(ImageEnhancer.isFocusedTarget(page.index, pageVariant, chapterId))) {
                                return@launch
                            }
                            // MIKO <--
                            // MIKO --> L19: the output limit would shrink the result back to about the
                            // page's own size (read from its header): skip it before the request
                            val pageLabel = "page ${page.index} of chapter $chapterId"
                            if (RemoteUpscaleSkip.shouldSkip(sourceBytes, remoteHost, remotePort, pageLabel)) {
                                UpscaleEvents.skipped(chapterId, page.index)
                                return@launch
                            }
                            // MIKO <--
                            // Try the server-side download first for URL strategies; fall back to
                            // uploading the page's original bytes when no usable URL or the server can't fetch it.
                            val sourceHeaders = viewer.activity.viewModel.getSourceHeaders()
                            // KMK -->
                            val enhanceStart = System.currentTimeMillis()
                            // KMK <--
                            // MIKO --> R2.1: the visible page's own request reports to the progress store
                            // (it used to appear in no record and cleared its status in `finally`)
                            val enhanced: ByteArray? = UpscaleEvents.trackRemote(chapterId, page.index) {
                                if (remoteUrl != null) {
                                    RemoteUpscaler.processUrlRaw(remoteUrl, remoteHost, remotePort, sourceHeaders)
                                } else {
                                    null
                                } ?: RemoteUpscaler.processRaw(sourceBytes, remoteHost, remotePort)
                            }
                            // MIKO <--
                            // Keep the server's encoded output: only its header is read, unless it exceeds the
                            // WebP/GL texture limits and has to be decoded, clamped and re-encoded.
                            val result = enhanced?.let(ImageEnhancementCache::displayableBytes)
                            if (result != null) {
                                ImageEnhancementCache.saveBytesToCache(mangaId, chapterId, page.index, configHash, result, pageVariant)
                                // MIKO -->
                                launch(Dispatchers.Main) {
                                    replaceWithEnhanced(Buffer().write(result), imageConfig(enhanced = false, alreadyUpscaled = true)) { viewer.isScrolling }
                                }
                                // MIKO <--
                                // KMK -->
                                UpscaleStats.recordEnhanced(UpscaleStats.MODE_REMOTE, System.currentTimeMillis() - enhanceStart)
                                // KMK <--
                            }
                        } catch (e: Exception) {
                            // MIKO --> R2.8: the page left the screen (holder recycled); not a failure
                            if (e is CancellationException) throw e
                            // MIKO <--
                            logcat(LogPriority.ERROR, e) { "PagerPageHolder: Remote enhancement failed for page ${page.index}" }
                        }
                    }
                }
            } else {
                withUIContext {
                    setImage(
                        source,
                        isAnimated,
                        imageConfig(
                            enhanced = enhancementMode == EnhancementMode.LOCAL && liveEnhancement,
                            alreadyUpscaled = page.alreadyUpscaled,
                        ),
                    )
                    if (!isAnimated) {
                        pageBackground = background
                    }
                    removeErrorLayout()
                }
            }
            // KMK <--
        } catch (e: Throwable) {
            logcat(LogPriority.ERROR, e)
            withUIContext {
                setError(e)
            }
        }
    }

    private fun process(page: ReaderPage, imageSource: BufferedSource): BufferedSource {
        if (viewer.config.dualPageRotateToFit) {
            return rotateDualPage(imageSource)
        }

        if (!viewer.config.dualPageSplit) {
            return imageSource
        }

        if (page is InsertPage) {
            return splitInHalf(imageSource)
        }

        val isDoublePage = ImageUtil.isWideImage(imageSource)
        if (!isDoublePage) {
            return imageSource
        }

        onPageSplit(page)

        return splitInHalf(imageSource)
    }

    private fun rotateDualPage(imageSource: BufferedSource): BufferedSource {
        val isDoublePage = ImageUtil.isWideImage(imageSource)
        return if (isDoublePage) {
            val rotation = if (viewer.config.dualPageRotateToFitInvert) -90f else 90f
            ImageUtil.rotateImage(imageSource, rotation)
        } else {
            imageSource
        }
    }

    private fun mergePages(imageSource: BufferedSource, imageSource2: BufferedSource?): BufferedSource {
        // Handle adding a center margin to wide images if requested
        if (imageSource2 == null) {
            return handleWideImage(imageSource)
        }

        if (page.fullPage) return imageSource
        if (ImageUtil.isAnimatedAndSupported(imageSource)) {
            page.fullPage = true
            splitDoublePages()
            return imageSource
        } else if (ImageUtil.isAnimatedAndSupported(imageSource2)) {
            page.isolatedPage = true
            extraPage?.fullPage = true
            splitDoublePages()
            return imageSource
        }

        val imageBitmap = decodeImage(imageSource)
        if (imageBitmap == null) {
            imageSource2.close()
            page.fullPage = true
            splitDoublePages()
            logcat(LogPriority.ERROR) { "Cannot combine pages" }
            return imageSource
        }

        scope.launch { progressIndicator?.setProgress(96) }
        if (imageBitmap.height < imageBitmap.width) {
            imageSource2.close()
            page.fullPage = true
            splitDoublePages()
            return imageSource
        }

        val imageBitmap2 = decodeImage(imageSource2)
        if (imageBitmap2 == null) {
            imageSource2.close()
            extraPage?.fullPage = true
            page.isolatedPage = true
            splitDoublePages()
            logcat(LogPriority.ERROR) { "Cannot combine pages" }
            return imageSource
        }

        scope.launch { progressIndicator?.setProgress(97) }
        if (imageBitmap2.height < imageBitmap2.width) {
            imageSource2.close()
            extraPage?.fullPage = true
            page.isolatedPage = true
            splitDoublePages()
            return imageSource
        }

        val isLTR = (viewer !is R2LPagerViewer) xor viewer.config.invertDoublePages
        val centerMargin = calculateCenterMargin(imageBitmap.height, imageBitmap2.height)

        imageSource.close()
        imageSource2.close()

        return ImageUtil.mergeBitmaps(imageBitmap, imageBitmap2, isLTR, centerMargin, viewer.config.pageCanvasColor) {
            updateProgress(it)
        }
    }

    private fun handleWideImage(imageSource: BufferedSource): BufferedSource {
        return if (
            !ImageUtil.isAnimatedAndSupported(imageSource) &&
            ImageUtil.isWideImage(imageSource) &&
            viewer.config.centerMarginType and PagerConfig.CenterMarginType.WIDE_PAGE_CENTER_MARGIN > 0 &&
            !viewer.config.imageCropBorders
        ) {
            ImageUtil.addHorizontalCenterMargin(imageSource, height, context)
        } else {
            imageSource
        }
    }

    private fun decodeImage(imageSource: BufferedSource): Bitmap? {
        return try {
            ImageDecoder.newInstance(imageSource.inputStream())?.decode()
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Cannot decode image" }
            null
        }
    }

    private fun calculateCenterMargin(height: Int, height2: Int): Int {
        return if (viewer.config.centerMarginType and PagerConfig.CenterMarginType.DOUBLE_PAGE_CENTER_MARGIN > 0 &&
            !viewer.config.imageCropBorders
        ) {
            96 / (this.height.coerceAtLeast(1) / max(height, height2).coerceAtLeast(1)).coerceAtLeast(1)
        } else {
            0
        }
    }

    private fun updateProgress(progress: Int) {
        scope.launch {
            if (progress == 100) {
                progressIndicator?.hide()
            } else {
                progressIndicator?.setProgress(progress)
            }
        }
    }

    private fun splitDoublePages() {
        scope.launch {
            delay(100)
            viewer.splitDoublePages(page)
            if (extraPage?.fullPage == true || page.fullPage) {
                extraPage = null
            }
        }
    }

    private fun splitInHalf(imageSource: BufferedSource): BufferedSource {
        var side = when {
            viewer is L2RPagerViewer && page is InsertPage -> ImageUtil.Side.RIGHT
            viewer !is L2RPagerViewer && page is InsertPage -> ImageUtil.Side.LEFT
            viewer is L2RPagerViewer && page !is InsertPage -> ImageUtil.Side.LEFT
            viewer !is L2RPagerViewer && page !is InsertPage -> ImageUtil.Side.RIGHT
            else -> error("We should choose a side!")
        }

        if (viewer.config.dualPageInvert) {
            side = when (side) {
                ImageUtil.Side.RIGHT -> ImageUtil.Side.LEFT
                ImageUtil.Side.LEFT -> ImageUtil.Side.RIGHT
            }
        }

        val sideMargin = if ((viewer.config.centerMarginType and PagerConfig.CenterMarginType.DOUBLE_PAGE_CENTER_MARGIN) >
            0 &&
            viewer.config.doublePages &&
            !viewer.config.imageCropBorders
        ) {
            48
        } else {
            0
        }

        return ImageUtil.splitInHalf(imageSource, side, sideMargin)
    }

    private fun onPageSplit(page: ReaderPage) {
        val newPage = InsertPage(page)
        viewer.onPageSplit(page, newPage)
    }

    /**
     * Called when the page has an error.
     */
    private fun setError(error: Throwable?) {
        progressIndicator?.hide()
        showErrorLayout(error)
    }

    override fun onImageLoaded() {
        super.onImageLoaded()
        progressIndicator?.hide()
    }

    /**
     * Called when an image fails to decode.
     */
    override fun onImageLoadError(error: Throwable?) {
        super.onImageLoadError(error)
        setError(error)
    }

    /**
     * Called when an image is zoomed in/out.
     */
    override fun onScaleChanged(newScale: Float) {
        super.onScaleChanged(newScale)
        viewer.activity.hideMenu()
    }

    private fun showErrorLayout(error: Throwable?): ReaderErrorBinding {
        if (errorLayout == null) {
            errorLayout = ReaderErrorBinding.inflate(LayoutInflater.from(context), this, true)
            errorLayout?.actionRetry?.viewer = viewer
            errorLayout?.actionRetry?.setOnClickListener {
                page.chapter.pageLoader?.retryPage(page)
            }
        }

        val imageUrl = page.imageUrl
        errorLayout?.actionOpenInWebView?.isVisible = imageUrl != null
        if (imageUrl != null) {
            if (imageUrl.startsWith("http", true)) {
                errorLayout?.actionOpenInWebView?.viewer = viewer
                errorLayout?.actionOpenInWebView?.setOnClickListener {
                    val sourceId = viewer.activity.viewModel.manga?.source

                    val intent = WebViewActivity.newIntent(context, imageUrl, sourceId)
                    context.startActivity(intent)
                }
            }
        }

        errorLayout?.errorMessage?.text = with(context) { error?.formattedMessage }
            ?: context.stringResource(MR.strings.decode_image_error)

        errorLayout?.root?.isVisible = true
        return errorLayout!!
    }

    /**
     * Removes the decode error layout from the holder, if found.
     */
    private fun removeErrorLayout() {
        errorLayout?.root?.isVisible = false
        errorLayout = null
    }
}
