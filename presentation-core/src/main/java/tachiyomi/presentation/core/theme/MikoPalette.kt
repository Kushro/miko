package tachiyomi.presentation.core.theme

import kotlin.math.pow

// MIKO --> R4.1: raw values of the "Original" roles and the WCAG contrast formula.

/**
 * ARGB values of the colour roles Miko adds or changes in the "Original" theme
 * (`docs/features/theme/en.md`). Plain integers, no Compose, so a unit test can check every
 * text pair against WCAG AA without an Android runtime. [MikoColors] and
 * `TachiyomiColorScheme` read their values from here.
 */
object MikoPalette {
    // Original: the four dark values that change (primary and error were both #FFB4AB).
    const val PRIMARY_CONTAINER_DARK = 0xFF7A2E28.toInt()
    const val INVERSE_PRIMARY_DARK = 0xFFB3261E.toInt()
    const val ERROR_DARK = 0xFFFF5449.toInt()
    const val ON_ERROR_DARK = 0xFF2D0001.toInt()

    // Success: an upscaled page, a working connection, a signed-in tracker.
    const val SUCCESS_LIGHT = 0xFF2E6B3A.toInt()
    const val ON_SUCCESS_LIGHT = 0xFFFFFFFF.toInt()
    const val SUCCESS_CONTAINER_LIGHT = 0xFFCDEFD2.toInt()
    const val ON_SUCCESS_CONTAINER_LIGHT = 0xFF0B3A17.toInt()
    const val SUCCESS_DARK = 0xFF8FD7A0.toInt()
    const val ON_SUCCESS_DARK = 0xFF00391A.toInt()
    const val SUCCESS_CONTAINER_DARK = 0xFF1F4D2B.toInt()
    const val ON_SUCCESS_CONTAINER_DARK = 0xFFB6F2C2.toInt()

    // Warning: paused, stalled, source not installed, an active filter.
    const val WARNING_LIGHT = 0xFF7A5900.toInt()
    const val ON_WARNING_LIGHT = 0xFFFFFFFF.toInt()
    const val WARNING_CONTAINER_LIGHT = 0xFFFFE08A.toInt()
    const val ON_WARNING_CONTAINER_LIGHT = 0xFF2A1E00.toInt()
    const val WARNING_DARK = 0xFFF2C04B.toInt()
    const val ON_WARNING_DARK = 0xFF3F2E00.toInt()
    const val WARNING_CONTAINER_DARK = 0xFF5A4300.toInt()
    const val ON_WARNING_CONTAINER_DARK = 0xFFFFE08A.toInt()

    /** WCAG AA minimum for body text. */
    const val MIN_TEXT_CONTRAST = 4.5

    /** WCAG relative luminance of an sRGB colour (alpha ignored). */
    fun relativeLuminance(argb: Int): Double {
        fun channel(shift: Int): Double {
            val c = ((argb shr shift) and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    /** WCAG contrast ratio between two opaque colours, from 1.0 to 21.0. */
    fun contrastRatio(a: Int, b: Int): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    /**
     * [candidate] when it reaches [minimum] against [background], otherwise [fallback]. Used
     * when a role is tinted toward another palette's primary: the tint may never cost
     * legibility.
     */
    fun keepContrast(candidate: Int, fallback: Int, background: Int, minimum: Double = MIN_TEXT_CONTRAST): Int =
        if (contrastRatio(candidate, background) >= minimum) candidate else fallback
}
// MIKO <--
