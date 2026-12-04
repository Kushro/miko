package eu.kanade.presentation.webview

import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kevinnzou.web.LoadingState

// MIKO --> R4.2 (C3-44, SET-47, WEB-01): the bar under the WebView's top bar while a page loads.
// A page reports almost no progress for its first seconds (the Discord login sat ~3 s on a blank
// dark page with a bar at 0-10 %, which reads as nothing), so until it passes [VISIBLE_PROGRESS]
// the bar runs indeterminate: something visibly moves from the first moment.

/** Below this fraction the bar is indeterminate instead of an almost empty determinate one. */
internal const val VISIBLE_PROGRESS = 0.1f

/** Null hides the bar; otherwise the bar is determinate at that fraction, or indeterminate for -1. */
internal fun webLoadingProgress(state: LoadingState): Float? = when (state) {
    is LoadingState.Initializing -> -1f
    is LoadingState.Loading -> if (state.progress < VISIBLE_PROGRESS) -1f else state.progress
    else -> null
}

@Composable
fun WebLoadingBar(state: LoadingState, modifier: Modifier = Modifier) {
    val progress = webLoadingProgress(state) ?: return
    if (progress < 0f) {
        LinearProgressIndicator(modifier = modifier)
    } else {
        LinearProgressIndicator(progress = { progress }, modifier = modifier)
    }
}
// MIKO <--
