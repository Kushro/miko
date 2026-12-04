package eu.kanade.tachiyomi.util.waifu2x

/**
 * MIKO — a last look at an enhanced image before it replaces anything.
 *
 * A broken upscale can still hand back a bitmap of the right size: the phone test of phase 4a
 * saved a solid-white 1766 × 2560 cover with no error logged. An image whose every pixel has the
 * same colour is never a real cover or page, so it is treated as a failure.
 */
object EnhancedImageCheck {

    /** How far apart, per channel, two pixels may be and still count as the same colour (JPEG noise). */
    const val DEFAULT_TOLERANCE = 2

    /**
     * True when [pixels] (packed ARGB, as `Bitmap.getPixels` returns them) hold a single colour
     * within [tolerance] on every RGB channel, or hold nothing at all. Alpha is ignored: what is
     * checked is what a JPEG would keep.
     */
    fun isBlank(pixels: IntArray, tolerance: Int = DEFAULT_TOLERANCE): Boolean {
        if (pixels.isEmpty()) return true
        var minR = 255
        var maxR = 0
        var minG = 255
        var maxG = 0
        var minB = 255
        var maxB = 0
        for (pixel in pixels) {
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            if (r < minR) minR = r
            if (r > maxR) maxR = r
            if (g < minG) minG = g
            if (g > maxG) maxG = g
            if (b < minB) minB = b
            if (b > maxB) maxB = b
            if (maxR - minR > tolerance || maxG - minG > tolerance || maxB - minB > tolerance) return false
        }
        return true
    }
}
