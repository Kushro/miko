package eu.kanade.tachiyomi.data.download

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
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
import eu.kanade.tachiyomi.util.waifu2x.Waifu2x
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadUpscaleProgress
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadUpscaleRules
import eu.kanade.tachiyomi.util.waifu2x.progress.FailCause
import eu.kanade.tachiyomi.util.waifu2x.progress.SkipReason
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleResult
import eu.kanade.tachiyomi.util.waifu2x.progress.captureUpscaleFailure
import eu.kanade.tachiyomi.util.waifu2x.progress.classifyUpscaleFailure
import eu.kanade.tachiyomi.util.waifu2x.progress.withUpscaleTraffic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.core.archive.archiveReader
import tachiyomi.core.common.util.system.logcat
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Handles image enhancement during chapter download and metadata tracking
 * for skipping re-enhancement when the reader loads previously-upscaled chapters.
 */
object DownloadEnhancer {

    // MIKO -->
    /** Metadata file name stored in each enhanced chapter directory */
    private const val ENHANCED_MARKER = ".miko_enhanced"

    /**
     * Marker written by older KomikkUP builds. Only read, never written, so chapters that were
     * already upscaled before the rebrand are not re-processed on first open.
     */
    private const val LEGACY_ENHANCED_MARKER = ".komikkup_enhanced"

    /**
     * R2.5: the image files of a chapter already enhanced, one name per line, written as each one
     * is. "Enhance now" and a resumed download skip them, so no file is upscaled twice.
     */
    const val ENHANCED_FILES = ".miko_enhanced_files"

    /** Guards the read-modify-write of [ENHANCED_FILES]: a download enhances pages in parallel. */
    private val enhancedFilesLock = Any()
    // MIKO <--

    /**
     * Enhances a single downloaded image file in-place.
     * Reads the file, applies the current enhancement model, and overwrites it.
     * Returns true if enhancement was applied successfully.
     */
    suspend fun enhanceImage(
        context: Context,
        imageFile: UniFile,
        preferences: ReaderPreferences,
        pageIndex: Int,
        // MIKO --> R2.5: with a chapter id, the page's progress and result reach the store.
        chapterId: Long? = null,
    ): Boolean = enhancePage(context, listOf(imageFile), preferences, pageIndex, chapterId)

    /**
     * MIKO: enhances every image file of one page in place — the parts of a split tall page
     * included — and reports one result for the page (see [DownloadUpscaleRules.pageResult]):
     * enhanced only when every part is. Returns whether the page counts as enhanced.
     */
    suspend fun enhancePage(
        context: Context,
        files: List<UniFile>,
        preferences: ReaderPreferences,
        pageIndex: Int,
        chapterId: Long? = null,
        /** Names of files enhanced already: counted as done, never upscaled again. */
        alreadyEnhanced: Set<String> = emptySet(),
        /** The chapter folder: each file enhanced here is added to its [ENHANCED_FILES]. */
        chapterDir: UniFile? = null,
        /** Called for each file rewritten, even when another part of the page then fails. */
        onFileEnhanced: () -> Unit = {},
    ): Boolean {
        if (chapterId != null) DownloadUpscaleProgress.onPageStarted(chapterId, pageIndex)
        val result = try {
            val parts = mutableListOf<UpscaleResult>()
            for (file in files) {
                val name = file.name
                if (name != null && name in alreadyEnhanced) {
                    parts += UpscaleResult.Done(cacheHit = true)
                    continue
                }
                // MIKO --> F-34: a remote request's bytes count for this chapter's history row
                val part = withUpscaleTraffic(chapterId) { enhanceImageResult(context, file, preferences, pageIndex) }
                // MIKO <--
                parts += part
                if (part is UpscaleResult.Done) {
                    onFileEnhanced()
                    if (chapterDir != null && name != null) addEnhancedFiles(chapterDir, setOf(name))
                }
                // The page has failed already; the next parts would only wait out the same error.
                if (part is UpscaleResult.Failed) break
            }
            DownloadUpscaleRules.pageResult(parts)
        } catch (e: CancellationException) {
            if (chapterId != null) DownloadUpscaleProgress.onPageSettled(chapterId, pageIndex)
            throw e
        }
        if (chapterId != null) DownloadUpscaleProgress.onPageResult(chapterId, pageIndex, result)
        return result is UpscaleResult.Done
    }

