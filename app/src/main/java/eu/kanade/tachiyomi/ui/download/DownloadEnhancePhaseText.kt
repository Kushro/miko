package eu.kanade.tachiyomi.ui.download

import android.content.Context
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadEnhancePhase
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.miko.MKMR

// MIKO --> R2.5: the queue row of a download enhanced while downloading names its phase.

/** "Downloading 9 of 16", then "Enhancing 4 of 16" (with the failures once there are some). */
fun DownloadEnhancePhase.label(context: Context): String = when (this) {
    is DownloadEnhancePhase.Downloading ->
        context.stringResource(MKMR.strings.download_enhance_phase_downloading, downloaded, total)
    is DownloadEnhancePhase.Enhancing -> if (failed > 0) {
        context.stringResource(MKMR.strings.download_enhance_phase_enhancing_failed, finished, total, failed)
    } else {
        context.stringResource(MKMR.strings.download_enhance_phase_enhancing, finished, total)
    }
}

/** The same, spelled out for a screen reader ("pages" instead of a bare count). */
fun DownloadEnhancePhase.description(context: Context): String = when (this) {
    is DownloadEnhancePhase.Downloading ->
        context.stringResource(MKMR.strings.download_enhance_phase_downloading_a11y, downloaded, total)
    is DownloadEnhancePhase.Enhancing ->
        context.stringResource(MKMR.strings.download_enhance_phase_enhancing_a11y, finished, total, failed)
}
// MIKO <--
