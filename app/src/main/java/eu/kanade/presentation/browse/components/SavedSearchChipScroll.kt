package eu.kanade.presentation.browse.components

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos

// MIKO --> R4.2 (C1-39, BRW-70): a search saved from the filter sheet lands as the last chip of
// the catalog's chip row, which on a phone is past the right edge. When the row gains a chip it
// scrolls to the end, so the new search is in sight. Deleting one or opening the screen doesn't.

/** True when the row went from [before] to [now] chips by adding at least one. */
internal fun savedSearchChipAdded(before: Int, now: Int): Boolean = now > before

@Composable
fun ScrollToNewSavedSearch(scrollState: ScrollState, count: Int) {
    var lastCount by remember { mutableIntStateOf(count) }
    LaunchedEffect(count) {
        val added = savedSearchChipAdded(lastCount, count)
        lastCount = count
        if (!added) return@LaunchedEffect
        // Wait for the frame that lays the new chip out, so maxValue includes it.
        withFrameNanos { }
        scrollState.animateScrollTo(scrollState.maxValue)
    }
}
// MIKO <--
