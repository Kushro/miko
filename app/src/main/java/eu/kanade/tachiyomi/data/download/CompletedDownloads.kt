package eu.kanade.tachiyomi.data.download

import eu.kanade.tachiyomi.data.download.model.Download
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.ZoneId

// MIKO --> F-29 (proposal §3.7, C2-33 DL-14): finished rows used to vanish from the download queue.
// The downloader reports every chapter it finishes here; the queue screen shows the ones finished
// today in a folded "Completed today" section. Kept in memory for the app's process (the
// "session" of the proposal): nothing is written to disk and no preference changes.

/** A chapter the downloader finished. */
data class CompletedDownload(
    val chapterId: Long,
    val mangaId: Long,
    val mangaTitle: String,
    val chapterName: String,
    val sourceName: String,
    /** Epoch millis. */
    val completedAt: Long,
)

/** Most entries kept: a whole library download in one day still fits; older ones drop first. */
const val COMPLETED_DOWNLOADS_LIMIT = 300

/**
 * [entries] after recording [entry]: newest first, an earlier entry of the same chapter replaced
 * (a chapter deleted and downloaded again is listed once), entries from a day before [entry]'s
 * local day dropped, and at most [limit] kept.
 */
fun recordCompletedDownload(
    entries: List<CompletedDownload>,
    entry: CompletedDownload,
    zone: ZoneId,
    limit: Int = COMPLETED_DOWNLOADS_LIMIT,
): List<CompletedDownload> {
    val day = localDay(entry.completedAt, zone)
    val kept = entries.filter { it.chapterId != entry.chapterId && localDay(it.completedAt, zone) == day }
    return (listOf(entry) + kept).take(limit)
}

/** The entries finished on the same local day as [now], newest first. */
fun completedToday(entries: List<CompletedDownload>, now: Long, zone: ZoneId): List<CompletedDownload> {
    val today = localDay(now, zone)
    return entries
        .filter { localDay(it.completedAt, zone) == today }
        .sortedByDescending { it.completedAt }
}

private fun localDay(millis: Long, zone: ZoneId) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

/** Process-wide record of finished downloads, fed by `Downloader`. */
object CompletedDownloads {

    private val _entries = MutableStateFlow(emptyList<CompletedDownload>())
    val entries: StateFlow<List<CompletedDownload>> = _entries.asStateFlow()

    fun record(download: Download, now: Long = System.currentTimeMillis()) {
        val entry = CompletedDownload(
            chapterId = download.chapter.id,
            mangaId = download.manga.id,
            mangaTitle = download.manga.title,
            chapterName = download.chapter.name,
            sourceName = download.source.name,
            completedAt = now,
        )
        _entries.update { recordCompletedDownload(it, entry, ZoneId.systemDefault()) }
    }
}
// MIKO <--