    /** One page, with why it was not enhanced when it wasn't. */
    private suspend fun enhanceImageResult(
        context: Context,
        imageFile: UniFile,
        preferences: ReaderPreferences,
        pageIndex: Int,
    ): UpscaleResult = withContext(Dispatchers.IO) {
        // MIKO <--
        // KMK --> Remote mode: upscale the file via the server instead of the local NCNN models.
        if (preferences.enhancementMode().get() == EnhancementMode.REMOTE) {
            return@withContext enhanceImageRemote(imageFile, preferences)
        }
        // KMK <--
        try {
            val model = preferences.realCuganModel().get()
            val noise = preferences.realCuganNoiseLevel().get()
            val scale = preferences.realCuganScale().get()
            val perfMode = preferences.realCuganPerformanceMode().get()
            val maxWidth = preferences.realCuganMaxSizeWidth().get()
            val maxHeight = preferences.realCuganMaxSizeHeight().get()

            // Decode the original image
            val originalBitmap = withContext(Dispatchers.IO) {
                imageFile.openInputStream().use { inputStream ->
                    BitmapFactory.decodeStream(inputStream)
                }
            } ?: return@withContext UpscaleResult.Failed(FailCause.DECODE)

            var bitmap = originalBitmap

            // Determine effective scale based on model
            // MIKO --> Nose and both Waifu2x models only do 2x, Pro tops out at 3x.
            val effectiveScale = UpscaleModels.effectiveScale(model, scale)
            // MIKO <--

            // Check target resolution
            val targetWidth = if (maxWidth > 0) maxWidth else Int.MAX_VALUE
            val targetHeight = if (maxHeight > 0) maxHeight else Int.MAX_VALUE
            val hasTargetResolution = maxWidth > 0 || maxHeight > 0
            val exceedsLimit = hasTargetResolution &&
                (bitmap.width > targetWidth || bitmap.height > targetHeight)

            // If image exceeds limit and we're not resizing, skip
            val shouldResize = preferences.realCuganResizeLargeImage().get()
            if (exceedsLimit && !shouldResize) {
                bitmap.recycle()
                return@withContext UpscaleResult.Skipped(SkipReason.TOO_LARGE)
            }

            // MIKO --> L18: the result is shrunk to the texture/WebP limit below; when that leaves
            // less than 1.5x, skip the page before the model runs instead of after minutes of work.
            val outputLimit = minOf(GLUtil.DEVICE_TEXTURE_LIMIT, ImageEnhancementCache.MAX_WEBP_DIMENSION)
            if (!LocalUpscaleSizing.isWorthEnhancing(bitmap.width, bitmap.height, effectiveScale, outputLimit)) {
                logcat(LogPriority.WARN) {
                    "DownloadEnhancer: skipped page $pageIndex: ${bitmap.width}x${bitmap.height} at ${effectiveScale}x " +
                        "would be shrunk to $outputLimit px per side, not worth enhancing"
                }
                bitmap.recycle()
                return@withContext UpscaleResult.Skipped(SkipReason.TOO_LARGE)
            }
            // MIKO <--

            // Performance mode
            val tileSleepMs = when (perfMode) {
                1, 2 -> 15
                else -> 0
            }
            val tileSize = when (perfMode) {
                1 -> 96
                2 -> 64
                else -> 128
            }

            // Initialize the model
            val initialized = when (model) {
                0 -> Waifu2x.initRealCugan(context, noise, effectiveScale, isPro = false, tileSleepMs = tileSleepMs, tileSize = tileSize)
                1 -> Waifu2x.initRealCugan(context, noise, effectiveScale, isPro = true, tileSleepMs = tileSleepMs, tileSize = tileSize)
                2 -> Waifu2x.initRealESRGAN(context, effectiveScale, tileSleepMs = tileSleepMs, tileSize = tileSize)
                3 -> Waifu2x.initNose(context, tileSleepMs = tileSleepMs, tileSize = tileSize)
                4 -> Waifu2x.initWaifu2x(context, noise, effectiveScale, tileSleepMs = tileSleepMs, tileSize = tileSize)
                5 -> Waifu2x.initWaifu2xUpconv7(context, noise, effectiveScale, tileSleepMs = tileSleepMs, tileSize = tileSize)
                else -> Waifu2x.initRealCugan(context, noise, effectiveScale, tileSleepMs = tileSleepMs, tileSize = tileSize)
            }

            if (!initialized) {
                bitmap.recycle()
                return@withContext UpscaleResult.Failed(FailCause.DECODE, "model init")
            }

            // Process the image
            val processed = when (model) {
                0, 1 -> Waifu2x.processRealCugan(bitmap, pageIndex)
                2 -> Waifu2x.processRealESRGAN(bitmap, pageIndex)
                3 -> Waifu2x.processNose(bitmap, pageIndex)
                4, 5 -> Waifu2x.processWaifu2x(bitmap, pageIndex)
                else -> Waifu2x.processRealCugan(bitmap, pageIndex)
            }

            if (processed != null) {
                var result = ImageFilter.applyInkFilterIfEnabled(processed, Injekt.get())

                // Output resolution limit (prevent Canvas errors)
                // Cap at the WebP encoder limit too: compress() fails silently above it and
                // openOutputStream() has already truncated the downloaded file at that point.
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
                }

                // Write enhanced bitmap back to file
                val compressFormat = detectCompressFormat(imageFile)
                imageFile.openOutputStream().use { outputStream ->
                    result.compress(compressFormat, 95, outputStream)
                }

                if (bitmap != result) bitmap.recycle()
                result.recycle()
                UpscaleResult.Done()
            } else {
                bitmap.recycle()
                UpscaleResult.Failed(FailCause.DECODE)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logcat(LogPriority.ERROR, e) { "DownloadEnhancer: Failed to enhance image" }
            UpscaleResult.Failed(FailCause.DECODE, e.message)
        }
    }

