// MIKO --> Link: progress reported by the web reader (`PUT /chapters/{id}/progress`).
package eu.kanade.domain.link.interactor

import android.app.Application
import eu.kanade.domain.link.LinkPreferences
import eu.kanade.domain.source.interactor.GetIncognitoState
import eu.kanade.domain.track.interactor.TrackChapter
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.track.TrackerManager
import exh.source.isEhBasedManga
import logcat.LogPriority
import tachiyomi.core.common.util.lang.withNonCancellableContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.interactor.GetChapter
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.interactor.UpdateChapter
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.chapter.service.getChapterSort
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.history.interactor.UpsertHistory
import tachiyomi.domain.history.model.HistoryUpdate
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.track.interactor.GetTracks
import java.util.Date
import kotlin.coroutines.cancellation.CancellationException

/**
 * Saves a page reached in the web reader the way the phone's reader saves one
 * (`ReaderViewModel.updateChapterProgress` / `updateChapterProgressOnComplete` / `updateHistory`),
 * with the same interactors, so a chapter read on a PC is indistinguishable from one read on the
 * phone. `ReaderViewModel` itself is not touched; `SaveReadingProgressTest` keeps the two in step.
 *
 * 1. Incognito ([GetIncognitoState], per source as in the reader) or the Link setting
 *    *Save progress* off: nothing is written.
 * 2. [UpdateChapter] with the page; [UpsertHistory] with the reading time.
 * 3. Last page (or `finished`): the chapter becomes read, then, as the reader does: E-Hentai
 *    galleries mark the later chapters read, [TrackChapter] when the phone's auto-update *and* the
 *    Link setting *Update trackers* are on, delete-after-read, and same-number duplicates read.
 */
