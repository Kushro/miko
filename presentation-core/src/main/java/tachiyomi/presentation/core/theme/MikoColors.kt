package tachiyomi.presentation.core.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// MIKO --> R4.1: colour roles Material 3 does not have (DESIGN-target "Roles extendidos").

/**
 * The `success` and `warning` roles, each with its "on" colour and its container pair, so no
 * screen invents a green or reuses `tertiaryContainer` / `errorContainer` for them.
 *
 * - `success`: an upscaled page, a working connection, a signed-in tracker.
 * - `warning`: paused or stalled work, a source that is not installed, an active filter.
 *
 * Read them with [MaterialTheme.mikoColors]. The app theme provides a set tinted toward the
 * active palette ([LocalMikoColors]); without one, the "Original" values for the current
 * light/dark surface are used.
 */
@Immutable
data class MikoColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
) {
    companion object {
        val Light = MikoColors(
            success = Color(MikoPalette.SUCCESS_LIGHT),
            onSuccess = Color(MikoPalette.ON_SUCCESS_LIGHT),
            successContainer = Color(MikoPalette.SUCCESS_CONTAINER_LIGHT),
            onSuccessContainer = Color(MikoPalette.ON_SUCCESS_CONTAINER_LIGHT),
            warning = Color(MikoPalette.WARNING_LIGHT),
            onWarning = Color(MikoPalette.ON_WARNING_LIGHT),
            warningContainer = Color(MikoPalette.WARNING_CONTAINER_LIGHT),
            onWarningContainer = Color(MikoPalette.ON_WARNING_CONTAINER_LIGHT),
        )

        val Dark = MikoColors(
            success = Color(MikoPalette.SUCCESS_DARK),
            onSuccess = Color(MikoPalette.ON_SUCCESS_DARK),
            successContainer = Color(MikoPalette.SUCCESS_CONTAINER_DARK),
            onSuccessContainer = Color(MikoPalette.ON_SUCCESS_CONTAINER_DARK),
            warning = Color(MikoPalette.WARNING_DARK),
            onWarning = Color(MikoPalette.ON_WARNING_DARK),
            warningContainer = Color(MikoPalette.WARNING_CONTAINER_DARK),
            onWarningContainer = Color(MikoPalette.ON_WARNING_CONTAINER_DARK),
        )

        /** The "Original" set for [scheme]: dark when its surface is dark (AMOLED included). */
        fun original(scheme: ColorScheme): MikoColors = if (scheme.isDark()) Dark else Light
    }
}

/** True when [ColorScheme.surface] is a dark colour. */
fun ColorScheme.isDark(): Boolean = surface.luminance() < 0.5f

/** Provided by the app theme; null outside it (previews, widgets), see [MaterialTheme.mikoColors]. */
val LocalMikoColors = staticCompositionLocalOf<MikoColors?> { null }

/** Miko's extra colour roles for the current theme. */
val MaterialTheme.mikoColors: MikoColors
    @Composable
    @ReadOnlyComposable
    get() = LocalMikoColors.current ?: MikoColors.original(colorScheme)
// MIKO <--