    /**
     * Enhances a single downloaded image file in-place via the remote upscale server.
     */
    private suspend fun enhanceImageRemote(
        imageFile: UniFile,
        preferences: ReaderPreferences,
    ): UpscaleResult = withContext(Dispatchers.IO) {
        val host = preferences.remoteUpscalerHost().get()
        val port = preferences.remoteUpscalerPort().get()
        try {
            if (host.isBlank()) return@withContext UpscaleResult.Failed(FailCause.NOT_CONFIGURED)

            // Upload the file as downloaded; the server decodes it, so there's no need to decode
            // it here and re-encode it as a (larger) PNG first.
            val originalBytes = imageFile.openInputStream().use { it.readBytes() }

            // MIKO --> L19: the output limit below would shrink the server's result back to about
            // the page's own size (read from its header): skip it before the upload
            if (RemoteUpscaleSkip.shouldSkip(originalBytes, host, port, "downloaded page ${imageFile.name}")) {
                return@withContext UpscaleResult.Skipped(SkipReason.TOO_LARGE)
            }
            // MIKO <--

            // MIKO --> R2.5: keep the cause the upscaler recorded instead of a bare "no"
            val (raw, failure) = captureUpscaleFailure { RemoteUpscaler.processRaw(originalBytes, host, port) }
            if (raw == null) return@withContext failure ?: UpscaleResult.Failed(FailCause.SERVER_ERROR)
            // MIKO <--

            // Fast path: the server's output already has this file's format and nothing needs the
            // pixels (no ink filter) — write the bytes as they are, reading only the header.
            val extension = imageFile.name?.substringAfterLast('.', "")?.lowercase()
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
            val sameFormat = when (bounds.outMimeType) {
                "image/png" -> extension == "png"
                "image/webp" -> extension == "webp"
                "image/jpeg" -> extension == "jpg" || extension == "jpeg"
                else -> false
            }
            if (sameFormat && !preferences.inkFilter().get()) {
                val fitted = ImageEnhancementCache.displayableBytes(raw)
                if (fitted === raw) {
                    imageFile.openOutputStream().use { it.write(raw) }
                    return@withContext UpscaleResult.Done()
                }
            }

            val processed = BitmapFactory.decodeByteArray(raw, 0, raw.size)
            if (processed != null) {
                var result = ImageFilter.applyInkFilterIfEnabled(processed, Injekt.get())

                // Cap at the WebP encoder limit too: compress() fails silently above it and
                // openOutputStream() has already truncated the downloaded file at that point.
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
                }

                val compressFormat = detectCompressFormat(imageFile)
                imageFile.openOutputStream().use { outputStream ->
                    result.compress(compressFormat, 95, outputStream)
                }

                if (processed != result) processed.recycle()
                result.recycle()
                UpscaleResult.Done()
            } else {
                UpscaleResult.Failed(FailCause.DECODE)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logcat(LogPriority.ERROR, e) { "DownloadEnhancer: Failed to enhance image via remote server" }
            val cause = classifyUpscaleFailure(e)
            UpscaleResult.Failed(cause, if (cause.isServerUnreachable) "$host:$port" else e.message)
        }
    }

