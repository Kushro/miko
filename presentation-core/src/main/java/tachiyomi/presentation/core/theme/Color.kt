package tachiyomi.presentation.core.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ColorScheme.active: Color
    @Composable
    get() {
        // MIKO --> R4.1: the fixed yellow ignored every palette and gave 1.55:1 in light mode.
        return (LocalMikoColors.current ?: MikoColors.original(this)).warning
        // MIKO <--
    }
