package eu.kanade.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalInspectionMode
import eu.kanade.domain.ui.UiPreferences
import tachiyomi.presentation.core.components.LocalSheetPlacement
import tachiyomi.presentation.core.components.LocalSheetSideAlignment
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> side sheets: every themed surface (app, dialogs, the reader's dark chrome) reads the
// "Menus and panels" preferences from here, live. Previews keep the defaults (no Injekt there).

@Composable
fun ProvideMikoSheetPlacement(content: @Composable () -> Unit) {
    if (LocalInspectionMode.current) {
        content()
        return
    }
    val preferences = remember { Injekt.get<UiPreferences>() }
    val placementPreference = remember(preferences) { preferences.sheetPlacement() }
    val alignmentPreference = remember(preferences) { preferences.sheetSideAlignment() }
    val placement by placementPreference.collectAsState()
    val alignment by alignmentPreference.collectAsState()
    CompositionLocalProvider(
        LocalSheetPlacement provides placement,
        LocalSheetSideAlignment provides alignment,
        content = content,
    )
}
// MIKO <--
