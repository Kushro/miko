package eu.kanade.tachiyomi.util.waifu2x

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * MIKO — what the reader's on-device path does with a page before running the model, given the
 * "Final size" box (`realCuganMaxSizeWidth/Height`, 0 = no limit on that side).
 *
 * Extracted unchanged from `TachiyomiImageDecoder` so it can be tested and logged: a page already
 * larger than the box is not enhanced (upscaling it could only end smaller than the original),
 * and a page whose upscaled size would overflow the box is shrunk first so the result fits.
 * With the default 1600 × 1600 box this skips every long-strip (webtoon) page, which is what the
 * final retest saw as "0 of 16 enhanced"; the decoder now says so in logcat.
 */
object LocalUpscaleSizing {

    sealed interface Plan {
        /** Run the model on the page as it is. */
        data object AsIs : Plan

        /** Shrink the page to [width] × [height] first so the result fits the box. */
        data class Prescale(val width: Int, val height: Int) : Plan

        /** The page is already larger than the box; leave it unenhanced. */
        data object TooLarge : Plan
    }

    fun plan(width: Int, height: Int, scale: Int, maxWidth: Int, maxHeight: Int): Plan {
        if (maxWidth <= 0 && maxHeight <= 0) return Plan.AsIs
        val boxWidth = if (maxWidth > 0) maxWidth else Int.MAX_VALUE
        val boxHeight = if (maxHeight > 0) maxHeight else Int.MAX_VALUE
        if (width > boxWidth || height > boxHeight) return Plan.TooLarge

        val ratio = min(
            boxWidth / (width * scale.toFloat()),
            boxHeight / (height * scale.toFloat()),
        )
        if (ratio !in 0f..<1f) return Plan.AsIs
        return Plan.Prescale(
            width = max(1, (width * ratio).roundToInt()),
            height = max(1, (height * ratio).roundToInt()),
        )
    }

    /**
     * L18: below this, a result shrunk to fit [outputScale]'s limit is not worth the model's
     * time. The phone retest ran a 900 × 16000 page at 2x for 6.5 minutes and kept 921 × 16382,
     * a 1.02x "enhancement".
     */
    const val MIN_USEFUL_SCALE = 1.5f

    /**
     * The scale a [width] × [height] page really ends up with at [scale] when every side of the
     * result must stay within [limit] (the device texture limit or WebP's 16383 px, the lower of
     * the two); the result is shrunk to fit after the model runs.
     */
    fun outputScale(width: Int, height: Int, scale: Int, limit: Int): Float {
        if (width <= 0 || height <= 0) return scale.toFloat()
        return minOf(scale.toFloat(), limit.toFloat() / width, limit.toFloat() / height)
    }

    /**
     * False when the limit would shrink the result to less than [MIN_USEFUL_SCALE] (or below
     * [scale] itself for a scale under it): the page should be skipped before the model runs,
     * not enhanced for minutes and then thrown back to about its own size.
     */
    fun isWorthEnhancing(width: Int, height: Int, scale: Int, limit: Int): Boolean =
        outputScale(width, height, scale, limit) >= minOf(scale.toFloat(), MIN_USEFUL_SCALE)

    /**
     * What the "Final size" fields accept (L18). 0 is in range: it means no limit on that side,
     * as [plan] reads it; the old 1..99999 refused it and left whatever was typed before (often 1,
     * which skipped every page).
     */
    val FINAL_SIZE_RANGE = 0..99999
}
