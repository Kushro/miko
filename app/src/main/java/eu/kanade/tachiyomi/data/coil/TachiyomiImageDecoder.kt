package eu.kanade.tachiyomi.data.coil

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DecodeResult
import coil3.decode.DecodeUtils
import coil3.decode.Decoder
import coil3.decode.ImageSource
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import coil3.request.bitmapConfig
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.image.ImageFilter
import eu.kanade.tachiyomi.util.system.GLUtil
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.ImageEnhancementCache
import eu.kanade.tachiyomi.util.waifu2x.LocalUpscaleSizing
import eu.kanade.tachiyomi.util.waifu2x.RemoteUpscaleSkip
import eu.kanade.tachiyomi.util.waifu2x.RemoteUpscaler
import eu.kanade.tachiyomi.util.waifu2x.UpscaleModels
import eu.kanade.tachiyomi.util.waifu2x.UpscaleStats
import eu.kanade.tachiyomi.util.waifu2x.Waifu2x
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleEvents
import eu.kanade.tachiyomi.util.waifu2x.schedule.UpscaleSchedule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import logcat.LogPriority
import mihon.core.archive.CbzCrypto
import mihon.core.archive.CbzCrypto.getCoverStream
import mihon.core.archive.archiveReader
import okio.BufferedSource
import tachiyomi.core.common.util.system.ImageUtil
import tachiyomi.core.common.util.system.logcat
import tachiyomi.decoder.ImageDecoder
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.BufferedInputStream
import kotlin.math.max
import kotlin.math.min

/**
 * A [Decoder] that uses built-in [ImageDecoder] to decode images that is not supported by the system.
 * // KMK --> Also handles on-the-fly image enhancement via Waifu2x/RealCUGAN models.
 */
class TachiyomiImageDecoder(private val resources: ImageSource, private val options: Options) : Decoder {
    private val context = Injekt.get<Application>()

