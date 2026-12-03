package eu.kanade.presentation.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.data.database.models.toDomainChapter
import eu.kanade.tachiyomi.data.download.DownloadEnhancer
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.download.DownloadProvider
import eu.kanade.tachiyomi.data.download.DownloadReenhancer
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.UpscaleIndicatorStyle
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadEnhanceNotice
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadEnhancePhase
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadEnhancementLedger
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadEnhancementRecord
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadUpscaleProgress
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadUpscaleRules
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> R2.5: with "only enhance when downloading" the reader shows no live progress, so it
// says once why a chapter shows original pages, and offers to enhance a download in place
// (design 2.4.6, finding C2-12).

private const val NOTICE_SHOW_MS = 8_000L

/** Room left under the notice at the bottom for the page number ("1 / 40"), font scale included. */
private val PAGE_NUMBER_CLEARANCE = 40.dp

private val NOTICE_MAX_WIDTH = 360.dp

@Composable
fun DownloadEnhanceNoticeLine(
    manga: Manga?,
    chapter: ReaderChapter?,
    menuVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    val preferences = remember { Injekt.get<ReaderPreferences>() }
    val enhanceOnDownload by preferences.enhanceOnDownload().collectAsState()
    val mode by preferences.enhancementMode().collectAsState()
    val style by preferences.upscaleIndicator().collectAsState()
    val position by preferences.enhancementOverlayPosition().collectAsState()
    val records by remember { DownloadEnhancementLedger.records }.collectAsState()

    val chapterId = chapter?.chapter?.id
    val record = chapterId?.let { records[it] }
    val notice by produceState<DownloadEnhanceNotice?>(null, manga?.id, chapterId, enhanceOnDownload, mode, record) {
        value = if (manga == null || chapter == null || !enhanceOnDownload || mode == EnhancementMode.NONE) {
            null
        } else {
            withIOContext { resolveNotice(manga, chapter, record) }
        }
    }
    val live by remember(chapterId) { chapterId?.let(DownloadUpscaleProgress::entry) ?: flowOf(null) }
        .collectAsState(null)
    val livePhase = DownloadUpscaleRules.phase(live)

    // Shown for a while after the chapter opens; work started here stays until it ends.
    var startedHere by remember(chapterId) { mutableStateOf(false) }
    var expired by remember(chapterId) { mutableStateOf(false) }
    val accessibilityManager = LocalAccessibilityManager.current
    LaunchedEffect(chapterId, notice, livePhase == null) {
        expired = false
        if (livePhase != null) return@LaunchedEffect
        val timeout = accessibilityManager?.calculateRecommendedTimeoutMillis(
            NOTICE_SHOW_MS,
            containsIcons = false,
            containsText = true,
            containsControls = true,
        ) ?: NOTICE_SHOW_MS
        delay(timeout)
        expired = true
    }

    val content: NoticeContent = when {
        livePhase != null -> NoticeContent(downloadPhaseText(livePhase), null)
        startedHere && notice == null -> NoticeContent(
            stringResource(MKMR.strings.download_enhance_notice_done),
            stringResource(MKMR.strings.download_enhance_notice_done_hint),
        )
        else -> noticeContent(notice ?: return)
    }
    if (style == UpscaleIndicatorStyle.OFF || menuVisible || (expired && livePhase == null)) return

    val canEnhance = livePhase == null &&
        (notice is DownloadEnhanceNotice.NotEnhanced || notice is DownloadEnhanceNotice.Partial)
    // Never in the indicator's corner and never over the page number (bottom centre): at the top
    // when the indicator sits at the bottom, otherwise at the bottom, lifted above the number.
    val atTop = DownloadUpscaleRules.noticeAtTop(position)
    val enhance: (() -> Unit)? = if (canEnhance && manga != null && chapter != null) {
        {
            val domainChapter = chapter.chapter.toDomainChapter()
            if (domainChapter != null && DownloadReenhancer.start(manga, domainChapter)) {
                startedHere = true
            }
        }
    } else {
        null
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = if (atTop) 8.dp else PAGE_NUMBER_CLEARANCE),
        contentAlignment = if (atTop) Alignment.TopCenter else Alignment.BottomCenter,
    ) {
        val shape = RoundedCornerShape(12.dp)
        val color = MaterialTheme.colorScheme.surfaceContainerHigh
        val body: @Composable () -> Unit = {
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // A polite live region: a screen reader hears the line once, not every page.
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Text(
                        text = content.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    content.detail?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (enhance != null) {
                    Text(
                        text = stringResource(MKMR.strings.download_enhance_notice_action),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        // The whole notice is the target (at least 48 dp tall): a small text button inside it
        // was easy to miss, and a missed tap turned the page instead.
        if (enhance != null) {
            Surface(
                onClick = enhance,
                shape = shape,
                color = color,
                modifier = Modifier.widthIn(max = NOTICE_MAX_WIDTH),
                content = body,
            )
        } else {
            Surface(
                shape = shape,
                color = color,
                modifier = Modifier.widthIn(max = NOTICE_MAX_WIDTH),
                content = body,
            )
        }
    }
}

private data class NoticeContent(val title: String, val detail: String?)

@Composable
private fun noticeContent(notice: DownloadEnhanceNotice): NoticeContent = when (notice) {
    DownloadEnhanceNotice.NotEnhanced -> NoticeContent(
        stringResource(MKMR.strings.download_enhance_notice_original),
        stringResource(MKMR.strings.download_enhance_notice_not_enhanced),
    )
    is DownloadEnhanceNotice.Partial -> NoticeContent(
        stringResource(MKMR.strings.download_enhance_notice_partial, notice.failed, notice.total),
        notice.cause?.let { causeText(it) },
    )
    DownloadEnhanceNotice.NotDownloaded -> NoticeContent(
        stringResource(MKMR.strings.download_enhance_notice_original),
        stringResource(MKMR.strings.download_enhance_notice_not_downloaded),
    )
}

/** "Downloading 9 of 16" / "Enhancing 4 of 16"; also the hub's download lines. */
@Composable
fun downloadPhaseText(phase: DownloadEnhancePhase): String = when (phase) {
    is DownloadEnhancePhase.Downloading ->
        stringResource(MKMR.strings.download_enhance_phase_downloading, phase.downloaded, phase.total)
    is DownloadEnhancePhase.Enhancing -> if (phase.failed > 0) {
        stringResource(MKMR.strings.download_enhance_phase_enhancing_failed, phase.finished, phase.total, phase.failed)
    } else {
        stringResource(MKMR.strings.download_enhance_phase_enhancing, phase.finished, phase.total)
    }
}

/** Off the main thread: one download-cache lookup and, without a record, one marker read. */
private fun resolveNotice(
    manga: Manga,
    chapter: ReaderChapter,
    record: DownloadEnhancementRecord?,
): DownloadEnhanceNotice? {
    val dbChapter = chapter.chapter
    val downloaded = Injekt.get<DownloadManager>().isChapterDownloaded(
        dbChapter.name,
        dbChapter.scanlator,
        dbChapter.url,
        manga.ogTitle,
        manga.source,
    )
    val hasMarker = if (downloaded && record == null) {
        val source = Injekt.get<SourceManager>().get(manga.source)
        val dir = source?.let {
            Injekt.get<DownloadProvider>()
                .findChapterDir(dbChapter.name, dbChapter.scanlator, dbChapter.url, manga.ogTitle, it)
        }
        dir != null && DownloadEnhancer.readEnhancedConfigHash(dir) != null
    } else {
        false
    }
    return DownloadUpscaleRules.notice(
        enhanceOnDownload = true,
        modeEnabled = true,
        downloaded = downloaded,
        record = record,
        hasMarker = hasMarker,
    )
}
// MIKO <--
