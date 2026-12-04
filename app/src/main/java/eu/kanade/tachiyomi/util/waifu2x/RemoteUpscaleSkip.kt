package eu.kanade.tachiyomi.util.waifu2x

import android.graphics.BitmapFactory
import eu.kanade.tachiyomi.util.system.GLUtil
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * MIKO — L19: checks a page against [RemoteUpscaleSizing] before it is sent to the server, so
 * a page whose result would be shrunk back to about its own size is skipped up front (WARN log,
 * [eu.kanade.tachiyomi.util.waifu2x.progress.SkipReason.TOO_LARGE]) like the on-device path does.
 * Callers that cannot know the page size up front (URL strategies) do not call this and keep
 * sending every page.
 */
object RemoteUpscaleSkip {

    /** The side limit every result is shrunk to on the phone (see [ImageEnhancementCache.displayableBytes]). */
    val outputLimit: Int
        get() = minOf(GLUtil.DEVICE_TEXTURE_LIMIT, ImageEnhancementCache.MAX_WEBP_DIMENSION)

    /** Width and height from the image header of [bytes], without decoding it; null if unreadable. */
    fun boundsOf(bytes: ByteArray): Pair<Int, Int>? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        return (options.outWidth to options.outHeight).takeIf { it.first > 0 && it.second > 0 }
    }

    /**
     * True when a [width] × [height] page should not be sent to [host]:[port]; logs why. Asks
     * the server's `/status` for its scale only when the answer depends on it.
     */
    suspend fun shouldSkip(width: Int, height: Int, host: String, port: Int, what: String): Boolean {
        val limit = outputLimit
        val serverScale = if (RemoteUpscaleSizing.dependsOnScale(width, height, limit)) {
            RemoteUpscaler.knownServerScale(host, port)
        } else {
            null
        }
        if (RemoteUpscaleSizing.isWorthEnhancing(width, height, serverScale, limit)) return false
        logcat(LogPriority.WARN) {
            val atScale = if (serverScale != null) {
                "at the server's ${serverScale}x would be shrunk to $limit px per side (" +
                    LocalUpscaleSizing.outputScale(width, height, serverScale, limit) + "x)"
            } else {
                "is larger than $limit px per side at any scale"
            }
            "Server enhancement skipped $what: ${width}x$height $atScale, not worth enhancing"
        }
        return true
    }

    /** [shouldSkip] for encoded [bytes]; false when their size can't be read from the header. */
    suspend fun shouldSkip(bytes: ByteArray, host: String, port: Int, what: String): Boolean {
        val (width, height) = boundsOf(bytes) ?: return false
        return shouldSkip(width, height, host, port, what)
    }
}
