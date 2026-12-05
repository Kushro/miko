package eu.kanade.tachiyomi.ui.reader

import eu.kanade.domain.source.enhancement.CommentsSort
import eu.kanade.domain.source.enhancement.SourceCommentsProvider
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.manga.comments.SourceCommentsLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

// MIKO --> side sheets (package D)

/**
 * The reader's chapter comments, kept by `ReaderViewModel` so they outlive the composition:
 * closing and reopening the comments of the same chapter, a rotation, or a switch between the
 * modal sheet and the docked panel all come back to the same comment with the pages already
 * loaded.
 *
 * - One entry only, for one chapter: its [SourceCommentsLoader] and the list position. The entry
 *   is dropped (and its requests cancelled) as soon as the reader moves to another chapter, so a
 *   new chapter always starts clean.
 * - [docked]: whether the non-modal panel beside the page is open. It does not depend on the
 *   chapter: the panel stays open across page and chapter changes and shows the comments of
 *   whichever chapter is being read.
 *
 * Main thread only (composition and the view model's scope).
 */
class ReaderCommentsSession(
    private val scope: CoroutineScope,
    currentChapterId: Flow<Long?>,
) {

    private class Entry(
        val chapterId: Long,
        val loader: SourceCommentsLoader,
        val job: Job,
    ) {
        var started = false
        var position = ListPosition()
    }

    /** First visible item and its offset, for the sort the list was scrolled in. */
    data class ListPosition(
        val index: Int = 0,
        val offset: Int = 0,
        val sort: CommentsSort? = null,
    )

    private var entry: Entry? = null

    private val mutableDocked = MutableStateFlow(false)

    /** True while the docked comments panel is open. */
    val docked: StateFlow<Boolean> = mutableDocked.asStateFlow()

    init {
        // A null id only means "still loading"; it is not a chapter change.
        currentChapterId
            .filterNotNull()
            .distinctUntilChanged()
            .onEach { id -> if (entry?.chapterId != id) clear() }
            .launchIn(scope)
    }

    /**
     * The loader of [chapterId], created on first use. Asking for another chapter drops the
     * previous entry. Call [start] once the caller is composed; creating does not fetch.
     */
    fun loaderFor(
        chapterId: Long,
        provider: SourceCommentsProvider,
        manga: SManga,
        chapter: SChapter,
    ): SourceCommentsLoader {
        entry?.takeIf { it.chapterId == chapterId }?.let { return it.loader }
        clear()
        val job = SupervisorJob(scope.coroutineContext[Job])
        val loader = SourceCommentsLoader(
            provider = provider,
            manga = manga,
            chapter = chapter,
            scope = CoroutineScope(scope.coroutineContext + job),
        )
        entry = Entry(chapterId = chapterId, loader = loader, job = job)
        return loader
    }

    /** Fetches the first page of [loader] the first time it is shown, never again. */
    fun start(loader: SourceCommentsLoader) {
        val current = entry?.takeIf { it.loader === loader } ?: return
        if (current.started) return
        current.started = true
        loader.load()
    }

    /** Where the list of [loader] was left in [sort]; the top for another sort or another loader. */
    fun listPosition(loader: SourceCommentsLoader, sort: CommentsSort): ListPosition {
        val position = entry?.takeIf { it.loader === loader }?.position ?: return ListPosition()
        return if (position.sort == sort) position else ListPosition(sort = sort)
    }

    fun saveListPosition(loader: SourceCommentsLoader, sort: CommentsSort, index: Int, offset: Int) {
        val current = entry?.takeIf { it.loader === loader } ?: return
        current.position = ListPosition(index = index, offset = offset, sort = sort)
    }

    fun showDocked() {
        mutableDocked.value = true
    }

    fun hideDocked() {
        mutableDocked.value = false
    }

    /** The top bar's comments button while comments dock: it opens and closes the panel. */
    fun toggleDocked() {
        mutableDocked.value = !mutableDocked.value
    }

    private fun clear() {
        entry?.job?.cancel()
        entry = null
    }
}
// MIKO <--
