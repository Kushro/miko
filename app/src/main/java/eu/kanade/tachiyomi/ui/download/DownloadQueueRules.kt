package eu.kanade.tachiyomi.ui.download

import android.content.Context
import eu.kanade.tachiyomi.data.download.model.Download
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.miko.MKMR

// MIKO --> R4.4 (C2-33): what a queue row says about itself, and how "Undo" puts a cancelled
// batch back where it was. Pure, unit-tested in DownloadQueueRulesTest.

/** The state a queue row spells out next to its progress bar. */
sealed interface DownloadRowStatus {
    /** The queue is paused; [downloaded] / [total] when the page list is already known. */
    data class Paused(val downloaded: Int, val total: Int?) : DownloadRowStatus

    /** Queued behind other downloads (it looked like 0 % before). */
    data object Waiting : DownloadRowStatus

    /** Downloading; [total] is null while the page list is still being fetched. */
    data class Downloading(val downloaded: Int, val total: Int?) : DownloadRowStatus

    data object Failed : DownloadRowStatus
}

fun downloadRowStatus(
    state: Download.State,
    isQueueRunning: Boolean,
    downloaded: Int,
    total: Int?,
): DownloadRowStatus = when {
    state == Download.State.ERROR -> DownloadRowStatus.Failed
    !isQueueRunning -> DownloadRowStatus.Paused(downloaded, total)
    state == Download.State.DOWNLOADING -> DownloadRowStatus.Downloading(downloaded, total)
    else -> DownloadRowStatus.Waiting
}

fun DownloadRowStatus.label(context: Context): String = when (this) {
    is DownloadRowStatus.Paused -> if (total != null) {
        context.stringResource(MKMR.strings.download_row_paused_progress, downloaded, total)
    } else {
        context.stringResource(MKMR.strings.download_row_paused)
    }
    DownloadRowStatus.Waiting -> context.stringResource(MKMR.strings.download_row_waiting)
    is DownloadRowStatus.Downloading -> if (total != null) {
        context.stringResource(MKMR.strings.download_enhance_phase_downloading, downloaded, total)
    } else {
        context.stringResource(MKMR.strings.download_row_starting)
    }
    DownloadRowStatus.Failed -> context.stringResource(MKMR.strings.download_row_failed)
}

/** Batch K (mockup 13): the row's second line, "Cap. 329 · Mejorando 4 de 16". */
fun downloadRowSubtitle(chapterName: String, status: String): String =
    if (status.isEmpty()) chapterName else "$chapterName · $status"

/**
 * r4 nit (V28): the bar while enhancing, [finished] of [total] pages on a bar of [max] steps,
 * clamped so a stale count never overflows it.
 */
fun enhanceBarProgress(finished: Int, total: Int, max: Int): Int {
    if (total <= 0 || max <= 0) return 0
    return (finished.coerceIn(0, total).toLong() * max / total).toInt()
}

/**
 * The queue after "Undo" of a cancel: the order it had [before] the cancel, keeping only what is
 * still queued ([current]) or was [cancelled]; anything queued since then stays, at the end.
 * Downloads that finished in between are not put back.
 */
fun <T> restoreQueueOrder(before: List<T>, current: List<T>, cancelled: Collection<T>): List<T> {
    val currentSet = current.toSet()
    val cancelledSet = cancelled.toSet()
    val beforeSet = before.toSet()
    return before.filter { it in currentSet || it in cancelledSet } + current.filter { it !in beforeSet }
}
// MIKO <--
