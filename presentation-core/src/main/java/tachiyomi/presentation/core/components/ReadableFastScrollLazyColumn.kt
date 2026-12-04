package tachiyomi.presentation.core.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import tachiyomi.presentation.core.util.plus

// MIKO --> L19: History and the Browse lists stretched their rows to 1184-1280 dp on a landscape
// tablet. This is [FastScrollLazyColumn] with the same parameters, so a screen opts in by swapping
// the function name: the list itself still takes the whole width (it scrolls, refreshes and shows
// the fast-scroll thumb at the screen edge) and only its items are kept to
// [ReadableContentMaxWidth], centred by a side gutter added to the content padding.

/** A [FastScrollLazyColumn] whose items stop at [ReadableContentMaxWidth], centred. */
@Composable
fun ReadableFastScrollLazyColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    reverseLayout: Boolean = false,
    verticalArrangement: Arrangement.Vertical =
        if (!reverseLayout) Arrangement.Top else Arrangement.Bottom,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    userScrollEnabled: Boolean = true,
    content: LazyListScope.() -> Unit,
) {
    BoxWithConstraints(modifier = modifier, propagateMinConstraints = true) {
        val gutter = readableSideGutter(maxWidth)
        VerticalFastScroller(
            listState = state,
            topContentPadding = contentPadding.calculateTopPadding(),
            // The thumb follows the caller's padding, not the gutter: it stays at the screen edge.
            endContentPadding = contentPadding.calculateEndPadding(LocalLayoutDirection.current),
        ) {
            LazyColumn(
                state = state,
                contentPadding = contentPadding + PaddingValues(horizontal = gutter),
                reverseLayout = reverseLayout,
                verticalArrangement = verticalArrangement,
                horizontalAlignment = horizontalAlignment,
                userScrollEnabled = userScrollEnabled,
                content = content,
            )
        }
    }
}
// MIKO <--
