package eu.kanade.tachiyomi.ui.browse.source.globalsearch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.produceState
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.source.interactor.GetSourceCategories
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.util.ioCoroutineScope
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.ui.browse.source.AdultSourceFilter
import eu.kanade.tachiyomi.ui.browse.source.sourceIdsInPreset
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mihon.domain.manga.model.toDomainManga
import tachiyomi.core.common.preference.toggle
import tachiyomi.core.common.util.QuerySanitizer.sanitize
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

abstract class SearchScreenModel(
    initialState: State = State(),
    sourcePreferences: SourcePreferences = Injekt.get(),
    private val sourceManager: SourceManager = Injekt.get(),
    private val extensionManager: ExtensionManager = Injekt.get(),
    private val networkToLocalManga: NetworkToLocalManga = Injekt.get(),
    private val getManga: GetManga = Injekt.get(),
    private val preferences: SourcePreferences = Injekt.get(),
    // MIKO -->
    private val getSourceCategories: GetSourceCategories = Injekt.get(),
    // MIKO <--
) : StateScreenModel<SearchScreenModel.State>(initialState) {

    private val coroutineDispatcher = Executors.newFixedThreadPool(5).asCoroutineDispatcher()

    // MIKO --> R1.8: one job per source, so a chip change cancels only the sources it drops.
    private val sourceJobs = ConcurrentHashMap<Long, Job>()

    /** Filter imposed for this screen only (e.g. searching one extension); never saved. */
    private var sessionSourceFilter: SourceFilter? = null
    // MIKO <--

    private val enabledLanguages = sourcePreferences.enabledLanguages().get()
    private val disabledSources = sourcePreferences.disabledSources().get()
    protected val pinnedSources = sourcePreferences.pinnedSources().get()

    // MIKO -->
    private val activeSourcePreset = sourcePreferences.activeSourcePreset().get()
    private val hasActiveSourcePreset = activeSourcePreset.isNotEmpty()

    /**
     * Ids of the sources belonging to the active preset; empty when no preset is active.
     * Entries of `sourcesTabSourcesInCategories` have the shape `"<sourceId>|<category>"`.
     */
    private val sourcesInActivePreset: Set<Long> = sourceIdsInPreset(
        membership = sourcePreferences.sourcesTabSourcesInCategories().get(),
        preset = activeSourcePreset,
    )

    /** Adult built-ins stay out of the search unless shown in Settings, pinned or in a preset. */
    private val adultSourceFilter = AdultSourceFilter.current(sourcePreferences, sourceManager)
    // MIKO <--

    private var lastQuery: String? = null
    private var lastSourceFilter: SourceFilter? = null

    protected var extensionFilter: String? = null

    open val sortComparator = { map: Map<Source, SearchItemResult> ->
        compareBy<Source>(
            { (map[it] as? SearchItemResult.Success)?.isEmpty ?: true },
            { "${it.id}" !in pinnedSources },
            { "${it.name.lowercase()} (${it.lang})" },
        )
    }

    init {
        // MIKO --> R1.8: resolve the scope before a subclass fires its first search, so that search
        // already covers the right sources instead of the state's placeholder.
        mutableState.update {
            it.copy(
                sourceFilter = effectiveSourceFilter(
                    filter = preferences.globalSearchPinnedState().get(),
                    presets = preferences.sourcesTabCategories().get(),
                ),
            )
        }
        // MIKO <--
        screenModelScope.launch {
            preferences.globalSearchFilterState().changes().collectLatest { state ->
                mutableState.update { it.copy(onlyShowHasResults = state) }
            }
        }
        // KMK -->
        screenModelScope.launch {
            // MIKO -->
            // The stored filter can name a source preset that no longer exists, so the preset list
            // travels in the same collector: a stale name falls back to `All`, resets the
            // preference and is surfaced once through `State.stalePreset`.
            combine(
                preferences.globalSearchPinnedState().changes(),
                getSourceCategories.subscribe(),
            ) { filter, presets -> filter to presets }
                .collectLatest { (filter, presets) ->
                    val stalePreset = (filter as? SourceFilter.Preset)?.name
                        ?.takeIf { name -> name !in presets }
                    if (stalePreset != null) {
                        preferences.globalSearchPinnedState().set(SourceFilter.All)
                    }
                    mutableState.update {
                        it.copy(
                            sourceFilter = if (stalePreset != null) {
                                SourceFilter.All
                            } else {
                                effectiveSourceFilter(filter, presets)
                            },
                            presets = presets.toImmutableList(),
                            stalePreset = stalePreset ?: it.stalePreset,
                        )
                    }
                }
            // MIKO <--
        }
        // KMK <--
    }

    @Composable
    fun getManga(initialManga: Manga): androidx.compose.runtime.State<Manga> {
        return produceState(initialValue = initialManga) {
            getManga.subscribe(initialManga.url, initialManga.source)
                .filterNotNull()
                .collectLatest { manga ->
                    value = manga
                }
        }
    }

    // MIKO -->
    /**
     * The filter in force: a per-screen override, else the saved choice, else the R1.8 default
     * (active preset, then pinned sources, then all). [filter] is the stored value, which reads as
     * the preference default when nothing was saved, hence the `isSet()` check.
     */
    private fun effectiveSourceFilter(filter: SourceFilter, presets: Collection<String>): SourceFilter {
        sessionSourceFilter?.let { return it }
        return resolveSourceFilter(
            saved = filter.takeIf { preferences.globalSearchPinnedState().isSet() },
            activePreset = activeSourcePreset,
            presets = presets,
            hasPinnedSources = hasPinnedSources(),
        )
    }

    /**
     * Uses [filter] for this screen without saving it, so the default keeps applying to later
     * searches (searching one extension needs every source of that extension, not the pinned ones).
     */
    protected fun useSourceFilterForSession(filter: SourceFilter) {
        sessionSourceFilter = filter
        mutableState.update { it.copy(sourceFilter = filter) }
    }

    /**
     * Sources reachable by the search before the [SourceFilter] chip is applied: enabled language,
     * not disabled, and inside the active source preset of the Sources tab (if any).
     */
    private fun sourcesBeforeFilter(): List<Source> {
        return sourceManager.getVisibleSources()
            .filter { it.lang in enabledLanguages && "${it.id}" !in disabledSources }
            .filter { !hasActiveSourcePreset || it.id in sourcesInActivePreset }
            .filter { adultSourceFilter.isVisible(it.id) }
    }

    /**
     * Same list restricted to [preset] instead of the active preset. Membership is read on demand:
     * it is only needed while filtering and changes are rare.
     */
    private fun sourcesInPreset(preset: String): List<Source> {
        val presetSourceIds = sourceIdsInPreset(
            membership = preferences.sourcesTabSourcesInCategories().get(),
            preset = preset,
        )
        return sourceManager.getVisibleSources()
            .filter { it.lang in enabledLanguages && "${it.id}" !in disabledSources }
            .filter { it.id in presetSourceIds }
    }
    // MIKO <--

    open fun getEnabledSources(): List<Source> {
        // MIKO -->
        // Picking a preset inside the search *replaces* the active-preset restriction: the explicit
        // choice made here wins over the one made in the Sources tab.
        val chipPreset = (state.value.sourceFilter as? SourceFilter.Preset)?.name
        val sources = if (chipPreset != null) sourcesInPreset(chipPreset) else sourcesBeforeFilter()
        // MIKO <--
        return sources.sortedWith(
            compareBy(
                { "${it.id}" !in pinnedSources },
                { "${it.name.lowercase()} (${it.lang})" },
            ),
        )
    }

    // KMK -->
    fun hasPinnedSources(): Boolean {
        // MIKO -->
        // Computed before the chip filter: whether the "Pinned" chip is worth offering must not
        // depend on the chip that happens to be selected, or picking a preset with no pinned
        // sources in it would hide the way back to "Pinned".
        return sourcesBeforeFilter().any { "${it.id}" in pinnedSources }
        // MIKO <--
    }

    fun shouldPinnedSourcesHidden() {
        // MIKO -->
        // Only the pinned-only filter is invalidated by "there are no pinned sources"; a preset
        // selection must survive.
        if (preferences.globalSearchPinnedState().get() != SourceFilter.PinnedOnly) return
        // R1.8: a filter the user never picked is resolved on the fly (it falls back to All when
        // nothing is pinned); writing All here would turn the default into a saved choice.
        if (!preferences.globalSearchPinnedState().isSet()) return
        // MIKO <--
        if (!hasPinnedSources()) {
            preferences.globalSearchPinnedState().set(SourceFilter.All)
        }
    }
    // KMK <--

    private fun getSelectedSources(): List<Source> {
        val enabledSources = getEnabledSources()

        val filter = extensionFilter
        if (filter.isNullOrEmpty()) {
            return enabledSources
        }

        // SY -->
        val filteredSourceIds = extensionManager.installedExtensionsFlow.value
            .filter { it.pkgName == filter }
            .flatMap { it.sources }
            .map { it.id }
        return enabledSources.filter { it.id in filteredSourceIds }
        // SY <--
    }

    fun updateSearchQuery(query: String?) {
        mutableState.update { it.copy(searchQuery = query) }
    }

    fun setSourceFilter(filter: SourceFilter) {
        // MIKO -->
        sessionSourceFilter = null
        // MIKO <--
        preferences.globalSearchPinnedState().set(filter)
        // MIKO -->
        // Apply it right away instead of waiting for the preference collector: `search()` reads the
        // filter from the state, and its "same query, same filter" short-circuit would otherwise
        // drop the very search this tap asked for. The collector later sets the same value.
        mutableState.update { it.copy(sourceFilter = filter) }
        // MIKO <--
        search()
    }

    fun toggleFilterResults() {
        preferences.globalSearchFilterState().toggle()
    }

    fun search() {
        val query = state.value.searchQuery
        val sourceFilter = state.value.sourceFilter

        if (query.isNullOrBlank()) return

        val sameQuery = this.lastQuery == query
        if (sameQuery && this.lastSourceFilter == sourceFilter) return

        this.lastQuery = query
        this.lastSourceFilter = sourceFilter

        // MIKO --> R1.8: re-scope instead of restarting. Changing the chip during a search swaps the
        // list at once, keeps the queries still in scope, cancels the ones that left it and only
        // queries the sources that entered it.
        val sources = getSelectedSources()
        val previousById = state.value.items.mapKeys { (source, _) -> source.id }
        val plan = planSearchScope(
            scope = sources.map { it.id },
            previous = previousById,
            sameQuery = sameQuery,
        )
        plan.cancel.forEach { id -> sourceJobs.remove(id)?.cancel() }

        updateItems(
            sources
                .associateWith { source ->
                    if (sameQuery) previousById[source.id] ?: SearchItemResult.Loading else SearchItemResult.Loading
                }
                .toPersistentMap(),
        )

        val sourcesById = sources.associateBy { it.id }
        plan.launch.forEach { id -> sourcesById[id]?.let { launchSourceSearch(it, query) } }
        // MIKO <--
    }

    // MIKO -->
    /** Queries again only the sources whose last query failed. */
    fun retryFailed() {
        val query = lastQuery ?: return
        val failed = failedSourceIds(state.value.items.mapKeys { (source, _) -> source.id }).toSet()
        if (failed.isEmpty()) return
        val sources = state.value.items.keys.filter { it.id in failed }
        mutableState.update { current ->
            val items = current.items + sources.associateWith { SearchItemResult.Loading }
            current.copy(items = items.toSortedMap(sortComparator(items)).toPersistentMap())
        }
        sources.forEach { launchSourceSearch(it, query) }
    }

    private fun launchSourceSearch(source: Source, query: String) {
        sourceJobs.remove(source.id)?.cancel()
        sourceJobs[source.id] = ioCoroutineScope.launch {
            try {
                val page = withContext(coroutineDispatcher) {
                    source.getSearchManga(1, query.sanitize(), source.getFilterList())
                }

                val titles = page.mangas
                    .map { it.toDomainManga(source.id) }
                    .distinctBy { it.url }
                    .let { networkToLocalManga(it) }

                if (isActive) {
                    updateItem(source, SearchItemResult.Success(titles))
                }
            } catch (e: Exception) {
                if (isActive) {
                    updateItem(source, SearchItemResult.Error(e))
                }
            }
        }
    }
    // MIKO <--

    private fun updateItems(items: Map<Source, SearchItemResult>) {
        mutableState.update {
            it.copy(
                items = items
                    .toSortedMap(sortComparator(items))
                    .toPersistentMap(),
            )
        }
    }

    private fun updateItem(source: Source, result: SearchItemResult) {
        // MIKO --> R1.8: merge inside `update` so results finishing together don't overwrite each
        // other, and drop a late result for a source that already left the scope.
        mutableState.update { current ->
            if (source !in current.items) return@update current
            val items = current.items + (source to result)
            current.copy(items = items.toSortedMap(sortComparator(items)).toPersistentMap())
        }
        // MIKO <--
    }

    fun setMigrateDialog(currentId: Long, target: Manga) {
        screenModelScope.launchIO {
            val current = getManga.await(currentId) ?: return@launchIO
            mutableState.update { it.copy(dialog = Dialog.Migrate(target, current)) }
        }
    }

    fun clearDialog() {
        mutableState.update { it.copy(dialog = null) }
    }

    // MIKO -->
    /** Consumes the one-shot "the selected preset is gone" notice. */
    fun dismissStalePreset() {
        mutableState.update { it.copy(stalePreset = null) }
    }
    // MIKO <--

    @Immutable
    data class State(
        val from: Manga? = null,
        val searchQuery: String? = null,
        val sourceFilter: SourceFilter = SourceFilter.PinnedOnly,
        val onlyShowHasResults: Boolean = false,
        val items: PersistentMap<Source, SearchItemResult> = persistentMapOf(),
        val dialog: Dialog? = null,
        // MIKO -->
        /** Source presets that can be picked as a filter, sorted case-insensitively. */
        val presets: ImmutableList<String> = persistentListOf(),
        /** Name of a selected preset that no longer exists; shown once as a snackbar. */
        val stalePreset: String? = null,
        // MIKO <--
    ) {
        val progress: Int = items.count { it.value !is SearchItemResult.Loading }
        val total: Int = items.size
        val filteredItems = items.filter { (_, result) -> result.isVisible(onlyShowHasResults) }
            .toImmutableMap()

        // MIKO -->
        /** Sources whose last query failed; drives "Retry failed (N)". */
        val failedCount: Int = items.count { it.value is SearchItemResult.Error }
        // MIKO <--
    }

    sealed interface Dialog {
        data class Migrate(val target: Manga, val current: Manga) : Dialog
    }
}

