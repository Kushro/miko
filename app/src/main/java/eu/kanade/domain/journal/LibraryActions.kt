package eu.kanade.domain.journal

import eu.kanade.domain.manga.model.hasCustomCover
import eu.kanade.domain.selection.decodeAddDestination
import eu.kanade.domain.selection.destinationIdsOf
import eu.kanade.domain.selection.encodeAddDestination
import eu.kanade.domain.selection.nextAddDestination
import eu.kanade.domain.track.interactor.AddTracks
import eu.kanade.tachiyomi.data.cache.CoverCache
import eu.kanade.tachiyomi.util.removeCovers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import logcat.LogPriority
import mihon.domain.source.interactor.UpdateMangaFromRemote
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.journal.interactor.LibraryMutations
import tachiyomi.domain.journal.model.ActionEffect
import tachiyomi.domain.journal.model.ActionOrigin
import tachiyomi.domain.journal.model.ActionReceipt
import tachiyomi.domain.journal.model.CategoryAssignment
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import java.util.concurrent.ConcurrentHashMap

/**
 * MIKO — what the screens call to add, remove or recategorise titles (R1.1).
 *
 * The database part is [LibraryMutations]: one transaction, journaled for "Undo". What follows
 * the commit, tracker binding for enhanced trackers and the optional "fetch metadata/chapters on
 * add", is network work: it runs here afterwards, on an app-wide scope so it survives the screen,
 * with at most [MAX_REMOTE_PER_SOURCE] titles in flight per source. The library badge therefore
 * never waits for the network. Every method returns null when the transaction failed (nothing written).
 */
class LibraryActions(
    private val mutations: LibraryMutations,
    private val sourceManager: SourceManager,
    private val addTracks: AddTracks,
    private val updateMangaFromRemote: UpdateMangaFromRemote,
    private val libraryPreferences: LibraryPreferences,
    private val coverCache: CoverCache,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val perSource = ConcurrentHashMap<Long, Semaphore>()

    /**
     * @param bindTrackers false when the caller binds enhanced trackers itself (details screen).
     * @param fetchRemote false when the caller already has fresh details (details screen).
     */
    suspend fun add(
        mangas: List<Manga>,
        assignment: CategoryAssignment,
        origin: ActionOrigin,
        bindTrackers: Boolean = true,
        fetchRemote: Boolean = true,
    ): ActionReceipt? = guarded {
        val receipt = mutations.addToLibrary(mangas.map(Manga::id), assignment, origin)
        if (receipt.applied > 0) {
            followUp(mangas.filterNot(Manga::favorite), bindTrackers, fetchRemote)
            // MIKO --> annex Request 1
            rememberAddDestination(assignment, origin)
            // MIKO <--
        }
        receipt
    }

    // MIKO --> annex Request 1
    /**
     * The catalog's "Add" button adds where the last add from a catalog or a title's details went
     * (`miko_add_destination`, most recent first). Library, history and updates adds don't count.
     */
    private fun rememberAddDestination(assignment: CategoryAssignment, origin: ActionOrigin) {
        if (origin !in ADD_DESTINATION_ORIGINS) return
        val preference = libraryPreferences.addButtonDestination()
        val previous = decodeAddDestination(preference.get())
        preference.set(encodeAddDestination(nextAddDestination(previous, destinationIdsOf(assignment))))
    }
    // MIKO <--

    /**
     * Removes [mangas] from the library and deletes their cached and custom covers, as the
     * inherited removal does. A deleted custom cover is reported as not undoable.
     */
    suspend fun remove(
        mangas: List<Manga>,
        origin: ActionOrigin,
        downloadsDeleted: Boolean = false,
    ): ActionReceipt? = guarded {
        val distinct = mangas.distinctBy(Manga::id)
        val hadCustomCover = distinct.any { it.hasCustomCover(coverCache) }
        distinct.forEach { it.removeCovers(coverCache) }
        val effects = buildSet {
            if (hadCustomCover) add(ActionEffect.COVERS)
            if (downloadsDeleted) add(ActionEffect.DOWNLOADS)
        }
        mutations.removeFromLibrary(distinct.map(Manga::id), origin, effects)
    }

    suspend fun setCategories(
        mangaIds: List<Long>,
        assignment: CategoryAssignment,
        origin: ActionOrigin,
    ): ActionReceipt? = guarded { mutations.setCategories(mangaIds, assignment, origin) }

    /** "Move to…": journaled with the target as its label ("10 moved to Action"). */
    suspend fun moveToCategory(
        mangaIds: List<Long>,
        assignment: CategoryAssignment,
        targetCategoryId: Long,
        origin: ActionOrigin,
    ): ActionReceipt? = guarded { mutations.moveToCategory(mangaIds, assignment, targetCategoryId, origin) }

    /**
     * A failed transaction wrote nothing; it is logged and reported as null instead of crashing the
     * non-cancellable coroutine of the calling screen, like the inherited interactors did.
     */
    private suspend fun guarded(block: suspend () -> ActionReceipt): ActionReceipt? = try {
        block()
    } catch (e: Exception) {
        logcat(LogPriority.ERROR, e) { "Library action failed; nothing was written" }
        null
    }

    private fun followUp(mangas: List<Manga>, bindTrackers: Boolean, fetchRemote: Boolean) {
        val fetchDetails = fetchRemote && libraryPreferences.fetchMetadataOnAdd().get()
        val fetchChapters = fetchRemote && libraryPreferences.fetchChaptersOnAdd().get()
        if (!bindTrackers && !fetchDetails && !fetchChapters) return
        mangas.forEach { manga ->
            scope.launch {
                perSource.getOrPut(manga.source) { Semaphore(MAX_REMOTE_PER_SOURCE) }.withPermit {
                    val source = sourceManager.getOrStub(manga.source)
                    if (bindTrackers) {
                        try {
                            addTracks.bindEnhancedTrackers(manga, source)
                        } catch (e: Exception) {
                            logcat(LogPriority.WARN, e) { "Could not bind trackers for ${manga.title}" }
                        }
                    }
                    if (fetchDetails || fetchChapters) {
                        // The pre-add `manga` on purpose: not a favorite yet, so the source title applies.
                        updateMangaFromRemote(
                            source = source,
                            manga = manga,
                            fetchDetails = fetchDetails,
                            fetchChapters = fetchChapters,
                        )
                    }
                }
            }
        }
    }

    companion object {
        const val MAX_REMOTE_PER_SOURCE = 2

        // MIKO --> annex Request 1
        private val ADD_DESTINATION_ORIGINS = setOf(
            ActionOrigin.CATALOG,
            ActionOrigin.SOURCE_FEED,
            ActionOrigin.GLOBAL_SEARCH,
            ActionOrigin.DETAILS,
        )
        // MIKO <--
    }
}
