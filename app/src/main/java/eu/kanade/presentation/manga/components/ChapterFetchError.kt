package eu.kanade.presentation.manga.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.util.error.HumanErrorKind
import eu.kanade.tachiyomi.util.error.classifyError
import eu.kanade.tachiyomi.util.error.humanizeError
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyState
import tachiyomi.presentation.core.screens.EmptyStateAction
import tachiyomi.presentation.core.screens.EmptyStateTone

// MIKO --> L18 (tablet bug 3): when the source fails and the entry has no chapter yet, the list used
// to say "0 chapters" once the snackbar was gone. The error now stays in the list, in plain words,
// with the two ways out the app already offers: retry and open the title in WebView.

/** What the main button of the chapter-list error does. The other one is offered as secondary. */
enum class ChapterFetchErrorAction {
    RETRY,
    WEBVIEW,
}

/**
 * The main action for an error of [kind]. A Cloudflare challenge or an HTTP refusal is only
 * solved in WebView, so it leads; everything else is worth a retry first. Without WebView (local
 * or stub sources) retry is the only action.
 */
fun chapterFetchPrimaryAction(kind: HumanErrorKind, hasWebView: Boolean): ChapterFetchErrorAction {
    if (!hasWebView) return ChapterFetchErrorAction.RETRY
    return when (kind) {
        HumanErrorKind.CLOUDFLARE, HumanErrorKind.HTTP, HumanErrorKind.NOT_FOUND -> ChapterFetchErrorAction.WEBVIEW
        else -> ChapterFetchErrorAction.RETRY
    }
}

/**
 * Whether the list shows the error instead of a bare "0 chapters": only when the last fetch failed,
 * nothing is stored and no new fetch is running (the pull-to-refresh spinner covers that).
 */
fun showChapterFetchError(error: Throwable?, hasChapters: Boolean, isRefreshing: Boolean): Boolean =
    error != null && !hasChapters && !isRefreshing

fun LazyListScope.chapterFetchErrorItem(
    error: Throwable?,
    visible: Boolean,
    onRetry: () -> Unit,
    onWebView: (() -> Unit)?,
) {
    if (!visible || error == null) return
    item(key = "miko-chapter-fetch-error", contentType = "miko-chapter-fetch-error") {
        ChapterFetchError(error = error, onRetry = onRetry, onWebView = onWebView)
    }
}

@Composable
private fun ChapterFetchError(
    error: Throwable,
    onRetry: () -> Unit,
    onWebView: (() -> Unit)?,
) {
    val context = LocalContext.current
    val message = remember(error) { context.humanizeError(error) }
    val primary = remember(error, onWebView != null) {
        chapterFetchPrimaryAction(classifyError(error).kind, hasWebView = onWebView != null)
    }
    val retry = EmptyStateAction(
        label = stringResource(MR.strings.action_retry),
        icon = Icons.Outlined.Refresh,
        onClick = onRetry,
    )
    val webView = onWebView?.let {
        EmptyStateAction(
            label = stringResource(MR.strings.action_open_in_web_view),
            icon = Icons.Outlined.Public,
            onClick = it,
        )
    }
    EmptyState(
        message = message,
        // EmptyState fills and scrolls its own column; inside the chapter LazyColumn it needs a
        // bounded height or the nested vertical scroll is measured with an infinite constraint.
        modifier = Modifier.heightIn(max = 360.dp),
        tone = EmptyStateTone.ERROR,
        primaryAction = if (primary == ChapterFetchErrorAction.WEBVIEW) webView else retry,
        secondaryActions = when {
            webView == null -> persistentListOf()
            primary == ChapterFetchErrorAction.WEBVIEW -> persistentListOf(retry)
            else -> persistentListOf(webView)
        },
        details = error.toString(),
    )
}
// MIKO <--