sealed interface SourceFilter {

    data object All : SourceFilter

    data object PinnedOnly : SourceFilter

    // MIKO -->
    /**
     * Restrict the search to the sources of one source preset (i.e. one source category).
     *
     * This *replaces* the active-preset restriction of the Sources tab while it is selected.
     */
    data class Preset(val name: String) : SourceFilter

    /**
     * String form stored in `SourcePreferences.globalSearchPinnedState()`.
     *
     * `"All"` / `"PinnedOnly"` are byte-compatible with what `getEnum` used to write, so the
     * preference survives the enum → sealed interface change without a migration. Anything else
     * that is not a `"PRESET:<name>"` entry (including a preset with an empty name, which cannot
     * exist) falls back to the default, [PinnedOnly].
     */
    object Serializer {

        private const val ALL = "All"
        private const val PINNED_ONLY = "PinnedOnly"
        private const val PRESET_PREFIX = "PRESET:"

        fun serialize(value: SourceFilter): String = when (value) {
            SourceFilter.All -> ALL
            SourceFilter.PinnedOnly -> PINNED_ONLY
            is SourceFilter.Preset -> PRESET_PREFIX + value.name
        }

        fun deserialize(serialized: String): SourceFilter = when {
            serialized == ALL -> SourceFilter.All
            serialized == PINNED_ONLY -> SourceFilter.PinnedOnly
            serialized.startsWith(PRESET_PREFIX) -> {
                val name = serialized.removePrefix(PRESET_PREFIX)
                if (name.isEmpty()) SourceFilter.PinnedOnly else SourceFilter.Preset(name)
            }
            else -> SourceFilter.PinnedOnly
        }
    }
    // MIKO <--
}

sealed interface SearchItemResult {
    data object Loading : SearchItemResult

    data class Error(
        val throwable: Throwable,
    ) : SearchItemResult

    data class Success(
        val result: List<Manga>,
    ) : SearchItemResult {
        val isEmpty: Boolean
            get() = result.isEmpty()
    }

    fun isVisible(onlyShowHasResults: Boolean): Boolean {
        return !onlyShowHasResults || (this is Success && !this.isEmpty)
    }
}
