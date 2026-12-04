package eu.kanade.domain.journal

import eu.kanade.domain.chapter.interactor.SetReadStatus
import eu.kanade.tachiyomi.data.download.DownloadManager
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.chapter.repository.ChapterRepository
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.journal.interactor.ChapterMutations
import tachiyomi.domain.journal.model.ActionEffect
import tachiyomi.domain.journal.model.ActionKind
import tachiyomi.domain.journal.model.ActionOrigin
import tachiyomi.domain.journal.model.ActionReceipt
import tachiyomi.domain.journal.model.ChapterActionLabel
import tachiyomi.domain.manga.repository.MangaRepository

/**
 * MIKO — what the screens call to mark chapters read / unread or (un)bookmark them with "Undo"
 * (proposal 2.2.8, criterion 3). The inherited writes run unchanged, outside any transaction,
 * between the two reads of [ChapterMutations]: [SetReadStatus] for the read state (including the
 * "delete after manually marked as read" setting) and the chapter repository for bookmarks, which
 * is what `UpdateChapter` calls minus its swallowed exception. Every method returns null when the
 * write failed; then nothing was recorded.
 */
class ChapterActions(
    private val mutations: ChapterMutations,
    private val setReadStatus: SetReadStatus,
    private val chapterRepository: ChapterRepository,
    private val mangaRepository: MangaRepository,
    private val downloadManager: DownloadManager,
    private val downloadPreferences: DownloadPreferences,
) {

    suspend fun setRead(chapters: List<Chapter>, read: Boolean, origin: ActionOrigin): ActionReceipt? = guarded {
        // Known before the write: the snackbar and the entry say the downloads went away.
        val effects = if (read && deletesDownloads(chapters)) setOf(ActionEffect.DOWNLOADS) else emptySet()
        mutations.record(
            chapterIds = chapters.map { it.id },
            kind = ActionKind.SET_READ,
            label = if (read) ChapterActionLabel.READ else ChapterActionLabel.UNREAD,
            origin = origin,
            effects = effects,
        ) {
            val result = setReadStatus.await(read = read, chapters = chapters.toTypedArray())
            if (result is SetReadStatus.Result.InternalError) throw ChapterWriteFailed(result.error)
        }
    }

    suspend fun setBookmark(chapters: List<Chapter>, bookmarked: Boolean, origin: ActionOrigin): ActionReceipt? =
        guarded {
            val toUpdate = chapters.filterNot { it.bookmark == bookmarked }
            mutations.record(
                chapterIds = toUpdate.map { it.id },
                kind = ActionKind.SET_BOOKMARK,
                label = if (bookmarked) ChapterActionLabel.BOOKMARKED else ChapterActionLabel.UNBOOKMARKED,
                origin = origin,
            ) {
                chapterRepository.updateAll(toUpdate.map { ChapterUpdate(id = it.id, bookmark = bookmarked) })
            }
        }

    /** Same condition as [SetReadStatus]: manual "read", the setting on, and a chapter downloaded. */
    private suspend fun deletesDownloads(chapters: List<Chapter>): Boolean {
        if (!downloadPreferences.removeAfterMarkedAsRead().get()) return false
        return chapters.filterNot { it.read }.groupBy { it.mangaId }.any { (mangaId, unread) ->
            val manga = mangaRepository.getMangaById(mangaId)
            unread.any { chapter ->
                downloadManager.isChapterDownloaded(
                    chapter.name,
                    chapter.scanlator,
                    chapter.url,
                    manga.ogTitle,
                    manga.source,
                )
            }
        }
    }

    private suspend fun guarded(block: suspend () -> ActionReceipt): ActionReceipt? = try {
        block()
    } catch (e: Exception) {
        logcat(LogPriority.ERROR, e) { "Chapter action failed; nothing was written" }
        null
    }

    private class ChapterWriteFailed(cause: Throwable) : Exception(cause)
}
