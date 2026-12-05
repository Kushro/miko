package tachiyomi.presentation.core.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf

// MIKO --> selectable cards: how every single-choice list draws its options.

/**
 * How single-choice lists draw their options (Settings › Appearance › "Choice lists").
 * [CARDS] is a [SelectableCard] per option; [CLASSIC] is the round radio button row Miko had
 * before. Each call site branches on [useSelectableCards] and keeps its old row for [CLASSIC].
 */
enum class ChoiceStyle {
    CARDS,
    CLASSIC,
}

/** Everyone who never picked a style gets cards, upgraders included (no legacy pin). */
val DEFAULT_CHOICE_STYLE = ChoiceStyle.CARDS

/**
 * The style in effect, provided once by the app theme (`ProvideMikoChoiceStyle`). Surfaces drawn
 * outside the theme, and previews, get the default.
 */
val LocalChoiceStyle = compositionLocalOf { DEFAULT_CHOICE_STYLE }

/** True when single-choice lists should draw [SelectableCard]s instead of radio rows. */
@Composable
@ReadOnlyComposable
fun useSelectableCards(): Boolean = LocalChoiceStyle.current == ChoiceStyle.CARDS
// MIKO <--
