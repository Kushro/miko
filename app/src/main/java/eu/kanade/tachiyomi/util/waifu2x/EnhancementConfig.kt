package eu.kanade.tachiyomi.util.waifu2x

// KMK -->
/**
 * Enhancement pipeline modes, persisted in `ReaderPreferences.enhancementMode()`.
 * Legacy mode 1 (DOWNLOAD_ONLY) was removed; it migrates to [LOCAL] + `enhanceOnDownload()`.
 */
object EnhancementMode {
    const val NONE = 0
    const val LOCAL = 2
    const val REMOTE = 3
}

/**
 * How images reach the remote upscaler, persisted in `ReaderPreferences.remoteUpscaleStrategy()`.
 * Batch strategies are driven by the prefetch queue; the visible page always uses a
 * single-image/url request for instant feedback.
 */
object RemoteUpscaleStrategy {
    /** One request per image (POST /upscale). */
    const val IMAGE = 0

    /** Several images per request (POST /upscale/batch). */
    const val BATCH_IMAGE = 1

    /** The server downloads the image itself (POST /upscale/url). */
    const val URL = 2

    /** The server downloads a batch of URLs itself (POST /upscale/batch/url). */
    const val BATCH_URL = 3
}

/**
 * LEGACY reader status-overlay variants, persisted in `ReaderPreferences.enhancementOverlayType()`.
 * -1 means "pending migration from the legacy detail-level pref". Only read by
 * `UpscaleIndicatorLegacyMigration` now; the reader shows [UpscaleIndicatorStyle].
 */
object EnhancementOverlayType {
    const val OFF = 0

    /** Type A — thin progress bar only. */
    const val BAR = 1

    /** Type B — progress bar plus a compact "ready/total" counter. */
    const val COUNTER = 2

    /** Type C — panel with a readable sentence, bar and live processing status. */
    const val DETAILED = 3

    /** Type D — circular percentage ring. */
    const val RING = 4
}

// MIKO --> R2.3
/** The one reader progress indicator, persisted in `ReaderPreferences.upscaleIndicator()`. */
object UpscaleIndicatorStyle {
    const val OFF = 0
    const val COMPACT = 1
    const val DETAILED = 2

    /**
     * The style an upgrade writes from the old overlay variant: the panel becomes the detailed
     * indicator; the bar, the counter, the ring, "off" and "never set" all become the compact
     * one, once (design 2.4.3: a deliberate "off" can't be told apart from the old default).
     */
    fun fromLegacyOverlay(legacyType: Int): Int =
        if (legacyType == EnhancementOverlayType.DETAILED) DETAILED else COMPACT
}
// MIKO <--

/** Local NCNN model catalog; the index is the `ReaderPreferences.realCuganModel()` value. */
object UpscaleModels {
    const val REAL_CUGAN_SE = 0
    const val REAL_CUGAN_PRO = 1
    const val REAL_ESRGAN = 2
    const val REAL_CUGAN_NOSE = 3
    const val WAIFU2X = 4
    const val WAIFU2X_FAST = 5

    val names = listOf(
        "Real-CUGAN SE",
        "Real-CUGAN Pro",
        "Real-ESRGAN",
        "Real-CUGAN Nose",
        "Waifu2x",
        "Waifu2x (Fast)",
    )

    fun displayName(index: Int): String = names.getOrElse(index) { names[REAL_CUGAN_SE] }

    // MIKO -->
    /**
     * The scales whose model files ship for [model]. Nose and both Waifu2x variants only have
     * 2x networks; Real-CUGAN Pro has no 4x.
     */
    fun supportedScales(model: Int): List<Int> = when (model) {
        REAL_CUGAN_NOSE, WAIFU2X, WAIFU2X_FAST -> listOf(2)
        REAL_CUGAN_PRO -> listOf(2, 3)
        else -> listOf(2, 3, 4)
    }

    /**
     * The scale to run [model] at when the stored preference says [requested]. The preference
     * is shared by every model and keeps the last chip picked, so switching from Real-CUGAN 4x
     * to Waifu2x left 4 stored: the native side then loaded the 2x network into a 4x output
     * buffer (Waifu2x), or looked for an `up4x` file that doesn't exist (Pro). Every on-device
     * caller goes through this instead.
     */
    fun effectiveScale(model: Int, requested: Int): Int {
        val supported = supportedScales(model)
        return requested.coerceIn(supported.first(), supported.last())
    }
    // MIKO <--
}

/**
 * True when the URL is something the remote upscaler server could download by itself:
 * http(s) and not a device-local placeholder some sources use for streamed pages.
 */
fun String.isUsableRemoteUrl(): Boolean =
    startsWith("http", ignoreCase = true) && !contains("127.0.0.1") && !contains("localhost")
// KMK <--
