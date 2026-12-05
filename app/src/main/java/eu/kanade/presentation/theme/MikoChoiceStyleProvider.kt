package eu.kanade.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalInspectionMode
import eu.kanade.domain.ui.UiPreferences
import tachiyomi.presentation.core.components.LocalChoiceStyle
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> selectable cards: every themed surface (app, dialogs, the reader's dark chrome) reads
// the "Choice lists" preference from here, live. Previews keep the default (no Injekt there).

@Composable
fun ProvideMikoChoiceStyle(content: @Composable () -> Unit) {
    if (LocalInspectionMode.current) {
        content()
        return
    }
    val preference = remember { Injekt.get<UiPreferences>().choiceStyle() }
    val style by preference.collectAsState()
    CompositionLocalProvider(LocalChoiceStyle provides style, content = content)
}
// MIKO <--
