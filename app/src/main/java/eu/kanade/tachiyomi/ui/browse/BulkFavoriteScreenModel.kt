package eu.kanade.tachiyomi.ui.browse

import androidx.compose.runtime.Immutable
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastDistinctBy
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastForEachIndexed
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.journal.LibraryActions
import eu.kanade.domain.manga.interactor.UpdateManga
import eu.kanade.domain.selection.AddDestination
import eu.kanade.domain.selection.CategoryCheck
import eu.kanade.domain.selection.DEFAULT_CATEGORY_ROW
import eu.kanade.domain.selection.QuickAddTarget
import eu.kanade.domain.selection.anchorAfterToggle
import eu.kanade.domain.selection.categoryChecks
import eu.kanade.domain.selection.decodeAddDestination
import eu.kanade.domain.selection.encodeAddDestination
import eu.kanade.domain.selection.invertSelectionOf
import eu.kanade.domain.selection.nextAddDestination
import eu.kanade.domain.selection.quickAddTarget
import eu.kanade.domain.selection.rangeSelection
import eu.kanade.domain.selection.resolveAddDestination
import eu.kanade.domain.source.catalog.withLibraryState
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.track.interactor.AddTracks
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.BulkSelectionToolbar
import eu.kanade.presentation.manga.DuplicateMangaDialog
import eu.kanade.tachiyomi.data.cache.CoverCache
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import mihon.domain.source.interactor.UpdateMangaFromRemote
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.mapAsCheckboxState
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.interactor.SetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.chapter.interactor.SetMangaDefaultChapterFlags
import tachiyomi.domain.journal.model.ActionOrigin
import tachiyomi.domain.journal.model.CategoryAssignment
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetDuplicateLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaWithChapterCount
import tachiyomi.domain.source.service.SourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class BulkFavoriteScreenModel(
    initialState: State = State(),
    private val sourceManager: SourceManager = Injekt.get(),
    private val libraryPreferences: LibraryPreferences = Injekt.get(),
    private val getDuplicateLibraryManga: GetDuplicateLibraryManga = Injekt.get(),
    private val getCategories: GetCategories = Injekt.get(),
    private val setMangaCategories: SetMangaCategories = Injekt.get(),
    private val updateManga: UpdateManga = Injekt.get(),
    private val coverCache: CoverCache = Injekt.get(),
    private val setMangaDefaultChapterFlags: SetMangaDefaultChapterFlags = Injekt.get(),
    private val addTracks: AddTracks = Injekt.get(),
    private val updateMangaFromRemote: UpdateMangaFromRemote = Injekt.get(),
    // MIKO -->
    private val libraryActions: LibraryActions = Injekt.get(),
    private val sourcePreferences: SourcePreferences = Injekt.get(),
    /** The screen this selection lives on, as the Activity screen names it ("From global search"). */
    private val origin: ActionOrigin = ActionOrigin.CATALOG,
    private val uiPreferences: UiPreferences = Injekt.get(),
    // MIKO <--
) : StateScreenModel<BulkFavoriteScreenModel.State>(initialState) {

    fun backHandler() {
        toggleSelectionMode(false)
    }

    fun toggleSelectionMode(newMode: Boolean? = null) {
        mutableState.update { state ->
            val mode = newMode ?: !state.selectionMode
            state.copy(
                selectionMode = mode,
                selection = if (mode) state.selection else persistentListOf(),
                // MIKO: a closed selection forgets its range anchor
                anchorId = if (mode) state.anchorId else null,
            )
        }
    }

    fun select(manga: Manga) {
        toggleSelection(manga, toSelectedState = true)
    }

    /**
     * @param toSelectedState set to `true` to only Select, set to `false` to only Unselect
     */
    fun toggleSelection(manga: Manga, toSelectedState: Boolean? = null) {
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                val isSelected = list.fastAny { it.id == manga.id }
                val shouldSelect = toSelectedState ?: !isSelected
                // Both condition to avoid adding duplicate entries
                if (shouldSelect && !isSelected) {
                    list.add(manga)
                } else if (!shouldSelect && isSelected) {
                    list.removeAll { it.id == manga.id }
                }
            }
            state.copy(
                selection = newSelection,
                selectionMode = newSelection.isNotEmpty(),
                // MIKO --> R1.4: a tap moves the range anchor, so a later long-press ranges from it
                anchorId = anchorAfterToggle(
                    currentAnchor = state.anchorId,
                    toggledId = manga.id,
                    nowSelected = newSelection.fastAny { it.id == manga.id },
                    remainingIds = newSelection.map(Manga::id),
                ),
                // MIKO <--
            )
        }
    }

    fun reverseSelection(mangas: List<Manga>) {
        mutableState.update { state ->
            val newSelection = mangas.filterNot { manga ->
                state.selection.contains(manga)
            }
                .fastDistinctBy { it.id }
                .toPersistentList()
            state.copy(
                selection = newSelection,
                selectionMode = newSelection.isNotEmpty(),
            )
        }
    }

    /**
     * Called when user click on [BulkSelectionToolbar]'s `Favorite` button.
     * It will then look for any duplicated mangas.
     * - If there is any, it will show the [DuplicateMangaDialog].
     * - If not then it will call the [addFavoriteDuplicate].
     */
    fun addFavorite(startIdx: Int = 0) {
        screenModelScope.launch {
            startRunning()
            val entryWithDuplicates = getDuplicateLibraryManga(startIdx)
            if (entryWithDuplicates != null) {
                val (index, manga, duplicates) = entryWithDuplicates
                if (state.value.selection.size == 1) {
                    // If only one manga is selected, show the multiple-duplicates dialog.
                    setDialog(Dialog.AddDuplicateManga(manga, duplicates))
                } else {
                    setDialog(Dialog.BulkAllowDuplicate(manga, duplicates, index))
                }
            } else {
                addFavoriteDuplicate()
            }
        }
    }

    /**
     * Add mangas to library if there is default category or no category exists.
     * If not, it shows the categories list.
     *
     * @param skipAllDuplicates if true, skip all duplicates and add all selected mangas to library.
     * if false, allow all duplicates and add all selected mangas to library
     */
    internal fun addFavoriteDuplicate(skipAllDuplicates: Boolean = false) {
        screenModelScope.launch {
            val mangaList = if (skipAllDuplicates) getNotDuplicateLibraryMangas() else state.value.selection
            if (mangaList.isEmpty()) {
                stopRunning()
                toggleSelectionMode(false)
                return@launch
            }
            val categories = getCategories()
            val defaultCategoryId = libraryPreferences.defaultCategory().get()
            val defaultCategory = categories.find { it.id == defaultCategoryId.toLong() }
            // MIKO --> R1.6: while "always ask" is set, the categories last confirmed in the sheet
            // are used, as the "Add to ‹X›" action of the selection bar promises.
            val quickTarget = quickAddTarget(
                defaultCategory = defaultCategoryId,
                lastUsed = libraryPreferences.lastUsedCategories().get(),
                userCategoryIds = categories.mapTo(HashSet()) { it.id },
            )
            // annex Request 1: any style but "Classic" adds to the remembered destination
            val addDestination = if (uiPreferences.addButtonStyle().get().remembersDestination) {
                resolveAddDestination(
                    stored = decodeAddDestination(libraryPreferences.addButtonDestination().get()),
                    defaultCategory = defaultCategoryId,
                    userCategoryIds = categories.mapTo(HashSet()) { it.id },
                )
            } else {
                null
            }
            // MIKO <--

            when {
                // MIKO --> annex Request 1
                addDestination is AddDestination.Categories -> {
                    stopRunning()
                    setMangasCategories(mangaList, addDestination.assignmentIds, emptyList())
                }
                // MIKO <--

                // Default category set
                defaultCategory != null -> {
                    stopRunning()
                    setMangasCategories(mangaList, listOf(defaultCategory.id), emptyList())
                }

                // Automatic 'Default' or no categories
                defaultCategoryId == 0 || categories.isEmpty() -> {
                    stopRunning()
                    // Automatic 'Default' or no categories
                    setMangasCategories(mangaList, emptyList(), emptyList())
                }

                // MIKO --> R1.6
                quickTarget is QuickAddTarget.Categories -> {
                    stopRunning()
                    setMangasCategories(mangaList, quickTarget.ids, emptyList())
                }
                // MIKO <--

                else -> {
                    // Get indexes of the common categories to preselect.
                    val common = getCommonCategories(mangaList)
                    // Get indexes of the mix categories to preselect.
                    val mix = getMixCategories(mangaList)
                    val preselected = categories
                        .map {
                            when (it) {
                                in common -> CheckboxState.State.Checked(it)
                                in mix -> CheckboxState.TriState.Exclude(it)
                                else -> CheckboxState.State.None(it)
                            }
                        }
                        .toImmutableList()
                    stopRunning()
                    setDialog(Dialog.ChangeMangasCategory(mangaList, preselected))
                }
            }
        }
    }

    private suspend fun getNotDuplicateLibraryMangas(): List<Manga> {
        return state.value.selection.filterNot { manga ->
            getDuplicateLibraryManga(manga).isNotEmpty()
        }
    }

    private suspend fun getDuplicateLibraryManga(startIdx: Int = 0): Triple<Int, Manga, List<MangaWithChapterCount>>? {
        val mangas = state.value.selection
        mangas.fastForEachIndexed { index, manga ->
            if (index < startIdx) return@fastForEachIndexed
            val duplicates = getDuplicateLibraryManga(manga)
            if (duplicates.isEmpty()) return@fastForEachIndexed
            return Triple(index, manga, duplicates)
        }
        return null
    }

    internal fun removeDuplicateSelectedManga(index: Int) {
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                list.removeAt(index)
            }
            state.copy(selection = newSelection)
        }
    }

    /**
     * Bulk update categories of manga using old and new common categories.
     *
     * @param mangaList the list of manga to move.
     * @param addCategories the categories to add for all mangas.
     * @param removeCategories the categories to remove in all mangas.
     */
    internal fun setMangasCategories(mangaList: List<Manga>, addCategories: List<Long>, removeCategories: List<Long>) {
        // MIKO --> R1.1/R1.2: one journaled transaction for the whole selection. Titles already in
        // the library are skipped (and reported), no longer silently recategorised. The selection
        // closes once the write has committed, not before it starts.
        screenModelScope.launchNonCancellable {
            startRunning()
            libraryActions.add(
                mangas = mangaList,
                assignment = CategoryAssignment.Delta(add = addCategories, remove = removeCategories),
                origin = origin,
            )
            stopRunning()
            toggleSelectionMode(false)
        }
        // MIKO <--
    }

    private fun moveMangaToCategoriesAndAddToLibrary(manga: Manga, categories: List<Long>) {
        moveMangaToCategory(manga.id, categories)
        if (manga.favorite) return

        screenModelScope.launchIO {
            try {
                val source = sourceManager.getOrStub(manga.source)
                setMangaDefaultChapterFlags.await(manga)
                addTracks.bindEnhancedTrackers(manga, source)
                updateManga.awaitUpdateFavorite(manga.id, true)
                val fetchMetadataOnAdd = libraryPreferences.fetchMetadataOnAdd().get()
                val fetchChaptersOnAdd = libraryPreferences.fetchChaptersOnAdd().get()
                if (fetchMetadataOnAdd || fetchChaptersOnAdd) {
                    try {
                        updateMangaFromRemote(
                            source = source,
                            manga = manga,
                            fetchDetails = fetchMetadataOnAdd,
                            fetchChapters = fetchChaptersOnAdd,
                            // FIXME (KMK): Should have throttle here
                        )
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e)
                    }
                }
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
            }
        }
    }

    private fun moveMangaToCategory(mangaId: Long, categoryIds: List<Long>) {
        screenModelScope.launchIO {
            setMangaCategories.await(mangaId, categoryIds)
        }
    }

    /**
     * Returns the common categories for the given list of manga.
     *
     * @param mangas the list of manga.
     */
    private suspend fun getCommonCategories(mangas: List<Manga>): Collection<Category> {
        if (mangas.isEmpty()) return emptyList()
        return mangas
            .map { getCategories.await(it.id).toSet() }
            .reduce { set1, set2 -> set1.intersect(set2) }
    }

    /**
     * Returns the mix (non-common) categories for the given list of manga.
     *
     * @param mangas the list of manga.
     */
    private suspend fun getMixCategories(mangas: List<Manga>): Collection<Category> {
        if (mangas.isEmpty()) return emptyList()
        val mangaCategories = mangas.map { getCategories.await(it.id).toSet() }
        val common = mangaCategories.reduce { set1, set2 -> set1.intersect(set2) }
        return mangaCategories.flatten().distinct().subtract(common)
    }

    /**
     * Get user categories.
     *
     * @return List of categories, not including the default category
     */
    private suspend fun getCategories(): List<Category> {
        return getCategories.subscribe()
            .firstOrNull()
            ?.filterNot { it.isSystemCategory }
            .orEmpty()
    }

    private fun moveMangaToCategories(manga: Manga, vararg categories: Category) {
        moveMangaToCategories(manga, categories.filter { it.id != 0L }.map { it.id })
    }

    private fun moveMangaToCategories(manga: Manga, categoryIds: List<Long>) {
        screenModelScope.launchIO {
            setMangaCategories.await(
                mangaId = manga.id,
                categoryIds = categoryIds.toList(),
            )
        }
    }

    /**
     * Adds or removes a manga from the library.
     *
     * @param manga the manga to update.
     */
    internal fun changeMangaFavorite(manga: Manga) {
        // MIKO --> R1.1/R1.2: journaled add/remove in one transaction; trackers and the optional
        // remote fetch run after the commit (LibraryActions), at most 2 at a time per source.
        screenModelScope.launchNonCancellable {
            if (manga.favorite) {
                libraryActions.remove(listOf(manga), origin)
            } else {
                libraryActions.add(
                    mangas = listOf(manga),
                    assignment = CategoryAssignment.Delta(add = emptyList(), remove = emptyList()),
                    origin = origin,
                )
            }
        }
        // MIKO <--
    }

    // MIKO --> R1.1/R1.2
    private fun addToLibraryJournaled(manga: Manga, categoryIds: List<Long>) {
        screenModelScope.launchNonCancellable {
            libraryActions.add(listOf(manga), CategoryAssignment.Replace(categoryIds), origin)
        }
    }
    // MIKO <--

    internal fun addFavorite(manga: Manga) {
        screenModelScope.launch {
            val categories = getCategories()
            val defaultCategoryId = libraryPreferences.defaultCategory().get()
            val defaultCategory = categories.find { it.id == defaultCategoryId.toLong() }

            when {
                // Default category set
                defaultCategory != null -> {
                    // MIKO --> R1.1: one journaled transaction instead of two unordered writes
                    addToLibraryJournaled(manga, listOf(defaultCategory.id))
                    // MIKO <--
                }

                // Automatic 'Default' or no categories
                defaultCategoryId == 0 || categories.isEmpty() -> {
                    // MIKO --> R1.1
                    addToLibraryJournaled(manga, emptyList())
                    // MIKO <--
                }

                // Choose a category
                else -> {
                    val preselectedIds = getCategories.await(manga.id).map { it.id }
                    setDialog(
                        Dialog.ChangeMangasCategory(
                            listOf(manga),
                            categories.mapAsCheckboxState { it.id in preselectedIds }.toImmutableList(),
                        ),
                    )
                }
            }
        }
    }

    fun addRemoveManga(manga: Manga, haptic: HapticFeedback? = null) {
        screenModelScope.launchIO {
            val duplicates = getDuplicateLibraryManga(manga)
            when {
                manga.favorite -> setDialog(Dialog.RemoveManga(manga))
                duplicates.isNotEmpty() -> setDialog(
                    Dialog.AddDuplicateManga(manga, duplicates),
                )
                else -> addFavorite(manga)
            }
            haptic?.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    internal fun showMigrateDialog(manga: Manga, duplicate: Manga) {
        setDialog(Dialog.Migrate(target = manga, current = duplicate))
    }

    private fun setDialog(dialog: Dialog?) {
        mutableState.update {
            it.copy(dialog = dialog)
        }
    }

    internal fun dismissDialog() {
        mutableState.update {
            it.copy(dialog = null)
        }
    }

    private fun startRunning() {
        mutableState.update {
            it.copy(isRunning = true)
        }
    }

    internal fun stopRunning() {
        mutableState.update {
            it.copy(isRunning = false)
        }
    }

    // MIKO --> R1.4/R1.5/R1.6: the unified selection model of the catalog surfaces
    /**
     * Long-press on a title of a catalog surface (proposal 2.3.1): while selecting it takes the
     * range from the anchor; otherwise it starts a selection, or runs [quickAdd] when the user
     * chose "Quick add" (the inherited behaviour, now with the "Undo" snackbar).
     *
     * @param ordered the titles in the order the screen shows them, for the range.
     */
    fun onCatalogLongPress(
        manga: Manga,
        ordered: () -> List<Manga>,
        haptic: HapticFeedback?,
        quickAdd: () -> Unit = { addRemoveManga(manga, haptic) },
    ) {
        when {
            state.value.selectionMode -> {
                haptic?.performHapticFeedback(HapticFeedbackType.LongPress)
                selectRange(manga, ordered())
            }
            sourcePreferences.catalogLongPress().get() == SourcePreferences.CatalogLongPress.QUICK_ADD -> quickAdd()
            else -> {
                haptic?.performHapticFeedback(HapticFeedbackType.LongPress)
                mutableState.update { state ->
                    state.copy(
                        selection = persistentListOf(manga),
                        selectionMode = true,
                        anchorId = manga.id,
                    )
                }
            }
        }
    }

    private fun selectRange(target: Manga, ordered: List<Manga>) {
        mutableState.update { state ->
            val already = state.selectedIds
            val ids = rangeSelection(ordered.map(Manga::id), already, state.anchorId, target.id)
            val added = (ordered + target)
                .filter { it.id in ids && it.id !in already }
                .distinctBy(Manga::id)
            state.copy(
                selection = state.selection.addAll(added),
                selectionMode = true,
                anchorId = target.id,
            )
        }
    }

    /** "Select all" in one state update (2.3.7): no per-item `select` and no linear scan each. */
    fun selectAll(mangas: List<Manga>) {
        mutableState.update { state ->
            val already = state.selectedIds
            val added = mangas.filter { it.id !in already }.distinctBy(Manga::id)
            val selection = state.selection.addAll(added)
            state.copy(selection = selection, selectionMode = selection.isNotEmpty())
        }
    }

    /** "Invert selection" over [mangas], compared by id (the inherited one compares whole objects). */
    fun invertSelection(mangas: List<Manga>) {
        mutableState.update { state ->
            val ids = invertSelectionOf(mangas.map(Manga::id), state.selectedIds)
            val selection = mangas.filter { it.id in ids }.distinctBy(Manga::id).toPersistentList()
            state.copy(selection = selection, selectionMode = selection.isNotEmpty())
        }
    }

    /** "Category…": the category sheet for the whole selection, saved titles included. */
    fun openCategorySheet() {
        screenModelScope.launchIO {
            val mangas = state.value.selection.toList()
            if (mangas.isEmpty()) return@launchIO
            // Batch G (mockups 03/04): with new titles in the selection, "Category…" opens the same
            // "Add N titles to…" sheet as "Add…"; a selection of saved titles only still edits them.
            if (mangas.any { !it.favorite }) {
                val categories = getCategories()
                val common = getCommonCategories(mangas)
                val mix = getMixCategories(mangas)
                val preselected = categories
                    .map {
                        when (it) {
                            in common -> CheckboxState.State.Checked(it)
                            in mix -> CheckboxState.TriState.Exclude(it)
                            else -> CheckboxState.State.None(it)
                        }
                    }
                    .toImmutableList()
                setDialog(Dialog.ChangeMangasCategory(mangas, preselected))
                return@launchIO
            }
            val perTitle = mangas.map { manga ->
                if (manga.favorite) getCategories.await(manga.id).map { it.id } else emptyList()
            }
            setDialog(Dialog.SetCategoriesSheet(mangas, categoryChecks(perTitle)))
        }
    }

    /**
     * Confirms "Category…": titles not in the library are added with [assignment], saved ones are
     * recategorised with it. One journaled transaction each, so each can be undone.
     */
    fun applyCategorySheet(mangas: List<Manga>, assignment: CategoryAssignment) {
        screenModelScope.launchNonCancellable {
            startRunning()
            val (saved, fresh) = mangas.partition(Manga::favorite)
            if (fresh.isNotEmpty()) libraryActions.add(fresh, assignment, origin)
            if (saved.isNotEmpty()) {
                libraryActions.setCategories(saved.map(Manga::id), assignment, origin)
            }
            stopRunning()
            toggleSelectionMode(false)
        }
    }

    /**
     * R1.7: catalog pages hold snapshots, so a held selection is brought up to date with the
     * screen's set of library ids. The action bar's counts, "Category…" and "Remove" read it.
     */
    fun syncLibraryState(favoriteIds: Set<Long>?) {
        mutableState.update { state ->
            val synced = state.selection.withLibraryState(favoriteIds)
            if (synced === state.selection) state else state.copy(selection = synced.toPersistentList())
        }
    }

    /**
     * Annex Request 1: the destination sheet of the "Add" button. [addOnConfirm] false is the
     * long-press / chevron ("Where does the button add?", saves only); true is the first use
     * ("Add 12 to Xianxia", adds the new titles and remembers).
     */
    fun openAddDestinationSheet(addOnConfirm: Boolean) {
        val mangas = state.value.selection.toList()
        if (addOnConfirm && mangas.none { !it.favorite }) return
        setDialog(Dialog.AddDestinationSheet(mangas, addOnConfirm))
    }

    /** "Use N categories": the new destination, without adding anything yet. */
    fun setAddDestination(checked: List<Long>) {
        val preference = libraryPreferences.addButtonDestination()
        val previous = decodeAddDestination(preference.get())
        preference.set(encodeAddDestination(nextAddDestination(previous, checked)))
    }

    /**
     * First use: adds the new titles of [mangas] to [checked] (saved ones are left alone) and,
     * through `LibraryActions`, remembers [checked] as the destination.
     */
    fun addToNewDestination(mangas: List<Manga>, checked: List<Long>) {
        setMangasCategories(mangas, checked.filter { it != DEFAULT_CATEGORY_ROW }, emptyList())
    }

    /** "Remove from library" of the selection bar; only the saved titles of the selection. */
    fun removeSelectionFromLibrary() {
        val saved = state.value.selection.filter(Manga::favorite)
        if (saved.isEmpty()) return
        screenModelScope.launchNonCancellable {
            libraryActions.remove(saved, origin)
            toggleSelectionMode(false)
        }
    }
    // MIKO <--

    sealed interface Dialog {
        data class Migrate(val target: Manga, val current: Manga) : Dialog
        data class AddDuplicateManga(val manga: Manga, val duplicates: List<MangaWithChapterCount>) : Dialog
        data class BulkAllowDuplicate(val manga: Manga, val duplicates: List<MangaWithChapterCount>, val currentIdx: Int) : Dialog
        data class RemoveManga(val manga: Manga) : Dialog
        data class ChangeMangasCategory(
            val mangas: List<Manga>,
            val initialSelection: ImmutableList<CheckboxState<Category>>,
        ) : Dialog

        // MIKO --> R1.6: "Category…" of the selection bar
        data class SetCategoriesSheet(val mangas: List<Manga>, val initial: Map<Long, CategoryCheck>) : Dialog

        // annex Request 1: the "Add" button's destination sheet
        data class AddDestinationSheet(val mangas: List<Manga>, val addOnConfirm: Boolean) : Dialog
        // MIKO <--
    }

    @Immutable
    data class State(
        val dialog: Dialog? = null,
        val selection: PersistentList<Manga> = persistentListOf(),
        val selectionMode: Boolean = false,
        val isRunning: Boolean = false,
        // MIKO --> R1.4: the title a second long-press takes the range from
        val anchorId: Long? = null,
        // MIKO <--
    ) {
        // MIKO --> R1.4 (2.3.7): O(1) membership for the cells and the range
        val selectedIds: Set<Long> by lazy(LazyThreadSafetyMode.NONE) {
            selection.mapTo(HashSet(selection.size)) { it.id }
        }
        // MIKO <--
    }
}
