package eu.kanade.tachiyomi.util.waifu2x

/**
 * MIKO — L19: the output-limit rule of [LocalUpscaleSizing] for the enhancement server.
 *
 * Every server result is shrunk on the phone to the output limit (GL texture limit or WebP's
 * 16383 px, the lower of the two), so a page that would end below [LocalUpscaleSizing.MIN_USEFUL_SCALE]
 * kept the server busy for nothing. The client sends no scale; the server reports the one it runs
 * at as `scale` in `/status`. When that is known the rule is exactly the on-device one. When it is
 * not, only what no scale could help is skipped. Below 1.5x every upscaling scale gives the same
 * answer, so the unknown part is only whether the server is a 1x (denoise-only) one.
 */
object RemoteUpscaleSizing {

    /**
     * Whether a [width] × [height] page is worth sending to a server that runs at [serverScale]
     * (null = not known) when every side of the result must stay within [limit]. A page of
     * unknown size (0 or less) is always sent, as before.
     */
    fun isWorthEnhancing(width: Int, height: Int, serverScale: Int?, limit: Int): Boolean {
        if (width <= 0 || height <= 0) return true
        if (serverScale != null && serverScale >= 1) {
            return LocalUpscaleSizing.isWorthEnhancing(width, height, serverScale, limit)
        }
        return SCALES_WITHOUT_STATUS.any { LocalUpscaleSizing.isWorthEnhancing(width, height, it, limit) }
    }

    /**
     * True when the answer of [isWorthEnhancing] for this page depends on the server's scale,
     * so it is worth asking `/status` for it. False for the usual page, which fits at any scale,
     * and for one no scale can help.
     */
    fun dependsOnScale(width: Int, height: Int, limit: Int): Boolean {
        if (width <= 0 || height <= 0) return false
        val answers = SCALES_WITHOUT_STATUS.map { LocalUpscaleSizing.isWorthEnhancing(width, height, it, limit) }
        return answers.distinct().size > 1
    }

    /**
     * `scale` from `/status` as a whole factor of 1 or more: a number (2, 2.0) or a string
     * ("2", "2x", "x4"). Null when absent or unreadable.
     */
    fun parseServerScale(value: Any?): Int? {
        val scale = when (value) {
            is Number -> value.toDouble()
            is String -> value.trim().trim('x', 'X', '×').trim().toDoubleOrNull()
            else -> null
        } ?: return null
        if (scale.isNaN() || scale < 1.0 || scale > MAX_SERVER_SCALE) return null
        return scale.toInt()
    }

    /** 1x stands for a denoise-only server, 2x for every scale of 1.5 and up (same answer). */
    private val SCALES_WITHOUT_STATUS = listOf(1, 2)

    /** Beyond this the field is not a scale factor. */
    private const val MAX_SERVER_SCALE = 16.0
}