class SaveReadingProgress(
    private val context: Application,
    private val getChapter: GetChapter,
    private val getManga: GetManga,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val getIncognitoState: GetIncognitoState,
    private val updateChapter: UpdateChapter,
    private val upsertHistory: UpsertHistory,
    private val trackChapter: TrackChapter,
    private val getTracks: GetTracks,
    private val trackerManager: TrackerManager,
    private val downloadManager: DownloadManager,
    private val downloadPreferences: DownloadPreferences,
    private val libraryPreferences: LibraryPreferences,
    private val trackPreferences: TrackPreferences,
    private val linkPreferences: LinkPreferences,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    /** What was done; [mangaId] and [page] feed the `chapter.progress` event. */
    data class Result(
        val mangaId: Long,
        val chapterId: Long,
        val page: Int,
        val saved: Boolean,
        val read: Boolean,
        val trackersUpdated: Boolean,
    )

    /**
     * @param page 0-based page on screen.
     * @param readDurationMs reading time since the previous report, added to the history entry.
     * @return null when the chapter or its title does not exist.
     */
    suspend fun await(
        chapterId: Long,
        page: Int,
        totalPages: Int,
        finished: Boolean,
        readDurationMs: Long,
    ): Result? = withNonCancellableContext {
        val chapter = getChapter.await(chapterId) ?: return@withNonCancellableContext null
        val manga = getManga.await(chapter.mangaId) ?: return@withNonCancellableContext null
        val lastIndex = (totalPages - 1).coerceAtLeast(0)
        val pageIndex = page.coerceIn(0, lastIndex)

        val incognito = getIncognitoState.await(manga.source)
        if (incognito || !linkPreferences.saveProgress().get()) {
            return@withNonCancellableContext Result(
                mangaId = manga.id,
                chapterId = chapter.id,
                page = pageIndex,
                saved = false,
                read = chapter.read,
                trackersUpdated = false,
            )
        }

        val complete = finished || (totalPages > 0 && page >= lastIndex)
        var trackersUpdated = false
        if (complete) {
            trackersUpdated = onComplete(manga, chapter)
        }

        // As the reader: the page is saved even on a read chapter (it reopens there until read again).
        updateChapter.await(
            ChapterUpdate(
                id = chapter.id,
                read = chapter.read || complete,
                lastPageRead = pageIndex.toLong(),
            ),
        )
        upsertHistory.await(HistoryUpdate(chapter.id, Date(clock()), readDurationMs.coerceAtLeast(0)))

        Result(
            mangaId = manga.id,
            chapterId = chapter.id,
            page = pageIndex,
            saved = true,
            read = chapter.read || complete,
            trackersUpdated = trackersUpdated,
        )
    }

    /** `updateChapterProgressOnComplete`; returns whether trackers were updated. */
    private suspend fun onComplete(manga: Manga, current: Chapter): Boolean {
        // Every chapter, unfiltered, in reading order (ascending), as the reader's lists.
        val chapters = getChaptersByMangaId.await(manga.id, applyFilter = false)
            .sortedWith(getChapterSort(manga, sortDescending = false))
            .map { if (it.id == current.id) it.copy(read = true) else it }

        // SY: an E-Hentai gallery marks every later version read too.
        if (manga.isEhBasedManga()) {
            updateChapter.awaitAll(
                chapters
                    .filter { it.sourceOrder > current.sourceOrder }
                    .map { ChapterUpdate(id = it.id, read = true) },
            )
        }

        val trackersUpdated = updateTrackers(manga, current)
        deleteChapterIfNeeded(manga, chapters, current)
        markDuplicatesRead(manga, chapters, current)
        return trackersUpdated
    }

    /**
     * `updateTrackChapterRead`, gated by the Link setting on top of the phone's auto-update.
     * True only when a logged-in tracker bound to the title really moved to this chapter: the
     * tracks TrackChapter would touch are noted first and read back afterwards (TrackChapter
     * logs its own failures and reports nothing).
     */
    private suspend fun updateTrackers(manga: Manga, chapter: Chapter): Boolean {
        if (!trackPreferences.autoUpdateTrack().get()) return false
        if (!linkPreferences.updateTrackers().get()) return false
        val number = chapter.chapterNumber
        val eligible = getTracks.await(manga.id)
            .filter { track ->
                trackerManager.get(track.trackerId)?.isLoggedIn == true && number > track.lastChapterRead
            }
            .mapTo(mutableSetOf()) { it.id }
        if (eligible.isEmpty()) return false
        return try {
            trackChapter.await(context, manga.id, number)
            getTracks.await(manga.id).any { it.id in eligible && it.lastChapterRead >= number }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Link: could not update trackers" }
            false
        }
    }

    /** `deleteChapterIfNeeded` + `enqueueDeleteReadChapters` + the reader's `deletePendingChapters`. */
    private suspend fun deleteChapterIfNeeded(manga: Manga, chapters: List<Chapter>, current: Chapter) {
        val slots = downloadPreferences.removeAfterReadSlots().get()
        if (slots == -1) return
        val position = chapters.indexOfFirst { it.id == current.id }
        if (position == -1) return
        val toDelete = chapters.getOrNull(position - slots) ?: return
        if (!toDelete.read) return
        downloadManager.enqueueChaptersToDelete(listOf(toDelete), manga)
        // The phone reader deletes its pending chapters when it closes; the web has no such moment.
        downloadManager.deletePendingChapters()
    }

    /** The duplicate part of `updateChapterProgressOnComplete` (KMK scanlator-priority rule included). */
    private suspend fun markDuplicatesRead(manga: Manga, chapters: List<Chapter>, current: Chapter) {
        val markDuplicateAsRead = libraryPreferences.markDuplicateReadChapterAsRead().get()
            .contains(LibraryPreferences.MARK_DUPLICATE_CHAPTER_READ_EXISTING)
        if (!markDuplicateAsRead && !manga.scanlatorPriorityMode) return

        val duplicates = chapters.filter {
            it.id != current.id &&
                !it.read &&
                it.isRecognizedNumber &&
                it.chapterNumber.toFloat() == current.chapterNumber.toFloat()
        }
        if (duplicates.isEmpty()) return
        updateChapter.awaitAll(duplicates.map { ChapterUpdate(id = it.id, read = true) })

        // KMK: with "delete the last read chapter", read duplicates go too.
        if (downloadPreferences.removeAfterReadSlots().get() == 0) {
            downloadManager.enqueueChaptersToDelete(duplicates.map { it.copy(read = true) }, manga)
            downloadManager.deletePendingChapters()
        }
    }
}
// MIKO <--
