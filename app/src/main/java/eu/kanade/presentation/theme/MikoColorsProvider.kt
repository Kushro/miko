package eu.kanade.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.blend.Blend
import tachiyomi.presentation.core.theme.LocalMikoColors
import tachiyomi.presentation.core.theme.MikoColors
import tachiyomi.presentation.core.theme.MikoPalette

// MIKO --> R4.1: provides the success/warning roles for whatever palette is active.

/**
 * Provides [MikoColors] for the [MaterialTheme] around [content].
 *
 * [exact] keeps the "Original" values untouched (the default theme, whose contrasts are the
 * ones listed in `docs/features/theme/en.md`). Every other palette, Monet, the custom theme and
 * the cover theme get the same roles with their hue nudged toward the palette's primary
 * (`Blend.harmonize`: at most 15°, tone kept), and a tinted colour that would drop below 4.5:1
 * on the palette's surface falls back to the Original one. AMOLED only changes backgrounds, so
 * the roles are the dark ones.
 */
@Composable
fun ProvideMikoColors(
    exact: Boolean,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = remember(exact, scheme.primary, scheme.surface) {
        val original = MikoColors.original(scheme)
        if (exact) original else original.harmonizedWith(scheme)
    }
    CompositionLocalProvider(LocalMikoColors provides colors) {
        ProvideMikoChoiceStyle {
            ProvideMikoSheetPlacement(content = content)
        }
    }
}

private fun MikoColors.harmonizedWith(scheme: ColorScheme): MikoColors {
    val primary = scheme.primary.toArgb()
    val surface = scheme.surface.toArgb()
    fun tint(color: Color): Int = Blend.harmonize(color.toArgb(), primary)
    fun onSurface(color: Color): Color = Color(MikoPalette.keepContrast(tint(color), color.toArgb(), surface))

    // A container and its text move together, or not at all.
    fun pair(container: Color, text: Color): Pair<Color, Color> {
        val c = tint(container)
        val t = tint(text)
        return if (MikoPalette.contrastRatio(t, c) >= MikoPalette.MIN_TEXT_CONTRAST) {
            Color(c) to Color(t)
        } else {
            container to text
        }
    }
    val successPair = pair(successContainer, onSuccessContainer)
    val warningPair = pair(warningContainer, onWarningContainer)
    return copy(
        success = onSurface(success),
        successContainer = successPair.first,
        onSuccessContainer = successPair.second,
        warning = onSurface(warning),
        warningContainer = warningPair.first,
        onWarningContainer = warningPair.second,
    )
}
// MIKO <--