    /**
     * Writes the enhancement metadata file to a chapter directory.
     * Records the config hash so the reader can check if a chapter was
     * already enhanced with the current settings.
     */
    fun writeEnhancedMarker(chapterDir: UniFile, configHash: String) {
        try {
            val marker = chapterDir.createFile(ENHANCED_MARKER) ?: return
            marker.openOutputStream().bufferedWriter().use { writer ->
                writer.write(configHash)
            }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "DownloadEnhancer: Failed to write enhanced marker" }
        }
    }

    /**
     * Writes the enhancement metadata file to a chapter directory (File variant).
     */
    fun writeEnhancedMarker(chapterDir: File, configHash: String) {
        try {
            val marker = File(chapterDir, ENHANCED_MARKER)
            marker.writeText(configHash)
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "DownloadEnhancer: Failed to write enhanced marker" }
        }
    }

    /**
     * Reads the enhancement config hash from a chapter directory.
     * Returns null if the chapter was not enhanced or the marker is missing.
     */
    fun readEnhancedConfigHash(chapterDir: UniFile): String? {
        // MIKO --> R2.5: a CBZ carries the marker inside the archive; `findFile` on a file never
        // finds it, so enhanced CBZ downloads used to read as not enhanced.
        if (chapterDir.isFile) return readArchiveMarker(chapterDir)
        // MIKO <--
        return try {
            // MIKO --> accept the legacy KomikkUP marker as well
            val marker = chapterDir.findFile(ENHANCED_MARKER)
                ?: chapterDir.findFile(LEGACY_ENHANCED_MARKER)
                ?: return null
            // MIKO <--
            marker.openInputStream().bufferedReader().use { it.readLine() }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Reads the enhancement config hash from a chapter directory (File variant).
     */
    fun readEnhancedConfigHash(chapterDir: File): String? {
        return try {
            // MIKO --> accept the legacy KomikkUP marker as well
            val marker = File(chapterDir, ENHANCED_MARKER)
                .takeIf { it.exists() }
                ?: File(chapterDir, LEGACY_ENHANCED_MARKER)
            // MIKO <--
            if (marker.exists()) marker.readText().trim() else null
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Computes the current enhancement config hash, matching the format used by
     * ImageEnhancementCache.getConfigHash plus the model type. Mode-aware: remote mode (3) uses the
     * server host/port hash so download markers line up with the reader's remote cache keys.
     */
    fun computeConfigHash(preferences: ReaderPreferences): String {
        if (preferences.enhancementMode().get() == EnhancementMode.REMOTE) {
            val host = preferences.remoteUpscalerHost().get()
            val port = preferences.remoteUpscalerPort().get()
            return ImageEnhancementCache.getRemoteConfigHash(host, port)
        }
        return ImageEnhancementCache.getConfigHash(
            noise = preferences.realCuganNoiseLevel().get(),
            scale = preferences.realCuganScale().get(),
            inputScale = preferences.realCuganInputScale().get(),
            model = preferences.realCuganModel().get(),
            maxWidth = preferences.realCuganMaxSizeWidth().get(),
            maxHeight = preferences.realCuganMaxSizeHeight().get(),
            resizeEnabled = preferences.realCuganResizeLargeImage().get(),
        )
    }

    // MIKO --> R2.5
    /** True for the "enhanced" marker files, current or legacy. */
    fun isMarker(name: String?): Boolean = name == ENHANCED_MARKER || name == LEGACY_ENHANCED_MARKER

    /** The marker or the list of enhanced files: bookkeeping, not a page. */
    fun isBookkeeping(name: String?): Boolean = isMarker(name) || name == ENHANCED_FILES

    /** The enhanced files [ENHANCED_FILES] lists among [listing] (a chapter folder), or null without one. */
    fun readEnhancedFiles(listing: List<UniFile>): Set<String>? {
        val file = listing.firstOrNull { it.name == ENHANCED_FILES } ?: return null
        return try {
            file.openInputStream().bufferedReader().use { DownloadUpscaleRules.parseEnhancedFiles(it.readText()) }
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "DownloadEnhancer: could not read the list of enhanced files" }
            null
        }
    }

    /** Adds [names] to the list of enhanced files of [chapterDir]. The list only ever grows. */
    fun addEnhancedFiles(chapterDir: UniFile, names: Set<String>) {
        if (names.isEmpty()) return
        synchronized(enhancedFilesLock) {
            try {
                val existing = chapterDir.findFile(ENHANCED_FILES)
                val current = existing?.let { readEnhancedFiles(listOf(it)) }.orEmpty()
                val next = current + names
                if (next.size == current.size && existing != null) return
                val file = existing ?: chapterDir.createFile(ENHANCED_FILES) ?: return
                // Never shorter than what was there: a provider that opens "w" without truncating
                // can't leave a stale tail behind.
                file.openOutputStream().bufferedWriter().use { it.write(DownloadUpscaleRules.encodeEnhancedFiles(next)) }
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "DownloadEnhancer: could not update the list of enhanced files" }
            }
        }
    }

    private fun readArchiveMarker(archive: UniFile): String? = try {
        archive.archiveReader(Injekt.get<Application>()).use { reader ->
            (reader.getInputStream(ENHANCED_MARKER) ?: reader.getInputStream(LEGACY_ENHANCED_MARKER))
                ?.bufferedReader()
                ?.use { it.readLine()?.trim() }
        }
    } catch (e: Exception) {
        null
    }
    // MIKO <--

    private fun detectCompressFormat(file: UniFile): Bitmap.CompressFormat {
        val name = file.name?.lowercase() ?: return Bitmap.CompressFormat.JPEG
        return when {
            name.endsWith(".png") -> Bitmap.CompressFormat.PNG
            name.endsWith(".webp") -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            else -> Bitmap.CompressFormat.JPEG
        }
    }

    private fun nativeScaleBitmap(
        source: Bitmap,
        targetWidth: Int,
        targetHeight: Int,
    ): Bitmap {
        if (source.width == targetWidth && source.height == targetHeight) return source
        return Waifu2x.scaleBitmapNative(source, max(1, targetWidth), max(1, targetHeight))
            ?: Bitmap.createScaledBitmap(source, max(1, targetWidth), max(1, targetHeight), true)
    }
}