    override suspend fun decode(): DecodeResult? {
        return decodeSemaphore.withPermit {
            try {
                var bitmap: Bitmap? = null
                var sampleSize = 1

                // SY --> CbzCrypto cover image support
                var coverStream: BufferedInputStream? = null
                if (resources.sourceOrNull()?.peek()?.use { CbzCrypto.detectCoverImageArchive(it.inputStream()) } == true) {
                    if (resources.source().peek().use { ImageUtil.findImageType(it.inputStream()) == null }) {
                        coverStream = UniFile.fromFile(resources.file().toFile())
                            ?.archiveReader(context = context)
                            ?.getCoverStream()
                    }
                }
                // SY <--

                // 1. Try native ImageDecoder first
                val nativeDecoder = try {
                    val inputStream = coverStream
                        ?: resources.sourceOrNull()?.inputStream()
                        ?: resources.source().inputStream()
                    ImageDecoder.newInstance(inputStream, options.cropBorders, displayProfile)
                } catch (e: Exception) {
                    null
                }

                if (nativeDecoder != null && nativeDecoder.width > 0 && nativeDecoder.height > 0) {
                    try {
                        val srcWidth = nativeDecoder.width
                        val srcHeight = nativeDecoder.height
                        val dstWidth = options.size.widthPx(options.scale) { srcWidth }
                        val dstHeight = options.size.heightPx(options.scale) { srcHeight }

                        sampleSize = DecodeUtils.calculateInSampleSize(
                            srcWidth = srcWidth,
                            srcHeight = srcHeight,
                            dstWidth = dstWidth,
                            dstHeight = dstHeight,
                            scale = options.scale,
                        )
                        bitmap = nativeDecoder.decode(sampleSize = sampleSize)
                    } finally {
                        nativeDecoder.recycle()
                    }
                }

                // 2. Fallback to BitmapFactory for system-supported formats
                if (bitmap == null) {
                    try {
                        val byteBuf = resources.source().peek().readByteArray()
                        val ops = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(byteBuf, 0, byteBuf.size, ops)

                        if (ops.outWidth > 0 && ops.outHeight > 0) {
                            val srcWidth = ops.outWidth
                            val srcHeight = ops.outHeight
                            val dstWidth = options.size.widthPx(options.scale) { srcWidth }
                            val dstHeight = options.size.heightPx(options.scale) { srcHeight }

                            sampleSize = DecodeUtils.calculateInSampleSize(
                                srcWidth = srcWidth,
                                srcHeight = srcHeight,
                                dstWidth = dstWidth,
                                dstHeight = dstHeight,
                                scale = options.scale,
                            )

                            val decodeOps = BitmapFactory.Options().apply {
                                inSampleSize = sampleSize
                                inPreferredConfig = if (options.bitmapConfig == Bitmap.Config.HARDWARE) {
                                    Bitmap.Config.ARGB_8888 // Decode to software first
                                } else {
                                    options.bitmapConfig
                                }
                            }
                            bitmap = BitmapFactory.decodeByteArray(byteBuf, 0, byteBuf.size, decodeOps)
                        }
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e) { "TachiyomiImageDecoder: BitmapFactory fallback failed" }
                    }
                }

                if (bitmap == null) {
                    logcat(LogPriority.ERROR) { "TachiyomiImageDecoder: Failed to decode bitmap via all methods" }
                    return@withPermit null
                }

                // KMK --> Enhancement Integration
                if (options.enhanced && !options.alreadyUpscaled) {
                    val preferences = Injekt.get<ReaderPreferences>()
                    val mangaId = options.mangaId
                    val chapterId = options.chapterId
                    val pageIndex = options.pageIndex
                    val pageVariant = options.pageVariant

                    if (mangaId != -1L && chapterId != -1L && pageIndex != -1) {
                        ImageEnhancementCache.init(context)

                        val enhancementMode = preferences.enhancementMode().get()
                        val isRemoteUpscaler = enhancementMode == EnhancementMode.REMOTE
                        val configHash = if (isRemoteUpscaler) {
                            val remoteHost = preferences.remoteUpscalerHost().get()
                            val remotePort = preferences.remoteUpscalerPort().get()
                            ImageEnhancementCache.getRemoteConfigHash(remoteHost, remotePort)
                        } else {
                            ImageEnhancementCache.getConfigHash(
                                noise = preferences.realCuganNoiseLevel().get(),
                                scale = preferences.realCuganScale().get(),
                                inputScale = 100,
                                model = preferences.realCuganModel().get(),
                                maxWidth = preferences.realCuganMaxSizeWidth().get(),
                                maxHeight = preferences.realCuganMaxSizeHeight().get(),
                                resizeEnabled = preferences.realCuganResizeLargeImage().get(),
                            )
                        }

                        // KMK --> Remote upscaler branch — routes images to a Python TUI server
                        if (isRemoteUpscaler) {
                            val remoteHost = preferences.remoteUpscalerHost().get()
                            val remotePort = preferences.remoteUpscalerPort().get()

                            // Check cache first (same cache path as local mode)
                            var usedRemoteCache = false
                            val cachedFile = ImageEnhancementCache.getCachedImage(mangaId, chapterId, pageIndex, configHash, pageVariant)
                            if (cachedFile != null) {
                                try {
                                    val cachedBitmap = BitmapFactory.decodeFile(cachedFile.absolutePath)
                                    if (cachedBitmap != null) {
                                        bitmap.recycle()
                                        bitmap = cachedBitmap
                                        usedRemoteCache = true
                                        // KMK -->
                                        UpscaleStats.recordCacheHit()
                                        // KMK <--
                                        // MIKO -->
                                        UpscaleEvents.cacheHit(chapterId, pageIndex)
                                        // MIKO <--
                                    }
                                } catch (e: Exception) {
                                    logcat(LogPriority.ERROR, e) { "TachiyomiImageDecoder: Failed to decode cached remote-enhanced image" }
                                }
                            }

                            // MIKO --> L19: the output limit would shrink the server's result back to
                            // about the page's own size: skip it before the request, as on the device
                            val skippedRemote = !usedRemoteCache &&
                                RemoteUpscaleSkip.shouldSkip(
                                    bitmap.width,
                                    bitmap.height,
                                    remoteHost,
                                    remotePort,
                                    "page $pageIndex of chapter $chapterId",
                                )
                            if (skippedRemote) UpscaleEvents.skipped(chapterId, pageIndex)
                            // MIKO <--
                            if (!usedRemoteCache/* MIKO --> */ && !skippedRemote/* MIKO <-- */) {
                                try {
                                    // KMK -->
                                    val enhanceStart = System.currentTimeMillis()
                                    val bytesInRemote = bitmap.byteCount.toLong()
                                    // KMK <--
                                    // MIKO --> R2.1: reports done, or the failure's cause, before
                                    // the original is kept below (the Coil job still succeeds)
                                    val remoteInput: Bitmap = bitmap
                                    val result = UpscaleEvents.trackRemote(chapterId, pageIndex) {
                                        RemoteUpscaler.process(remoteInput, remoteHost, remotePort)
                                    }
                                    // MIKO <--
                                    if (result != null) {
                                        var enhanced = result

                                        // Output resolution limit: the cached WebP caps each side
                                        // at MAX_WEBP_DIMENSION, on top of the GL texture limit.
                                        val textureLimit = minOf(GLUtil.DEVICE_TEXTURE_LIMIT, ImageEnhancementCache.MAX_WEBP_DIMENSION)
                                        if (enhanced.width > textureLimit || enhanced.height > textureLimit) {
                                            val widthRatio = textureLimit.toFloat() / enhanced.width
                                            val heightRatio = textureLimit.toFloat() / enhanced.height
                                            val downscaleRatio = min(widthRatio, heightRatio)
                                            val newWidth = (enhanced.width * downscaleRatio).toInt().coerceAtLeast(1)
                                            val newHeight = (enhanced.height * downscaleRatio).toInt().coerceAtLeast(1)
                                            val downscaled = nativeScaleBitmap(enhanced, newWidth, newHeight)
                                            if (downscaled != enhanced) {
                                                enhanced.recycle()
                                                enhanced = downscaled
                                            }
                                            // MIKO --> R2.4: limited by the device (C2-23)
                                            val limitedScale = enhanced.width.toFloat() / bitmap.width
                                            UpscaleEvents.limited(chapterId, pageIndex, limitedScale)
                                            // MIKO <--
                                        }

                                        ImageEnhancementCache.saveToCache(mangaId, chapterId, pageIndex, configHash, enhanced, pageVariant)
                                        if (bitmap != enhanced) bitmap.recycle()
                                        bitmap = enhanced
                                        // KMK -->
                                        UpscaleStats.recordEnhanced(UpscaleStats.MODE_REMOTE, System.currentTimeMillis() - enhanceStart, bytesInRemote, bitmap.byteCount.toLong())
                                        // KMK <--
                                    }
                                    // If remote returns null, keep original bitmap unenhanced
                                } catch (e: Exception) {
                                    // MIKO --> R2.8: the reader no longer needs this page; not a failure
                                    if (e is CancellationException) throw e
                                    // MIKO <--
                                    logcat(LogPriority.ERROR, e) { "TachiyomiImageDecoder: Remote upscaler failed" }
                                }
                            }
                        } else if (enhancementMode == EnhancementMode.LOCAL) {
                            // KMK --> Serve a previously-enhanced page (e.g. populated by the prefetch
                            // queue) from disk instead of re-running the model on every decode.
                            val cachedFile = ImageEnhancementCache.getCachedImage(mangaId, chapterId, pageIndex, configHash, pageVariant)
                            val skipped = ImageEnhancementCache.isSkipped(mangaId, chapterId, pageIndex, configHash, pageVariant)
                            if (cachedFile != null) {
                                try {
                                    val cachedBitmap = BitmapFactory.decodeFile(cachedFile.absolutePath)
                                    if (cachedBitmap != null) {
                                        bitmap.recycle()
                                        bitmap = cachedBitmap
                                        // KMK -->
                                        UpscaleStats.recordCacheHit()
                                        // KMK <--
                                        // MIKO -->
                                        UpscaleEvents.cacheHit(chapterId, pageIndex)
                                        // MIKO <--
                                    }
                                } catch (e: Exception) {
                                    logcat(LogPriority.ERROR, e) { "TachiyomiImageDecoder: Failed to decode cached enhanced image" }
                                }
                            } else if (skipped) {
                                // MIKO -->
                                UpscaleEvents.skipped(chapterId, pageIndex)
                                logcat(LogPriority.INFO) {
                                    "On-device enhancement: page $pageIndex of chapter $chapterId was skipped before " +
                                        "(larger than the final size or the device limit); not retried"
                                }
                                // MIKO <--
                            } else if (!skipped) {
                                try {
                                    val model = preferences.realCuganModel().get()
                                    val noise = preferences.realCuganNoiseLevel().get()
                                    // MIKO --> one rule for the scale each model really has, and
                                    // for the "Final size" box (LocalUpscaleSizing, unit-tested).
                                    // Both "skip" branches here were identical and silent: the
                                    // final retest saw 0 of 16 pages enhanced with nothing logged.
                                    val effectiveScale = UpscaleModels.effectiveScale(model, preferences.realCuganScale().get())
                                    val maxWidth = preferences.realCuganMaxSizeWidth().get()
                                    val maxHeight = preferences.realCuganMaxSizeHeight().get()
                                    val sizing = LocalUpscaleSizing.plan(bitmap.width, bitmap.height, effectiveScale, maxWidth, maxHeight)
                                    // L18: the result is shrunk to the texture/WebP limit after the
                                    // model runs; when that leaves less than 1.5x, skip it up front
                                    // instead of minutes of work kept at about the page's own size.
                                    val outputLimit = minOf(GLUtil.DEVICE_TEXTURE_LIMIT, ImageEnhancementCache.MAX_WEBP_DIMENSION)
                                    val inputWidth = (sizing as? LocalUpscaleSizing.Plan.Prescale)?.width ?: bitmap.width
                                    val inputHeight = (sizing as? LocalUpscaleSizing.Plan.Prescale)?.height ?: bitmap.height
                                    val beyondOutputLimit = sizing != LocalUpscaleSizing.Plan.TooLarge &&
                                        !LocalUpscaleSizing.isWorthEnhancing(inputWidth, inputHeight, effectiveScale, outputLimit)
                                    val shouldSkipEnhancement = sizing == LocalUpscaleSizing.Plan.TooLarge || beyondOutputLimit
                                    if (shouldSkipEnhancement) {
                                        ImageEnhancementCache.saveSkippedToCache(mangaId, chapterId, pageIndex, configHash, pageVariant)
                                        UpscaleEvents.skipped(chapterId, pageIndex)
                                        logcat(LogPriority.WARN) {
                                            if (beyondOutputLimit) {
                                                "On-device enhancement skipped page $pageIndex of chapter $chapterId: " +
                                                    "${inputWidth}x$inputHeight at ${effectiveScale}x would be shrunk to " +
                                                    "$outputLimit px per side (" +
                                                    LocalUpscaleSizing.outputScale(inputWidth, inputHeight, effectiveScale, outputLimit) +
                                                    "x), not worth enhancing"
                                            } else {
                                                "On-device enhancement skipped page $pageIndex of chapter $chapterId: " +
                                                    "${bitmap.width}x${bitmap.height} is larger than the final size " +
                                                    "${maxWidth}x$maxHeight (0 = no limit)"
                                            }
                                        }
                                    }
                                    // MIKO <--

                                    // Performance Mode
                                    val perfMode = preferences.realCuganPerformanceMode().get()
                                    val tileSleepMs = when (perfMode) {
                                        1, 2 -> 15
                                        else -> 0
                                    }
                                    val tileSize = when (perfMode) {
                                        1 -> 96
                                        2 -> 64
                                        else -> 128
                                    }

                                    // MIKO -->
                                    if (!shouldSkipEnhancement && sizing is LocalUpscaleSizing.Plan.Prescale) {
                                        val scaledBitmap = nativeScaleBitmap(bitmap, sizing.width, sizing.height)
                                        if (scaledBitmap != bitmap) {
                                            bitmap.recycle()
                                            bitmap = scaledBitmap
                                        }
                                    }
                                    // MIKO <--

                                    if (!shouldSkipEnhancement) {
                                        // KMK -->
                                        val enhanceStart = System.currentTimeMillis()
                                        val bytesInLocal = bitmap.byteCount.toLong()
                                        // KMK <--
                                        // MIKO -->
                                        UpscaleEvents.started(chapterId, pageIndex)
                                        // MIKO <--
                                        val initialized = when (model) {
                                            0 -> Waifu2x.initRealCugan(context, noise, effectiveScale, isPro = false, tileSleepMs = tileSleepMs, tileSize = tileSize)
                                            1 -> Waifu2x.initRealCugan(context, noise, effectiveScale, isPro = true, tileSleepMs = tileSleepMs, tileSize = tileSize)
                                            2 -> Waifu2x.initRealESRGAN(context, effectiveScale, tileSleepMs = tileSleepMs, tileSize = tileSize)
                                            3 -> Waifu2x.initNose(context, tileSleepMs = tileSleepMs, tileSize = tileSize)
                                            4 -> Waifu2x.initWaifu2x(context, noise, effectiveScale, tileSleepMs = tileSleepMs, tileSize = tileSize)
                                            5 -> Waifu2x.initWaifu2xUpconv7(context, noise, effectiveScale, tileSleepMs = tileSleepMs, tileSize = tileSize)
                                            else -> Waifu2x.initRealCugan(context, noise, effectiveScale, tileSleepMs = tileSleepMs, tileSize = tileSize)
                                        }

                                        if (initialized) {
                                            val processed = when (model) {
                                                0, 1 -> Waifu2x.processRealCugan(bitmap, pageIndex)
                                                2 -> Waifu2x.processRealESRGAN(bitmap, pageIndex)
                                                3 -> Waifu2x.processNose(bitmap, pageIndex)
                                                4, 5 -> Waifu2x.processWaifu2x(bitmap, pageIndex)
                                                else -> Waifu2x.processRealCugan(bitmap, pageIndex)
                                            }

                                            if (processed != null) {
                                                var result = ImageFilter.applyInkFilterIfEnabled(processed, Injekt.get())

                                                // Output resolution limit (prevent Canvas errors and
                                                // silent WebP encode failures above MAX_WEBP_DIMENSION)
                                                val textureLimit = minOf(GLUtil.DEVICE_TEXTURE_LIMIT, ImageEnhancementCache.MAX_WEBP_DIMENSION)
                                                if (result.width > textureLimit || result.height > textureLimit) {
                                                    val widthRatio = textureLimit.toFloat() / result.width
                                                    val heightRatio = textureLimit.toFloat() / result.height
                                                    val downscaleRatio = min(widthRatio, heightRatio)

                                                    val newWidth = (result.width * downscaleRatio).toInt().coerceAtLeast(1)
                                                    val newHeight = (result.height * downscaleRatio).toInt().coerceAtLeast(1)
                                                    val downscaled = nativeScaleBitmap(result, newWidth, newHeight)
                                                    if (downscaled != result) {
                                                        result.recycle()
                                                        result = downscaled
                                                    }
                                                    // MIKO --> R2.4: limited by the device (C2-23)
                                                    val limitedScale = result.width.toFloat() / bitmap.width
                                                    UpscaleEvents.limited(chapterId, pageIndex, limitedScale)
                                                    // MIKO <--
                                                }

                                                ImageEnhancementCache.saveToCache(mangaId, chapterId, pageIndex, configHash, result, pageVariant)
                                                if (bitmap != result) bitmap.recycle()
                                                bitmap = result
                                                // KMK -->
                                                UpscaleStats.recordEnhanced(UpscaleStats.MODE_LOCAL, System.currentTimeMillis() - enhanceStart, bytesInLocal, bitmap.byteCount.toLong())
                                                // KMK <--
                                                // MIKO -->
                                                UpscaleEvents.done(chapterId, pageIndex)
                                                // MIKO <--
                                            } else {
                                                // MIKO -->
                                                logcat(LogPriority.ERROR) {
                                                    "On-device enhancement of page $pageIndex of chapter $chapterId failed " +
                                                        "(${UpscaleModels.displayName(model)} ${effectiveScale}x); original kept"
                                                }
                                                UpscaleEvents.failed(chapterId, pageIndex, detail = "native")
                                                // MIKO <--
                                            }
                                        } else {
                                            // MIKO -->
                                            logcat(LogPriority.ERROR) {
                                                "On-device model ${UpscaleModels.displayName(model)} ${effectiveScale}x " +
                                                    "(noise $noise) failed to load; page $pageIndex of chapter $chapterId kept as is"
                                            }
                                            UpscaleEvents.failed(chapterId, pageIndex, detail = "model init")
                                            // MIKO <--
                                        }
                                    }
                                } catch (e: Exception) {
                                    // MIKO --> R2.8: the reader no longer needs this page; not a failure
                                    if (e is CancellationException) throw e
                                    // MIKO <--
                                    logcat(LogPriority.ERROR, e) { "TachiyomiImageDecoder: Failed to enhance image on-the-fly" }
                                    // MIKO -->
                                    UpscaleEvents.failed(chapterId, pageIndex, detail = e.message)
                                    // MIKO <--
                                }
                            }
                        }
                    }
                }
                // KMK <-- Enhancement Integration

                // MIKO --> R2.8: an enhanced page (up to the device's texture limit, ~100 MB for a
                // 2x long-strip page) is made a hardware bitmap here, on the decoder thread. As a
                // software bitmap it was uploaded by RenderThread inside the frame that first drew
                // it, with the main thread waiting in syncAndDrawFrame (the C2-31 ANR stack).
                val enhancedOutput = options.enhanced || options.alreadyUpscaled
                val mayUseHardware = ImageUtil.canUseHardwareBitmap(bitmap) ||
                    (
                        enhancedOutput &&
                            UpscaleSchedule.enhancedMayUseHardware(
                                width = bitmap.width,
                                height = bitmap.height,
                                deviceTextureLimit = GLUtil.DEVICE_TEXTURE_LIMIT,
                                userThreshold = ImageUtil.hardwareBitmapThreshold,
                                safeDefaultThreshold = GLUtil.SAFE_TEXTURE_LIMIT,
                                hardwareUnsupported = ImageUtil.HARDWARE_BITMAP_UNSUPPORTED,
                            )
                        )
                if (options.bitmapConfig == Bitmap.Config.HARDWARE && mayUseHardware) {
                    // MIKO <--
                    val hwBitmap = bitmap.copy(Bitmap.Config.HARDWARE, false)
                    if (hwBitmap != null) {
                        bitmap.recycle()
                        bitmap = hwBitmap
                    }
                }

                DecodeResult(
                    image = bitmap.asImage(),
                    isSampled = sampleSize > 1,
                )
            } catch (e: Exception) {
                // MIKO --> R2.8
                if (e is CancellationException) throw e
                // MIKO <--
                logcat(LogPriority.ERROR, e) { "TachiyomiImageDecoder: Critical failure during decode" }
                null
            }
        }
    }

    class Factory : Decoder.Factory {

        override fun create(result: SourceFetchResult, options: Options, imageLoader: ImageLoader): Decoder? {
            return if (options.customDecoder || isApplicable(result.source.source())) {
                TachiyomiImageDecoder(result.source, options)
            } else {
                null
            }
        }

        private fun isApplicable(source: BufferedSource): Boolean {
            val type = source.peek().inputStream().buffered().use { stream ->
                ImageUtil.findImageType(stream)
            }
            // SY -->
            source.peek().inputStream().use { stream ->
                if (CbzCrypto.detectCoverImageArchive(stream)) return true
            }
            // SY <--
            return when (type) {
                ImageUtil.ImageType.AVIF, ImageUtil.ImageType.JXL, ImageUtil.ImageType.HEIF -> true
                else -> false
            }
        }

        override fun equals(other: Any?) = other is Factory

        override fun hashCode() = javaClass.hashCode()
    }

    companion object {
        var displayProfile: ByteArray? = null
        // KMK -->
        private val decodeSemaphore = Semaphore(1)
        // KMK <--
    }
}

// KMK -->
private fun nativeScaleBitmap(
    source: Bitmap,
    targetWidth: Int,
    targetHeight: Int,
): Bitmap {
    if (source.width == targetWidth && source.height == targetHeight) return source
    return Waifu2x.scaleBitmapNative(
        source,
        max(1, targetWidth),
        max(1, targetHeight),
    ) ?: Bitmap.createScaledBitmap(
        source,
        max(1, targetWidth),
        max(1, targetHeight),
        true,
    )
}
// KMK <--
