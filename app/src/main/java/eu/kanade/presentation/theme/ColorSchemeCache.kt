package eu.kanade.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import eu.kanade.presentation.theme.colorscheme.BaseColorScheme
import eu.kanade.presentation.theme.colorscheme.CustomColorScheme

// MIKO -->
/**
 * Batch F (ANR on rotation, trace anr_2026-12-04-14-14-44): every reader ComposeView (one progress
 * indicator per page holder, the chapter transition views) composes its own [TachiyomiTheme], and
 * with "cover-based theme" on each one recomputed the whole dynamic colour scheme (HCT tone
 * searches of ColorSpec2025): 378 s of main-thread CPU on a 2016 tablet when a rotation rebuilt
 * them all. The schemes are pure functions of their inputs, so they are computed once per input
 * set for the process and reused.
 *
 * A small least-recently-used map. [getOrPut] holds the lock while it computes, which is fine:
 * every caller is a composition on the main thread.
 */
internal class ColorSchemeCache<K : Any, V : Any>(private val maxEntries: Int) {

    private val entries = object : LinkedHashMap<K, V>(maxEntries, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > maxEntries
    }

    @Synchronized
    fun getOrPut(key: K, compute: () -> V): V = entries[key] ?: compute().also { entries[key] = it }

    @get:Synchronized
    val size: Int get() = entries.size

    private companion object {
        const val LOAD_FACTOR = 0.75f
    }
}

/** Every input of a cover-based (seeded) scheme as [TachiyomiTheme] builds it. */
internal data class SeededSchemeKey(
    val seedArgb: Int,
    val isDark: Boolean,
    val isAmoled: Boolean,
    val style: PaletteStyle,
)

/** Every input of the custom app theme's palettes (both brightnesses live in one scheme). */
internal data class CustomSchemeKey(val seedArgb: Int, val style: PaletteStyle)

internal object MikoColorSchemes {

    private val seeded = ColorSchemeCache<SeededSchemeKey, ColorScheme>(maxEntries = 16)
    private val custom = ColorSchemeCache<CustomSchemeKey, BaseColorScheme>(maxEntries = 4)

    /**
     * The scheme `DynamicMaterialExpressiveTheme` computed for these inputs: its defaults are
     * contrast 0 (`Contrast.Default`), `SpecVersion.SPEC_2025` and the default platform.
     */
    fun seeded(seedColor: Color, isDark: Boolean, isAmoled: Boolean, style: PaletteStyle): ColorScheme =
        seeded.getOrPut(SeededSchemeKey(seedColor.toArgb(), isDark, isAmoled, style)) {
            dynamicColorScheme(
                seedColor = seedColor,
                isDark = isDark,
                isAmoled = isAmoled,
                style = style,
                specVersion = ColorSpec.SpecVersion.SPEC_2025,
            )
        }

    /** The custom app theme ([CustomColorScheme] builds its light and dark schemes up front). */
    fun custom(seedColor: Color, style: PaletteStyle): BaseColorScheme =
        custom.getOrPut(CustomSchemeKey(seedColor.toArgb(), style)) { CustomColorScheme(seedColor, style) }
}
// MIKO <--
