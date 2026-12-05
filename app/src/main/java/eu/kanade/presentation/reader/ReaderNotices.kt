package eu.kanade.presentation.reader

import android.graphics.Rect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

// MIKO --> F-08, F-14 (proposal §3.6, §3.8; DESIGN-target "Toasts y snackbars"): the reader's
// notices ("Webtoon-style reading", "Image enhancement on", "Page saved in Moments · Add note")
// are snackbars over the bottom bar instead of toasts. One notice at a time: a new one replaces
// the one showing, like the toasts it replaces did.

/** Shows the reader's snackbars; owned by the reader activity, drawn by [ReaderNoticeHost]. */
@Stable
class ReaderNotices(private val scope: CoroutineScope) {

    val hostState = SnackbarHostState()

    /** Window bounds of the reader bars on screen, so a notice sits above the bottom bar. */
    var barBounds by mutableStateOf<List<Rect>>(emptyList())

    private var job: Job? = null

    /**
     * Shows [message], replacing the notice on screen. With [actionLabel] it stays the long time
     * (the host already extends it for accessibility) and [onAction] runs when it is tapped.
     */
    fun show(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        job?.cancel()
        job = scope.launch {
            val result = hostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) onAction?.invoke()
        }
    }

    fun dismiss() {
        job?.cancel()
        job = null
    }
}

/**
 * The snackbar host of the reader: at the bottom, above the navigation bar, and above the bottom
 * bar while the menu shows (never over it). 560 dp at most, so it doesn't span a tablet.
 */
@Composable
fun ReaderNoticeHost(notices: ReaderNotices, menuVisible: Boolean, modifier: Modifier = Modifier) {
    var hostBottom by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    // The bottom bar is the lowest bar that reaches the bottom of the window.
    val barTop = if (menuVisible) {
        notices.barBounds
            .filter { it.bottom >= hostBottom - 1f }
            .maxOfOrNull { it.top }
    } else {
        null
    }
    val lift = barTop?.let { with(density) { (hostBottom - it).coerceAtLeast(0f).toDp() } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { hostBottom = it.boundsInWindow().bottom },
    ) {
        SnackbarHost(
            hostState = notices.hostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                // Batch F: with the menu hidden it sits above the page-number pill, never over it
                .then(
                    if (lift != null) {
                        Modifier.padding(bottom = lift)
                    } else {
                        Modifier.navigationBarsPadding().padding(bottom = PAGE_PILL_CLEARANCE)
                    },
                )
                .widthIn(max = 560.dp),
            // Batch N: on the reader's dark chrome the default inverse (light) box stood out; the
            // notice is a dark card in the reader's own scheme, like the bars around it
            snackbar = { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    actionColor = MaterialTheme.colorScheme.primary,
                )
            },
        )
    }
}

/** Batch F: the page-number pill's height and margins (24 dp + 12 dp below + 4 dp gap). */
private val PAGE_PILL_CLEARANCE = 40.dp
// MIKO <--
