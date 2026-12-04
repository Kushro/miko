package eu.kanade.tachiyomi.ui.library

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.util.fastAll
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastFilter
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastMap
import androidx.compose.ui.util.fastMapNotNull
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.core.preference.asState
import eu.kanade.core.util.fastFilterNot
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.chapter.interactor.SetReadStatus
import eu.kanade.domain.download.interactor.DownloadLibraryUnreadChapters
import eu.kanade.domain.journal.LibraryActions
import eu.kanade.domain.manga.interactor.SmartSearchMerge
import eu.kanade.domain.manga.interactor.UpdateManga
import eu.kanade.domain.selection.moveAssignment
import eu.kanade.domain.source.model.SourceKind
import eu.kanade.domain.source.model.sourceKindOf
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.presentation.components.SEARCH_DEBOUNCE_MILLIS
import eu.kanade.presentation.library.components.LibraryToolbarTitle
import eu.kanade.presentation.manga.DownloadAction
import eu.kanade.tachiyomi.data.cache.CoverCache
import eu.kanade.tachiyomi.data.download.DownloadCache
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.library.LibraryUpdateJob
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.source.online.all.MergedSource
import eu.kanade.tachiyomi.util.chapter.getNextUnread
import eu.kanade.tachiyomi.util.removeCovers
import exh.favorites.FavoritesSyncHelper
import exh.log.xLogE
import exh.md.utils.FollowStatus
import exh.md.utils.MdUtil
import exh.metadata.sql.models.SearchTag
import exh.metadata.sql.models.SearchTitle
import exh.recs.batch.RecommendationSearchHelper
import exh.search.Namespace
import exh.search.QueryComponent
import exh.search.SearchEngine
import exh.search.Text
import exh.source.EH_SOURCE_ID
import exh.source.ExhPreferences
import exh.source.MANGADEX_IDS
import exh.source.MERGED_SOURCE_ID
import exh.source.isEhBasedManga
import exh.source.isMetadataSource
import exh.source.mangaDexSourceIds
import exh.source.nHentaiSourceIds
import exh.util.cancellable
import exh.util.isLewd
import exh.util.nullIfBlank
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import mihon.core.common.utils.mutate
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.util.lang.compareToWithCollator
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.interactor.GetCategoryLibrarySettings
import tachiyomi.domain.category.interactor.SetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.category.model.Category.Companion.UNCATEGORIZED_ID
import tachiyomi.domain.category.model.CategoryLibrarySettings
import tachiyomi.domain.category.model.LibraryFilterSettings
import tachiyomi.domain.chapter.interactor.GetBookmarkedChaptersByMangaId
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.interactor.GetMergedChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.service.deduplicateByScanlatorPriority
import tachiyomi.domain.journal.model.ActionOrigin
import tachiyomi.domain.journal.model.CategoryAssignment
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryGroup
import tachiyomi.domain.library.model.LibraryGrouping
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.domain.library.model.sort
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetIdsOfFavoriteMangaWithMetadata
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetMangaRating
import tachiyomi.domain.manga.interactor.GetMangaTags
import tachiyomi.domain.manga.interactor.GetMergedMangaById
import tachiyomi.domain.manga.interactor.GetScanlatorPriorities
import tachiyomi.domain.manga.interactor.GetSearchTags
import tachiyomi.domain.manga.interactor.GetSearchTitles
import tachiyomi.domain.manga.interactor.SetCustomMangaInfo
import tachiyomi.domain.manga.model.CustomMangaInfo
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.domain.manga.model.applyFilter
import tachiyomi.domain.source.model.StubSource
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.domain.track.interactor.GetTracksPerManga
import tachiyomi.domain.track.model.Track
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.source.local.LocalSource
import tachiyomi.source.local.isLocal
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.random.Random
import tachiyomi.domain.source.model.Source as DomainSource

class LibraryScreenModel(
    private val getLibraryManga: GetLibraryManga = Injekt.get(),
    private val getCategories: GetCategories = Injekt.get(),
    private val getTracksPerManga: GetTracksPerManga = Injekt.get(),
    private val getChaptersByMangaId: GetChaptersByMangaId = Injekt.get(),
    private val getBookmarkedChaptersByMangaId: GetBookmarkedChaptersByMangaId = Injekt.get(),
    private val setReadStatus: SetReadStatus = Injekt.get(),
    private val updateManga: UpdateManga = Injekt.get(),
    private val setMangaCategories: SetMangaCategories = Injekt.get(),
    private val preferences: BasePreferences = Injekt.get(),
    private val libraryPreferences: LibraryPreferences = Injekt.get(),
    private val coverCache: CoverCache = Injekt.get(),
    private val sourceManager: SourceManager = Injekt.get(),
    private val downloadManager: DownloadManager = Injekt.get(),
    private val downloadCache: DownloadCache = Injekt.get(),
    private val trackerManager: TrackerManager = Injekt.get(),
    // SY -->
    private val exhPreferences: ExhPreferences = Injekt.get(),
    private val sourcePreferences: SourcePreferences = Injekt.get(),
    private val getMergedMangaById: GetMergedMangaById = Injekt.get(),
    private val getTracks: GetTracks = Injekt.get(),
    private val getIdsOfFavoriteMangaWithMetadata: GetIdsOfFavoriteMangaWithMetadata = Injekt.get(),
    private val getSearchTags: GetSearchTags = Injekt.get(),
    private val getSearchTitles: GetSearchTitles = Injekt.get(),
    private val searchEngine: SearchEngine = Injekt.get(),
    private val setCustomMangaInfo: SetCustomMangaInfo = Injekt.get(),
    private val getMergedChaptersByMangaId: GetMergedChaptersByMangaId = Injekt.get(),
    syncPreferences: SyncPreferences = Injekt.get(),
    // SY <--
    // KMK -->
    private val smartSearchMerge: SmartSearchMerge = Injekt.get(),
    private val getScanlatorPriorities: GetScanlatorPriorities = Injekt.get(),
    // KMK <--
    // MIKO -->
    private val downloadLibraryUnreadChapters: DownloadLibraryUnreadChapters = Injekt.get(),
    private val getMangaRating: GetMangaRating = Injekt.get(),
    private val getMangaTags: GetMangaTags = Injekt.get(),
    private val getCategoryLibrarySettings: GetCategoryLibrarySettings = Injekt.get(),
    private val libraryActions: LibraryActions = Injekt.get(),
    // MIKO <--
) : StateScreenModel<LibraryScreenModel.State>(State()) {

    // SY -->
    val favoritesSync = FavoritesSyncHelper(preferences.context)
    val recommendationSearch = RecommendationSearchHelper(preferences.context)

    private var recommendationSearchJob: Job? = null
    // SY <--

    // KMK -->
    private val groupingEngine by lazy {
        LibraryGroupingEngine(sourceManager, trackerManager, downloadManager, preferences.context)
    }
    // KMK <--

    // MIKO -->
    // Global fallbacks of the per-category display resolution (see [getDisplayMode]).
    private val globalDisplayMode = libraryPreferences.displayMode().asState(screenModelScope)
    private val globalPortraitColumns = libraryPreferences.portraitColumns().asState(screenModelScope)
    private val globalLandscapeColumns = libraryPreferences.landscapeColumns().asState(screenModelScope)

    // Compose-observable mirrors of the two pieces of state the resolution depends on: the screen
    // state itself is a StateFlow, which `derivedStateOf` cannot observe.
    private val specialSettingsState = mutableStateOf<Map<Long, CategoryLibrarySettings>>(emptyMap())
    private val displayedCategoriesState = mutableStateOf<List<Category>>(emptyList())

    // Cached per page so composition doesn't allocate a new derived state on every recomposition.
    private val displayModeStates = mutableMapOf<Int, androidx.compose.runtime.State<LibraryDisplayMode>>()
    private val columnStates = mutableMapOf<Pair<Int, Boolean>, androidx.compose.runtime.State<Int>>()
    // MIKO <--

    init {
        mutableState.update { state ->
            state.copy(activeCategoryIndex = libraryPreferences.lastUsedCategory().get())
        }
        screenModelScope.launchIO {
            combine(
                combine(
                    state.map { it.searchQuery }.distinctUntilChanged().debounce(SEARCH_DEBOUNCE_MILLIS),
                    getCategories.subscribe(),
                    getFavoritesFlow(),
                    ::Triple,
                ),
                combine(getTracksPerManga.subscribe(), getTrackingFiltersFlow(), ::Pair),
                // KMK -->
                combine(
                    state.map { it.includedCategories }.distinctUntilChanged(),
                    state.map { it.excludedCategories }.distinctUntilChanged(),
                    ::Pair,
                ),
                // KMK <--
                getLibraryItemPreferencesFlow(),
                // MIKO -->
                combine(
                    state.map { it.includedTags }.distinctUntilChanged(),
                    state.map { it.excludedTags }.distinctUntilChanged(),
                    getCategoryLibrarySettings.subscribeAll(),
                    ::Triple,
                ),
                // MIKO <--
            ) {
                    (searchQuery, categories, favorites),
                    (tracksMap, trackingFilters),
                    (includedCategories, excludedCategories),
                    itemPreferences,
                    // MIKO -->
                    (includedTags, excludedTags, specialSettings),
                // MIKO <--
                ->
                val filteredFavorites = favorites
                    .applyFilters(
                        tracksMap,
                        trackingFilters,
                        itemPreferences,
                        // KMK -->
                        includedCategories,
                        excludedCategories,
                        // KMK <--
                        // MIKO -->
                        includedTags,
                        excludedTags,
                        // MIKO <--
                    )
                    .let {
                        if (searchQuery == null) {
                            // Don't do anything
                            it
                        } else {
                            // Filter query
                            // SY -->
                            // it.filter { m -> m.matches(searchQuery) }
                            // Filter query
                            filterLibrary(it, searchQuery, trackingFilters)
                            // SY <--
                        }
                    }

                // MIKO -->
                // A "special" category is filtered from the UNFILTERED library with its own bundle
                // (plus the search query), so it is independent of the global filters and of every
                // other category. Only the items that belong to the category are considered.
                val specialFavorites = specialSettings.mapValues { (categoryId, settings) ->
                    favorites
                        .fastFilter { categoryId in it.libraryManga.categories }
                        .applyFilters(
                            tracksMap,
                            trackingFilters,
                            itemPreferences,
                            includedCategories,
                            excludedCategories,
                            includedTags,
                            excludedTags,
                            special = settings.filters,
                        )
                        .let {
                            if (searchQuery == null) it else filterLibrary(it, searchQuery, trackingFilters)
                        }
                }
                // MIKO <--

                LibraryData(
                    isInitialized = true,
                    categories = categories,
                    favorites = filteredFavorites,
                    tracksMap = tracksMap,
                    loggedInTrackerIds = trackingFilters.keys,
                    // MIKO -->
                    specialFavorites = specialFavorites,
                    specialSettings = specialSettings,
                    // MIKO <--
                )
            }
                .distinctUntilChanged()
                .collectLatest { libraryData ->
                    // MIKO -->
                    specialSettingsState.value = libraryData.specialSettings
                    // MIKO <--
                    mutableState.update { state ->
                        state.copy(libraryData = libraryData)
                    }
                }
        }

        screenModelScope.launchIO {
            combine(
                state
                    .dropWhile { !it.libraryData.isInitialized }
                    .map {
                        Triple(
                            it.libraryData,
                            // SY -->
                            it.groupType,
                            // SY <--
                            // KMK -->
                            it.searchQuery.isNullOrBlank() && !it.hasActiveFilters,
                            // KMK <--
                        )
                    }
                    .distinctUntilChanged(),
                // KMK -->
                combine(
                    libraryPreferences.sortingMode().changes(),
                    libraryPreferences.showHiddenCategories().changes(),
                    libraryPreferences.showEmptyCategoriesSearch().changes(),
                    ::Triple,
                ),
                combine(
                    state.map { it.filterCategory }.distinctUntilChanged(),
                    state.map { it.includedCategories }.distinctUntilChanged(),
                    ::Pair,
                ),
                // KMK <--
                // KMK -->
                combine(
                    libraryPreferences.libraryGrouping().changes(),
                    libraryPreferences.libraryGenreGroupMinSize().changes(),
                    // MIKO -->
                    libraryPreferences.libraryTitleSimilarityThreshold().changes(),
                    // MIKO <--
                    ::Triple,
                ),
                // KMK <--
            ) {
                    (data, groupType, noActiveFilterOrSearch),
                    (sort, showHiddenCategories, showEmptyCategoriesSearch),
                    (filterCategory, includedCategories),
                    // KMK -->
                    (grouping, genreGroupMinSize, titleSimilarityThreshold),
                // KMK <--
                ->
                val groupedByCategory = data.favorites
                    .applyGrouping(
                        data.categories,
                        // KMK -->
                        if (filterCategory && includedCategories.isNotEmpty()) {
                            LibraryGroup.UNGROUPED
                        } else {
                            groupType
                        },
                        showHiddenCategories,
                        // KMK <--
                        // MIKO -->
                        data.specialFavorites,
                        // MIKO <--
                    )
                    .applySort(
                        data.favoritesById,
                        data.tracksMap,
                        data.loggedInTrackerIds,
                        // SY -->
                        sort.takeIf { groupType != LibraryGroup.BY_DEFAULT },
                        // SY <--
                        // MIKO -->
                        data.specialSettings,
                        // MIKO <--
                    )
                    // KMK -->
                    .filter {
                        // Hide empty categories unless the setting is enabled or there are no active filters/search
                        showEmptyCategoriesSearch || noActiveFilterOrSearch || it.value.isNotEmpty()
                    }
                    .let {
                        // Fall back to default category if no categories are present
                        it.ifEmpty {
                            mapOf(
                                Category(
                                    0,
                                    preferences.context.stringResource(MR.strings.default_category),
                                    0,
                                    0,
                                    false,
                                ) to emptyList(),
                            )
                        }
                    }
                // KMK <--
                // KMK -->
                val categoriesById = data.categories.associateBy { it.id }
                val sectionsByCategory = groupedByCategory.mapValues { (category, ids) ->
                    val items = ids.mapNotNull { data.favoritesById[it] }
                    // MIKO --> a special category groups with its own layers / genre minimum
                    groupingEngine.compute(
                        items,
                        CategoryLibrarySettingsResolver
                            .groupingFor(category.id, data.specialSettings, grouping)
                            .layers,
                        data.tracksMap,
                        categoriesById,
                        CategoryLibrarySettingsResolver
                            .genreGroupMinSizeFor(category.id, data.specialSettings, genreGroupMinSize),
                        CategoryLibrarySettingsResolver
                            .titleSimilarityThresholdFor(category.id, data.specialSettings, titleSimilarityThreshold),
                    )
                    // MIKO <--
                }
                groupedByCategory to sectionsByCategory
                // KMK <--
            }
                .collectLatest { (grouped, sections) ->
                    // MIKO -->
                    displayedCategoriesState.value = grouped.keys.toList()
                    // MIKO <--
                    mutableState.update { state ->
                        state.copy(
                            isLoading = false,
                            groupedFavorites = grouped,
                            // KMK -->
                            sectionsByCategory = sections,
                            // KMK <--
                        )
                    }
                }
        }

        combine(
            libraryPreferences.categoryTabs().changes(),
            libraryPreferences.categoryNumberOfItems().changes(),
            libraryPreferences.showContinueReadingButton().changes(),
            // MIKO -->
            libraryPreferences.categoryDropdown().changes(),
            state.map { s -> s.libraryData.categories.count { !it.isSystemCategory } }.distinctUntilChanged(),
            // MIKO <--
        ) { a, b, c, d, /* MIKO --> */ categoryCount /* MIKO <-- */ ->
            // MIKO --> R4.5: counts on by default with more than five categories (never-set preference only)
            val showCount = LibrarySheetRules.effectiveShowItemCount(
                isSet = libraryPreferences.categoryNumberOfItems().isSet(),
                stored = b,
                categoryCount = categoryCount,
            )
            // MIKO <--
            arrayOf(a, /* MIKO --> */ showCount /* MIKO <-- */, c, d)
        }
            .onEach { (showCategoryTabs, showMangaCount, showMangaContinueButton, showCategoryDropdown) ->
                mutableState.update { state ->
                    state.copy(
                        showCategoryTabs = showCategoryTabs,
                        showMangaCount = showMangaCount,
                        showMangaContinueButton = showMangaContinueButton,
                        // MIKO -->
                        showCategoryDropdown = showCategoryDropdown,
                        // MIKO <--
                    )
                }
            }
            .launchIn(screenModelScope)

        combine(
            getLibraryItemPreferencesFlow(),
            getTrackingFiltersFlow(),
            // MIKO -->
            state.map { it.activeCategory?.id }.distinctUntilChanged(),
            getCategoryLibrarySettings.subscribeAll(),
            // MIKO <--
        ) { prefs, trackFilters, activeCategoryId, specialSettings ->
            // MIKO --> the global answer, which used to be the whole lambda body
            val globalActive = listOf(
                prefs.filterDownloaded,
                prefs.filterUnread,
                prefs.filterStarted,
                prefs.filterBookmarked,
                prefs.filterCompleted,
                prefs.filterIntervalCustom,
                // SY -->
                prefs.filterLewd,
                // SY <--
                // MIKO -->
                prefs.filterRated,
                // MIKO <--
                *trackFilters.values.toTypedArray(),
            )
                .fastAny { it != TriState.DISABLED } ||
                // KMK -->
                prefs.filterCategories ||
                // KMK <--
                prefs.filterTags
            // The shown category can hide entries with its own bundle even when nothing is global.
            CategoryLibrarySettingsResolver.hasActiveFilters(activeCategoryId, specialSettings, globalActive)
            // MIKO <--
        }
            .distinctUntilChanged()
            .onEach {
                mutableState.update { state ->
                    state.copy(hasActiveFilters = it)
                }
            }
            .launchIn(screenModelScope)

        // SY -->
        combine(
            exhPreferences.isHentaiEnabled().changes(),
            sourcePreferences.disabledSources().changes(),
            exhPreferences.enableExhentai().changes(),
        ) { isHentaiEnabled, disabledSources, enableExhentai ->
            isHentaiEnabled && (EH_SOURCE_ID.toString() !in disabledSources || enableExhentai)
        }
            .distinctUntilChanged()
            .onEach {
                mutableState.update { state ->
                    state.copy(showSyncExh = it)
                }
            }
            .launchIn(screenModelScope)

        // KMK -->
        libraryPreferences.libraryUngrouped().changes()
            .onEach { ungrouped ->
                mutableState.update { state ->
                    state.copy(groupType = if (ungrouped) LibraryGroup.UNGROUPED else LibraryGroup.BY_DEFAULT)
                }
            }
            .launchIn(screenModelScope)

        libraryPreferences.collapsedLibraryGroups().changes()
            .onEach {
                mutableState.update { state -> state.copy(collapsedGroups = it) }
            }
            .launchIn(screenModelScope)
        // KMK <--
        syncPreferences.syncService()
            .changes()
            .distinctUntilChanged()
            .onEach { syncService ->
                mutableState.update { it.copy(isSyncEnabled = syncService != 0) }
            }
            .launchIn(screenModelScope)
        // SY <--

        // KMK -->
        combine(
            libraryPreferences.filterCategories().changes(),
            libraryPreferences.filterCategoriesInclude().changes(),
            libraryPreferences.filterCategoriesExclude().changes(),
        ) { filter, included, excluded ->
            Triple(
                filter,
                included.mapNotNull(String::toLongOrNull).toImmutableSet(),
                excluded.mapNotNull(String::toLongOrNull).toImmutableSet(),
            )
        }
            .distinctUntilChanged()
            .onEach { (filter, included, excluded) ->
                mutableState.update { state ->
                    state.copy(
                        filterCategory = filter,
                        includedCategories = included,
                        excludedCategories = excluded,
                    )
                }
            }
            .launchIn(screenModelScope)

        screenModelScope.launchIO {
            if (mangaDexDmcaUuids.isEmpty()) {
                mangaDexDmcaUuids = loadMangaDexDmcaUuids(context = Injekt.get<Application>())
            }
        }
        // KMK <--

        // MIKO -->
        combine(
            libraryPreferences.filterTags().changes(),
            libraryPreferences.filterTagsInclude().changes(),
            libraryPreferences.filterTagsExclude().changes(),
        ) { filter, included, excluded ->
            Triple(
                filter,
                included.map(::normalizeLibraryTag).toImmutableSet(),
                excluded.map(::normalizeLibraryTag).toImmutableSet(),
            )
        }
            .distinctUntilChanged()
            .onEach { (filter, included, excluded) ->
                mutableState.update { state ->
                    state.copy(
                        filterTags = filter,
                        includedTags = included,
                        excludedTags = excluded,
                    )
                }
            }
            .launchIn(screenModelScope)
        // MIKO <--
    }

    private suspend fun List<LibraryItem>.applyFilters(
        trackMap: Map<Long, List<Track>>,
        trackingFilter: Map<Long, TriState>,
        preferences: ItemPreferences,
        // KMK -->
        includedCategories: ImmutableSet<Long>,
        excludedCategories: ImmutableSet<Long>,
        // KMK <--
        // MIKO -->
        includedTags: ImmutableSet<String>,
        excludedTags: ImmutableSet<String>,
        /**
         * Filters of a "special" category: when set they replace every global tri-state, the
         * tracker filters and the local-tag filter. The KMK category filter stays global on
         * purpose (it is a cross-category filter).
         */
        special: LibraryFilterSettings? = null,
        // MIKO <--
    ): List<LibraryItem> {
        val downloadedOnly = preferences.globalFilterDownloaded
        val skipOutsideReleasePeriod = preferences.skipOutsideReleasePeriod
        // MIKO --> `special?.x ?: preferences.filterX` everywhere below
        val filterDownloaded = if (downloadedOnly) {
            TriState.ENABLED_IS
        } else {
            special?.downloaded ?: preferences.filterDownloaded
        }
        val filterUnread = special?.unread ?: preferences.filterUnread
        val filterStarted = special?.started ?: preferences.filterStarted
        val filterBookmarked = special?.bookmarked ?: preferences.filterBookmarked
        val filterCompleted = special?.completed ?: preferences.filterCompleted
        val filterIntervalCustom = special?.intervalCustom ?: preferences.filterIntervalCustom
        // MIKO <--
        val filterCategories = preferences.filterCategories

        // MIKO --> same logged-in trackers, but the tri-states come from the bundle
        val effectiveTrackingFilter = if (special == null) {
            trackingFilter
        } else {
            trackingFilter.keys.associateWith { special.tracking(it) }
        }
        // MIKO <--

        val isNotLoggedInAnyTrack = effectiveTrackingFilter.isEmpty()

        val excludedTracks = effectiveTrackingFilter.mapNotNull {
            if (it.value == TriState.ENABLED_NOT) it.key else null
        }
        val includedTracks = effectiveTrackingFilter.mapNotNull {
            if (it.value == TriState.ENABLED_IS) it.key else null
        }
        val trackFiltersIsIgnored = includedTracks.isEmpty() && excludedTracks.isEmpty()

        // SY -->
        val filterLewd = /* MIKO --> */ special?.lewd ?: /* MIKO <-- */ preferences.filterLewd
        // SY <--

        // MIKO -->
        val filterRated = special?.rated ?: preferences.filterRated
        val filterTags = special?.tags ?: preferences.filterTags
        val effectiveIncludedTags: Collection<String> = special?.includedTags ?: includedTags
        val effectiveExcludedTags: Collection<String> = special?.excludedTags ?: excludedTags
        // MIKO <--

        val filterFnDownloaded: suspend (LibraryItem) -> Boolean = {
            applyFilter(filterDownloaded) {
                it.libraryManga.manga.isLocal() ||
                    it.downloadCount > 0 ||
                    // KMK -->
                    if (it.libraryManga.manga.source == MERGED_SOURCE_ID) {
                        // FIXME: Calling await in filter could lead to N+1 performance issues.
                        //  Should include all the merged references in library query instead.
                        getMergedMangaById.await(it.libraryManga.manga.id)
                            .sumOf { manga -> downloadManager.getDownloadCount(manga) } > 0
                    } else {
                        // KMK <--
                        downloadManager.getDownloadCount(it.libraryManga.manga) > 0
                    }
            }
        }

        val filterFnUnread: (LibraryItem) -> Boolean = {
            applyFilter(filterUnread) { it.libraryManga.unreadCount > 0 }
        }

        val filterFnStarted: (LibraryItem) -> Boolean = {
            applyFilter(filterStarted) { it.libraryManga.hasStarted }
        }

        val filterFnBookmarked: (LibraryItem) -> Boolean = {
            applyFilter(filterBookmarked) { it.libraryManga.hasBookmarks }
        }

        val filterFnCompleted: (LibraryItem) -> Boolean = {
            applyFilter(filterCompleted) { it.libraryManga.manga.status.toInt() == SManga.COMPLETED }
        }

        val filterFnIntervalCustom: (LibraryItem) -> Boolean = {
            if (skipOutsideReleasePeriod) {
                applyFilter(filterIntervalCustom) { it.libraryManga.manga.fetchInterval < 0 }
            } else {
                true
            }
        }

        // SY -->
        val filterFnLewd: (LibraryItem) -> Boolean = {
            applyFilter(filterLewd) { it.libraryManga.manga.isLewd() }
        }
        // SY <--

        val filterFnTracking: (LibraryItem) -> Boolean = tracking@{ item ->
            if (isNotLoggedInAnyTrack || trackFiltersIsIgnored) return@tracking true

            // KMK -->
            val mangaTracks = trackMap[item.id].orEmpty()

            val isExcluded = excludedTracks.isNotEmpty() && mangaTracks.fastAny { it.trackerId in excludedTracks }
            val isIncluded = includedTracks.isEmpty() || mangaTracks.fastAny { it.trackerId in includedTracks }
            // KMK <--

            !isExcluded && isIncluded
        }

        // KMK -->
        val filterFnCategories: (LibraryItem) -> Boolean = categories@{ item ->
            if (!filterCategories) return@categories true

            val mangaCategories = item.libraryManga.categories.fastFilterNot { it == 0L }.toSet()

            // Early return
            if (mangaCategories.isEmpty()) {
                return@categories includedCategories.isEmpty()
            }

            val isExcluded = excludedCategories.any { it in mangaCategories }
            val isIncluded = includedCategories.isEmpty() || includedCategories.all { it in mangaCategories }

            !isExcluded && isIncluded
        }
        // KMK <--

        // MIKO -->
        val filterFnRating: (LibraryItem) -> Boolean = {
            applyFilter(filterRated) { it.localRating != null }
        }

        val filterFnTags: (LibraryItem) -> Boolean = tags@{ item ->
            if (!filterTags) return@tags true

            matchesTagFilter(item.localTags, effectiveIncludedTags, effectiveExcludedTags)
        }
        // MIKO <--

        return fastFilter {
            filterFnDownloaded(it) &&
                filterFnUnread(it) &&
                filterFnStarted(it) &&
                filterFnBookmarked(it) &&
                filterFnCompleted(it) &&
                filterFnIntervalCustom(it) &&
                filterFnTracking(it) &&
                // SY -->
                filterFnLewd(it) &&
                // SY <--
                // KMK -->
                filterFnCategories(it) &&
                // KMK <--
                // MIKO -->
                filterFnRating(it) &&
                filterFnTags(it)
            // MIKO <--
        }
    }

    private fun List<LibraryItem>.applyGrouping(
        categories: List<Category>,
        // KMK -->
        groupType: Int,
        showHiddenCategories: Boolean,
        // KMK <--
        // MIKO -->
        /** Already filtered with their own bundle; they replace whatever the receiver has. */
        specialFavorites: Map</* Category */ Long, List<LibraryItem>> = emptyMap(),
        // MIKO <--
    ): Map<Category, List</* LibraryItem */ Long>> {
        // KMK -->
        // Tabs are always real categories (BY_DEFAULT, also the fallback for any stray legacy
        // value) or the single "ungrouped" pseudo-category. Grouping by source/status/tracking
        // is handled within a category page by LibraryGroupingEngine, not by producing more tabs.
        when (groupType) {
            LibraryGroup.UNGROUPED -> {
                return mapOf(
                    Category(
                        0,
                        preferences.context.stringResource(SYMR.strings.ungrouped),
                        0,
                        0,
                        false,
                    ) to
                        map { it.id },
                )
            }

            else -> {
                var showSystemCategory = false
                val groupCache = mutableMapOf</* Category.id */ Long, MutableList</* LibraryItem */ Long>>()
                forEach { item ->
                    item.libraryManga.categories.forEach { categoryId ->
                        if (categoryId == UNCATEGORIZED_ID) {
                            showSystemCategory = true
                        }
                        groupCache.getOrPut(categoryId) { mutableListOf() }.add(item.id)
                    }
                }
                // MIKO --> a special category shows its own, independently filtered list
                specialFavorites.forEach { (categoryId, items) ->
                    groupCache[categoryId] = items.fastMap { it.id }.toMutableList()
                }
                // MIKO <--
                return categories.fastFilter {
                    (showSystemCategory || !it.isSystemCategory) &&
                        (showHiddenCategories || !it.hidden)
                }
                    .associateWith {
                        groupCache[it.id]?.toList()
                            ?.distinct()
                            .orEmpty()
                    }
            }
        }
        // KMK <--
    }

    private fun Map<Category, List</* LibraryItem */ Long>>.applySort(
        favoritesById: Map<Long, LibraryItem>,
        trackMap: Map<Long, List<Track>>,
        loggedInTrackerIds: Set<Long>,
        // SY -->
        groupSort: LibrarySort? = null,
        // SY <--
        // MIKO -->
        specialSettings: Map</* Category */ Long, CategoryLibrarySettings> = emptyMap(),
        // MIKO <--
    ): Map<Category, List</* LibraryItem */ Long>> {
        // SY -->
        val listOfTags by lazy {
            libraryPreferences.sortTagsForLibrary().get()
                .asSequence()
                .mapNotNull {
                    val list = it.split("|")
                    (list.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null) to
                        (list.getOrNull(1) ?: return@mapNotNull null)
                }
                .sortedBy { it.first }
                .map { it.second }
                .toList()
        }
        // SY <--

        val sortAlphabetically: (LibraryItem, LibraryItem) -> Int = { manga1, manga2 ->
            val title1 = manga1.libraryManga.manga.title.lowercase()
            val title2 = manga2.libraryManga.manga.title.lowercase()
            title1.compareToWithCollator(title2)
        }

        val defaultTrackerScoreSortValue = -1.0
        val trackerScores by lazy {
            val trackerMap = trackerManager.getAll(loggedInTrackerIds).associateBy { e -> e.id }
            trackMap.mapValues { entry ->
                when {
                    entry.value.isEmpty() -> null
                    else ->
                        entry.value
                            .mapNotNull { trackerMap[it.trackerId]?.get10PointScore(it) }
                            .average()
                }
            }
        }

        fun LibrarySort.comparator(): Comparator<LibraryItem> = Comparator { manga1, manga2 ->
            // SY -->
            val sort = groupSort ?: this
            // SY <--
            when (sort.type) {
                LibrarySort.Type.Alphabetical -> {
                    sortAlphabetically(manga1, manga2)
                }
                LibrarySort.Type.LastRead -> {
                    manga1.libraryManga.lastRead.compareTo(manga2.libraryManga.lastRead)
                }
                LibrarySort.Type.LastUpdate -> {
                    manga1.libraryManga.manga.lastUpdate.compareTo(manga2.libraryManga.manga.lastUpdate)
                }
                LibrarySort.Type.UnreadCount -> when {
                    // Ensure unread content comes first
                    manga1.libraryManga.unreadCount == manga2.libraryManga.unreadCount -> 0
                    manga1.libraryManga.unreadCount == 0L -> if (sort.isAscending) 1 else -1
                    manga2.libraryManga.unreadCount == 0L -> if (sort.isAscending) -1 else 1
                    else -> manga1.libraryManga.unreadCount.compareTo(manga2.libraryManga.unreadCount)
                }
                LibrarySort.Type.TotalChapters -> {
                    manga1.libraryManga.totalChapters.compareTo(manga2.libraryManga.totalChapters)
                }
                LibrarySort.Type.LatestChapter -> {
                    manga1.libraryManga.latestUpload.compareTo(manga2.libraryManga.latestUpload)
                }
                LibrarySort.Type.ChapterFetchDate -> {
                    manga1.libraryManga.chapterFetchedAt.compareTo(manga2.libraryManga.chapterFetchedAt)
                }
                LibrarySort.Type.DateAdded -> {
                    manga1.libraryManga.manga.dateAdded.compareTo(manga2.libraryManga.manga.dateAdded)
                }
                LibrarySort.Type.TrackerMean -> {
                    val item1Score = trackerScores[manga1.id] ?: defaultTrackerScoreSortValue
                    val item2Score = trackerScores[manga2.id] ?: defaultTrackerScoreSortValue
                    item1Score.compareTo(item2Score)
                }
                LibrarySort.Type.Random -> {
                    error("Why Are We Still Here? Just To Suffer?")
                }
                // SY -->
                LibrarySort.Type.TagList -> {
                    val manga1IndexOfTag = listOfTags.indexOfFirst {
                        manga1.libraryManga.manga.genre?.contains(it) ?: false
                    }
                    val manga2IndexOfTag = listOfTags.indexOfFirst {
                        manga2.libraryManga.manga.genre?.contains(it) ?: false
                    }
                    manga1IndexOfTag.compareTo(manga2IndexOfTag)
                }
                // SY <--
                // MIKO -->
                LibrarySort.Type.Rating -> {
                    // Unrated entries stay at the bottom in both directions (same trick as UnreadCount).
                    val rating1 = manga1.localRating
                    val rating2 = manga2.localRating
                    when {
                        rating1 == rating2 -> 0
                        rating1 == null -> if (sort.isAscending) 1 else -1
                        rating2 == null -> if (sort.isAscending) -1 else 1
                        else -> rating1.compareTo(rating2)
                    }
                }
                // MIKO <--
            }
        }

        return mapValues { (key, value) ->
            // SY -->
            // MIKO --> `key.sort` (Category.flags) unless the category keeps its own bundle
            val sort = groupSort ?: CategoryLibrarySettingsResolver.sortFor(key, specialSettings)
            // MIKO <--
            if (sort.type == LibrarySort.Type.Random) {
                // SY <--
                return@mapValues value.shuffled(Random(libraryPreferences.randomSortSeed().get()))
            }

            val manga = value.mapNotNull { favoritesById[it] }

            // SY -->
            val comparator = sort.comparator()
                // SY <--
                .let { if (/* SY --> */ sort.isAscending /* SY <-- */) it else it.reversed() }
                .thenComparator(sortAlphabetically)

            manga.sortedWith(comparator).map { it.id }
        }
    }

    private fun getLibraryItemPreferencesFlow(): Flow<ItemPreferences> {
        return combine(
            libraryPreferences.downloadBadge().changes(),
            libraryPreferences.unreadBadge().changes(),
            libraryPreferences.localBadge().changes(),
            libraryPreferences.languageBadge().changes(),
            libraryPreferences.autoUpdateMangaRestrictions().changes(),

            preferences.downloadedOnly().changes(),
            libraryPreferences.filterDownloaded().changes(),
            libraryPreferences.filterUnread().changes(),
            libraryPreferences.filterStarted().changes(),
            libraryPreferences.filterBookmarked().changes(),
            libraryPreferences.filterCompleted().changes(),
            libraryPreferences.filterIntervalCustom().changes(),
            // SY -->
            libraryPreferences.filterLewd().changes(),
            // SY <--
            // KMK -->
            libraryPreferences.sourceBadge().changes(),
            libraryPreferences.useLangIcon().changes(),
            libraryPreferences.filterCategories().changes(),
            // KMK <--
            // MIKO -->
            libraryPreferences.sourceKindBadge().changes(),
            libraryPreferences.filterRated().changes(),
            libraryPreferences.filterTags().changes(),
            // MIKO <--
        ) {
            ItemPreferences(
                downloadBadge = it[0] as Boolean,
                unreadBadge = it[1] as Boolean,
                localBadge = it[2] as Boolean,
                languageBadge = it[3] as Boolean,
                skipOutsideReleasePeriod = LibraryPreferences.MANGA_OUTSIDE_RELEASE_PERIOD in (it[4] as Set<*>),
                globalFilterDownloaded = it[5] as Boolean,
                filterDownloaded = it[6] as TriState,
                filterUnread = it[7] as TriState,
                filterStarted = it[8] as TriState,
                filterBookmarked = it[9] as TriState,
                filterCompleted = it[10] as TriState,
                filterIntervalCustom = it[11] as TriState,
                // SY -->
                filterLewd = it[12] as TriState,
                // SY <--
                // KMK -->
                sourceBadge = it[13] as Boolean,
                useLangIcon = it[14] as Boolean,
                filterCategories = it[15] as Boolean,
                // KMK <--
                // MIKO -->
                sourceKindBadge = it[16] as Boolean,
                filterRated = it[17] as TriState,
                filterTags = it[18] as Boolean,
                // MIKO <--
            )
        }
    }

    private fun getFavoritesFlow(): Flow<List<LibraryItem>> {
        return combine(
            getLibraryManga.subscribe(),
            getLibraryItemPreferencesFlow(),
            downloadCache.changes,
            // MIKO -->
            getMangaRating.subscribeAll(),
            combine(getMangaTags.subscribeAll(), getLoadedSourceIdsFlow(), ::Pair),
            // MIKO <--
        ) { libraryManga, preferences, _, ratings, (allTags, loadedSourceIds) ->
            // MIKO -->
            // `sourceKindOf` hits Injekt, so resolve each source id only once per emission.
            val kindCache = mutableMapOf<Long, SourceKind>()
            // Local tags arrive as one flat list for the whole library; index them once.
            val tagsByMangaId = allTags.groupBy { it.mangaId }
            // MIKO <--
            libraryManga.map { manga ->
                // Display mode based on user preference: take it from global library setting or category
                // KMK -->
                val source = sourceManager.getOrStub(manga.manga.source)
                // KMK <--
                LibraryItem(
                    libraryManga = manga,
                    downloadCount = if (preferences.downloadBadge) {
                        // SY -->
                        if (manga.manga.source == MERGED_SOURCE_ID) {
                            // FIXME: N+1 performance issues.
                            //  Should include all the merged references in library query instead.
                            getMergedMangaById.await(manga.manga.id)
                                .sumOf { downloadManager.getDownloadCount(it) }.toLong()
                        } else {
                            // SY <--
                            downloadManager.getDownloadCount(manga.manga).toLong()
                        }
                    } else {
                        0
                    },
                    unreadCount = if (preferences.unreadBadge) {
                        manga.unreadCount
                    } else {
                        0
                    },
                    isLocal = if (preferences.localBadge) {
                        manga.manga.isLocal()
                    } else {
                        false
                    },
                    sourceLanguage = if (preferences.languageBadge) {
                        sourceManager.getOrStub(manga.manga.source).lang
                    } else {
                        ""
                    },
                    // KMK -->
                    useLangIcon = preferences.useLangIcon,
                    source = if (preferences.sourceBadge) {
                        DomainSource(
                            source.id,
                            source.lang,
                            source.name,
                            supportsLatest = false,
                            // MIKO -->
                            isStub = source is StubSource && loadedSourceIds != null,
                            // MIKO <--
                        )
                    } else {
                        null
                    },
                    // KMK <--
                    // MIKO -->
                    // No badge until sources are loaded: every source would look "not installed".
                    sourceKind = if (preferences.sourceKindBadge && loadedSourceIds != null) {
                        kindCache.getOrPut(manga.manga.source) { sourceKindOf(manga.manga.source) }
                    } else {
                        null
                    },
                    localRating = ratings[manga.id],
                    localTags = tagsByMangaId[manga.id].orEmpty().map { it.displayName },
                    // MIKO <--
                )
            }
        }
    }

    // MIKO -->
    /**
     * Ids of the loaded sources, or null until [SourceManager] is initialized. Only emits when the
     * set changes, so refreshing extension statuses doesn't rebuild the library.
     */
    private fun getLoadedSourceIdsFlow(): Flow<Set<Long>?> {
        return combine(sourceManager.isInitialized, sourceManager.sources) { isInitialized, sources ->
            if (isInitialized) sources.map { it.id }.toSet() else null
        }
            .distinctUntilChanged()
    }
    // MIKO <--

    /**
     * Flow of tracking filter preferences
     *
     * @return map of track id with the filter value
     */
    private fun getTrackingFiltersFlow(): Flow<Map<Long, TriState>> {
        return trackerManager.loggedInTrackersFlow().flatMapLatest { loggedInTrackers ->
            if (loggedInTrackers.isEmpty()) {
                flowOf(emptyMap())
            } else {
                val filterFlows = loggedInTrackers.map { tracker ->
                    libraryPreferences.filterTracking(tracker.id.toInt()).changes().map { tracker.id to it }
                }
                combine(filterFlows) { it.toMap() }
            }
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

    suspend fun getNextUnreadChapter(manga: Manga): Chapter? {
        // SY -->
        val mergedManga = getMergedMangaById.await(manga.id).associateBy { it.id }
        return if (manga.id == MERGED_SOURCE_ID) {
            getMergedChaptersByMangaId.await(manga.id, applyFilter = true)
        } else {
            getChaptersByMangaId.await(manga.id, applyFilter = true)
        }
            // KMK --> Resume from the deduplicated list the user actually sees, so scanlator-priority
            // mode doesn't jump into a hidden duplicate of an already-read chapter.
            .let {
                if (manga.scanlatorPriorityMode) {
                    it.deduplicateByScanlatorPriority(getScanlatorPriorities.await(manga.id))
                } else {
                    it
                }
            }
            // KMK <--
            .getNextUnread(manga, downloadManager, mergedManga)
        // SY <--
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
     * Queues the amount specified of unread chapters from the list of selected manga
     */
    fun performDownloadAction(action: DownloadAction) {
        when (action) {
            DownloadAction.NEXT_1_CHAPTER -> downloadNextChapters(1)
            DownloadAction.NEXT_5_CHAPTERS -> downloadNextChapters(5)
            DownloadAction.NEXT_10_CHAPTERS -> downloadNextChapters(10)
            DownloadAction.NEXT_25_CHAPTERS -> downloadNextChapters(25)
            DownloadAction.UNREAD_CHAPTERS -> downloadNextChapters(null)
            DownloadAction.BOOKMARKED_CHAPTERS -> downloadBookmarkedChapters()
        }
        clearSelection()
    }

    private fun downloadNextChapters(amount: Int?) {
        val mangas = state.value.selectedManga
        screenModelScope.launchNonCancellable {
            // MIKO --> extracted to DownloadLibraryUnreadChapters, shared with the queue screen action
            mangas.forEach { manga ->
                downloadLibraryUnreadChapters.awaitForManga(manga, amount)
            }
            // MIKO <--
        }
    }

    private fun downloadBookmarkedChapters() {
        val mangas = state.value.selectedManga
        screenModelScope.launchNonCancellable {
            mangas.forEach { manga ->
                // SY -->
                if (manga.source == MERGED_SOURCE_ID) {
                    val mergedMangas = getMergedMangaById.await(manga.id)
                        .associateBy { it.id }
                    getBookmarkedChaptersByMangaId.await(manga.id)
                        .groupBy { it.mangaId }
                        .forEach ab@{ (mangaId, chapters) ->
                            val mergedManga = mergedMangas[mangaId] ?: return@ab
                            val downloadChapters = chapters.fastFilterNot { chapter ->
                                downloadManager.queueState.value.fastAny { chapter.id == it.chapter.id } ||
                                    downloadManager.isChapterDownloaded(
                                        chapter.name,
                                        chapter.scanlator,
                                        chapter.url,
                                        mergedManga.ogTitle,
                                        mergedManga.source,
                                    )
                            }

                            downloadManager.downloadChapters(mergedManga, downloadChapters)
                        }

                    return@forEach
                }
                // SY <--

                val chapters = getBookmarkedChaptersByMangaId.await(manga.id)
                    .fastFilterNot { chapter ->
                        downloadManager.getQueuedDownloadOrNull(chapter.id) != null ||
                            downloadManager.isChapterDownloaded(
                                chapter.name,
                                chapter.scanlator,
                                chapter.url,
                                // SY -->
                                manga.ogTitle,
                                // SY <--
                                manga.source,
                            )
                    }
                downloadManager.downloadChapters(manga, chapters)
            }
        }
    }

    // SY -->
    fun cleanTitles() {
        val regex1 = "\\[.*?]".toRegex()
        val regex2 = "\\(.*?\\)".toRegex()
        val regex3 = "\\{.*?\\}".toRegex()
        val regex4 = ".*\\|".toRegex()
        state.value.selectedManga.fastFilter {
            it.isEhBasedManga() ||
                it.source in nHentaiSourceIds
        }.fastForEach { manga ->
            val editedTitle = manga.title
                .replace(regex1, "").trim()
                .replace(regex2, "").trim()
                .replace(regex3, "").trim()
                .let {
                    if (it.contains("|")) {
                        it.replace(regex4, "").trim()
                    } else {
                        it
                    }
                }
            if (manga.title == editedTitle) return@fastForEach
            val mangaInfo = CustomMangaInfo(
                id = manga.id,
                title = editedTitle.nullIfBlank(),
                author = manga.author.takeUnless { it == manga.ogAuthor },
                artist = manga.artist.takeUnless { it == manga.ogArtist },
                thumbnailUrl = manga.thumbnailUrl.takeUnless { it == manga.ogThumbnailUrl },
                description = manga.description.takeUnless { it == manga.ogDescription },
                genre = manga.genre.takeUnless { it == manga.ogGenre },
                status = manga.status.takeUnless { it == manga.ogStatus },
            )

            setCustomMangaInfo.set(mangaInfo)
        }
        clearSelection()
    }

    @OptIn(DelicateCoroutinesApi::class)
    fun syncMangaToDex() {
        launchIO {
            MdUtil.getEnabledMangaDex(sourcePreferences, sourceManager)?.let { mdex ->
                state.value.selectedManga.fastFilter { it.source in mangaDexSourceIds }.fastForEach { manga ->
                    mdex.updateFollowStatus(MdUtil.getMangaId(manga.url), FollowStatus.READING)
                }
            }
            clearSelection()
        }
    }

    fun resetInfo() {
        state.value.selection.forEach { id ->
            val mangaInfo = CustomMangaInfo(
                id = id,
                title = null,
                author = null,
                artist = null,
                thumbnailUrl = null,
                description = null,
                genre = null,
                status = null,
            )

            setCustomMangaInfo.set(mangaInfo)
        }
        clearSelection()
    }
    // SY <--

    // KMK -->
    /**
     * Update Selected Mangas
     */
    fun updateSelectedManga(): Boolean {
        val mangaIds = state.value.selection.toList()
        return LibraryUpdateJob.startNow(
            context = preferences.context,
            mangaIds = mangaIds,
            target = LibraryUpdateJob.Target.CHAPTERS,
        )
    }
    // KMK <--

    /**
     * Marks mangas' chapters read status.
     */
    fun markReadSelection(read: Boolean) {
        val selection = state.value.selectedManga
        screenModelScope.launchNonCancellable {
            selection.forEach { manga ->
                setReadStatus.await(
                    manga = manga,
                    read = read,
                )
            }
        }
        clearSelection()
    }

    /**
     * Remove the selected manga.
     *
     * @param mangas the list of manga to delete.
     * @param deleteFromLibrary whether to delete manga from library.
     * @param deleteChapters whether to delete downloaded chapters.
     */
    fun removeMangas(mangas: List<Manga>, deleteFromLibrary: Boolean, deleteChapters: Boolean) {
        screenModelScope.launchNonCancellable {
            if (deleteFromLibrary) {
                val toDelete = mangas
                    .distinctBy { it.id }
                    .map {
                        it.removeCovers(coverCache)
                        MangaUpdate(
                            favorite = false,
                            id = it.id,
                        )
                    }
                updateManga.awaitAll(toDelete)
            }

            if (deleteChapters) {
                mangas.forEach { manga ->
                    val source = sourceManager.get(manga.source) as? HttpSource
                    if (source != null) {
                        if (source is MergedSource) {
                            val mergedMangas = getMergedMangaById.await(manga.id)
                            val sources = mergedMangas.distinctBy {
                                it.source
                            }.map { sourceManager.getOrStub(it.source) }
                            mergedMangas.forEach merge@{ mergedManga ->
                                val mergedSource =
                                    sources.firstOrNull { mergedManga.source == it.id } as? HttpSource ?: return@merge
                                downloadManager.deleteManga(mergedManga, mergedSource)
                            }
                        } else {
                            downloadManager.deleteManga(manga, source)
                        }
                    }
                }
            }
        }
    }

    /**
     * Bulk update categories of manga using old and new common categories.
     *
     * @param mangaList the list of manga to move.
     * @param addCategories the categories to add for all mangas.
     * @param removeCategories the categories to remove in all mangas.
     */
    fun setMangaCategories(mangaList: List<Manga>, addCategories: List<Long>, removeCategories: List<Long>) {
        screenModelScope.launchNonCancellable {
            mangaList.forEach { manga ->
                val categoryIds = getCategories.await(manga.id)
                    .map { it.id }
                    .subtract(removeCategories.toSet())
                    .plus(addCategories)
                    .toList()

                setMangaCategories.await(manga.id, categoryIds)
            }
        }
    }

    // MIKO --> R1.1/R1.2
    /**
     * [setMangaCategories] in one transaction for the whole selection, with the previous
     * categories read inside it and recorded in the action journal, so the move can be undone.
     */
    fun setMangaCategoriesJournaled(mangaList: List<Manga>, addCategories: List<Long>, removeCategories: List<Long>) {
        screenModelScope.launchNonCancellable {
            libraryActions.setCategories(
                mangaIds = mangaList.map { it.id },
                assignment = CategoryAssignment.Delta(add = addCategories, remove = removeCategories),
                origin = ActionOrigin.LIBRARY,
            )
        }
    }

    /**
     * [removeMangas] with the library part done in one journaled transaction. Deleting downloads
     * still goes through the inherited function, and is reported as not undoable.
     */
    fun removeMangasJournaled(mangas: List<Manga>, deleteFromLibrary: Boolean, deleteChapters: Boolean) {
        if (deleteFromLibrary) {
            screenModelScope.launchNonCancellable {
                libraryActions.remove(mangas, ActionOrigin.LIBRARY, downloadsDeleted = deleteChapters)
            }
        }
        if (deleteChapters) removeMangas(mangas, deleteFromLibrary = false, deleteChapters = true)
    }

    /**
     * R1.6: the category sheet's result for the selection, in one journaled transaction. Unlike
     * [setMangaCategoriesJournaled] it also takes "Default" (a [CategoryAssignment.Replace]).
     */
    fun setCategoriesFromSheet(mangas: List<Manga>, assignment: CategoryAssignment) {
        screenModelScope.launchNonCancellable {
            libraryActions.setCategories(mangas.map { it.id }, assignment, ActionOrigin.LIBRARY)
        }
    }

    /**
     * R1.6: opens "Move to…" for the selection. The source is the active tab when the library is
     * shown by category and not searching; otherwise there is none and the move replaces every
     * category (case 4 of `moveAssignment`).
     */
    fun openMoveSheet() {
        val current = state.value
        val byCategory = current.groupType == LibraryGroup.BY_DEFAULT && current.searchQuery.isNullOrEmpty()
        val source = if (byCategory) current.activeCategory?.id else null
        mutableState.update { it.copy(dialog = Dialog.MoveSheet(current.selectedManga, source)) }
    }

    /**
     * 2.2.8 criterion 7: "Remove from library" acts at once, with the "Undo" snackbar, instead of
     * the inherited confirmation dialog. Downloads are kept.
     */
    fun removeSelectionFromLibrary() {
        val selection = state.value.selectedManga
        if (selection.isEmpty()) return
        clearSelection()
        removeMangasJournaled(selection, deleteFromLibrary = true, deleteChapters = false)
    }

    /** "Remove and delete downloads" under "More": confirmed first, since downloads cannot be undone. */
    fun openRemoveAndDeleteDownloadsDialog() {
        mutableState.update { it.copy(dialog = Dialog.RemoveAndDeleteDownloads(state.value.selectedManga)) }
    }

    /** R1.6: applies "Move to…" with the set semantics of `moveAssignment`, one transaction. */
    fun moveSelection(mangas: List<Manga>, sourceCategoryId: Long?, targetCategoryId: Long) {
        screenModelScope.launchNonCancellable {
            libraryActions.moveToCategory(
                mangaIds = mangas.map { it.id },
                assignment = moveAssignment(sourceCategoryId, targetCategoryId),
                targetCategoryId = targetCategoryId,
                origin = ActionOrigin.LIBRARY,
            )
        }
    }
    // MIKO <--

    // MIKO -->
    /**
     * Display mode of the category rendered on [page]: its own when that category is "special",
     * the global preference otherwise. Returns a plain Compose `State` (no longer a writable preference
     * state) because a special category must not write back into the global preference.
     */
    fun getDisplayMode(page: Int): androidx.compose.runtime.State<LibraryDisplayMode> =
        displayModeStates.getOrPut(page) {
            derivedStateOf {
                CategoryLibrarySettingsResolver.displayFor(
                    categoryIdForPage(page),
                    specialSettingsState.value,
                    globalDisplayMode.value,
                )
            }
        }

    fun getColumnsForOrientation(page: Int, isLandscape: Boolean): androidx.compose.runtime.State<Int> =
        columnStates.getOrPut(page to isLandscape) {
            derivedStateOf {
                CategoryLibrarySettingsResolver.columnsFor(
                    categoryIdForPage(page),
                    specialSettingsState.value,
                    isLandscape,
                    if (isLandscape) globalLandscapeColumns.value else globalPortraitColumns.value,
                )
            }
        }

    /** Must only be called from inside a snapshot observer: it reads Compose state. */
    private fun categoryIdForPage(page: Int): Long? = displayedCategoriesState.value.getOrNull(page)?.id
    // MIKO <--

    fun getRandomLibraryItemForCurrentCategory(): LibraryItem? {
        val state = state.value
        return state.getItemsForCategoryId(state.activeCategory?.id).randomOrNull()
    }

    fun showSettingsDialog() {
        mutableState.update { it.copy(dialog = Dialog.SettingsSheet) }
    }

    // SY -->
    fun showRecommendationSearchDialog() {
        val mangaList = state.value.selectedManga
        mutableState.update { it.copy(dialog = Dialog.RecommendationSearchSheet(mangaList)) }
    }

    private suspend fun filterLibrary(unfiltered: List<LibraryItem>, query: String?, loggedInTrackServices: Map<Long, TriState>): List<LibraryItem> {
        return if (unfiltered.isNotEmpty() && !query.isNullOrBlank()) {
            // AZ -->
            if (query.trim().lowercase() == "mangadex-dmca") {
                // Special easter egg query
                return unfiltered.fastFilter {
                    it.libraryManga.manga.source in MANGADEX_IDS &&
                        it.libraryManga.manga.url.removePrefix("/manga/").lowercase() in mangaDexDmcaUuids
                }
            }
            // AZ <--
            // Prepare filter object
            val parsedQuery = searchEngine.parseQuery(query)
            val mangaWithMetaIds = getIdsOfFavoriteMangaWithMetadata.await()
            val tracks = if (loggedInTrackServices.isNotEmpty()) {
                getTracks.await().groupBy { it.mangaId }
            } else {
                emptyMap()
            }
            val sources = unfiltered
                .distinctBy { it.libraryManga.manga.source }
                .fastMapNotNull { sourceManager.get(it.libraryManga.manga.source) }
                .associateBy { it.id }
            unfiltered.asFlow().cancellable().filter { item ->
                val mangaId = item.libraryManga.manga.id
                if (query.startsWith("id:", true)) {
                    return@filter mangaId == query.substringAfter("id:").toLongOrNull()
                }
                val sourceId = item.libraryManga.manga.source
                if (query.startsWith("src:", true)) {
                    val querySource = query.substringAfter("src:")
                    return@filter if (querySource.equals(LOCAL_SOURCE_ID_ALIAS, ignoreCase = true)) {
                        sourceId == LocalSource.ID
                    } else {
                        sourceId == querySource.toLongOrNull()
                    }
                }
                if (isMetadataSource(sourceId) && mangaWithMetaIds.binarySearch(mangaId) >= 0) {
                    val tags = getSearchTags.await(mangaId)
                    val titles = getSearchTitles.await(mangaId)
                    filterManga(
                        queries = parsedQuery,
                        libraryManga = item.libraryManga,
                        tracks = tracks[mangaId],
                        source = sources[sourceId],
                        checkGenre = false,
                        searchTags = tags,
                        searchTitles = titles,
                        loggedInTrackServices = loggedInTrackServices,
                        // MIKO -->
                        localTags = item.localTags,
                        // MIKO <--
                    )
                } else {
                    // No meta? Filter using title
                    filterManga(
                        queries = parsedQuery,
                        libraryManga = item.libraryManga,
                        tracks = tracks[mangaId],
                        source = sources[sourceId],
                        loggedInTrackServices = loggedInTrackServices,
                        // MIKO -->
                        localTags = item.localTags,
                        // MIKO <--
                    )
                }
            }.toList()
        } else {
            unfiltered
        }
    }

    private fun filterManga(
        queries: List<QueryComponent>,
        libraryManga: LibraryManga,
        tracks: List<Track>?,
        source: Source?,
        checkGenre: Boolean = true,
        searchTags: List<SearchTag>? = null,
        searchTitles: List<SearchTitle>? = null,
        loggedInTrackServices: Map<Long, TriState>,
        // MIKO -->
        localTags: List<String> = emptyList(),
        // MIKO <--
    ): Boolean {
        val manga = libraryManga.manga
        val sourceIdString = manga.source.takeUnless { it == LocalSource.ID }?.toString()
        val genre = if (checkGenre) manga.genre.orEmpty() else emptyList()
        val context = Injekt.get<Application>()
        return queries.all { queryComponent ->
            when (queryComponent.excluded) {
                false -> when (queryComponent) {
                    is Text -> {
                        val query = queryComponent.asQuery()
                        manga.title.contains(query, true) ||
                            (manga.author?.contains(query, true) == true) ||
                            (manga.artist?.contains(query, true) == true) ||
                            (manga.description?.contains(query, true) == true) ||
                            (source?.name?.contains(query, true) == true) ||
                            (sourceIdString != null && sourceIdString == query) ||
                            (
                                loggedInTrackServices.isNotEmpty() &&
                                    tracks != null &&
                                    filterTracks(query, tracks, context)
                                ) ||
                            (genre.fastAny { it.contains(query, true) }) ||
                            (searchTags?.fastAny { it.name.contains(query, true) } == true) ||
                            (searchTitles?.fastAny { it.title.contains(query, true) } == true) ||
                            // MIKO -->
                            (localTags.fastAny { it.contains(query, true) })
                        // MIKO <--
                    }
                    is Namespace -> {
                        (
                            searchTags != null &&
                                searchTags.fastAny {
                                    val tag = queryComponent.tag
                                    (
                                        it.namespace.equals(queryComponent.namespace, true) &&
                                            tag?.run { it.name.contains(tag.asQuery(), true) } == true
                                        ) ||
                                        (tag == null && it.namespace.equals(queryComponent.namespace, true))
                                }
                            ) ||
                            // MIKO -->
                            localTags.fastAny { matchesLocalTagNamespace(it, queryComponent) }
                        // MIKO <--
                    }
                    else -> true
                }
                true -> when (queryComponent) {
                    is Text -> {
                        val query = queryComponent.asQuery()
                        query.isBlank() ||
                            (
                                (!manga.title.contains(query, true)) &&
                                    (manga.author?.contains(query, true) != true) &&
                                    (manga.artist?.contains(query, true) != true) &&
                                    (manga.description?.contains(query, true) != true) &&
                                    (source?.name?.contains(query, true) != true) &&
                                    (sourceIdString != null && sourceIdString != query) &&
                                    (
                                        loggedInTrackServices.isEmpty() ||
                                            tracks == null ||
                                            !filterTracks(query, tracks, context)
                                        ) &&
                                    (!genre.fastAny { it.contains(query, true) }) &&
                                    (searchTags?.fastAny { it.name.contains(query, true) } != true) &&
                                    (searchTitles?.fastAny { it.title.contains(query, true) } != true) &&
                                    // MIKO -->
                                    (!localTags.fastAny { it.contains(query, true) })
                                // MIKO <--
                                )
                    }
                    is Namespace -> {
                        val searchedTag = queryComponent.tag?.asQuery()
                        (
                            searchTags == null ||
                                (queryComponent.namespace.isBlank() && searchedTag.isNullOrBlank()) ||
                                searchTags.fastAll { mangaTag ->
                                    if (queryComponent.namespace.isBlank() && !searchedTag.isNullOrBlank()) {
                                        !mangaTag.name.contains(searchedTag, true)
                                    } else if (searchedTag.isNullOrBlank()) {
                                        mangaTag.namespace == null ||
                                            !mangaTag.namespace.equals(queryComponent.namespace, true)
                                    } else if (mangaTag.namespace.isNullOrBlank()) {
                                        true
                                    } else {
                                        !mangaTag.name.contains(searchedTag, true) ||
                                            !mangaTag.namespace.equals(queryComponent.namespace, true)
                                    }
                                }
                            ) &&
                            // MIKO -->
                            localTags.fastAll { !matchesLocalTagNamespace(it, queryComponent) }
                        // MIKO <--
                    }
                    else -> true
                }
            }
        }
    }

    private fun filterTracks(constraint: String, tracks: List<Track>, context: Context): Boolean {
        return tracks.fastAny { track ->
            val trackService = trackerManager.get(track.trackerId)
            if (trackService != null) {
                val status = trackService.getStatus(track.status)?.let {
                    context.stringResource(it)
                }
                val name = trackerManager.get(track.trackerId)?.name
                status?.contains(constraint, true) == true || name?.contains(constraint, true) == true
            } else {
                false
            }
        }
    }
    // SY <--

    // MIKO -->
    /**
     * Matches SY's `namespace:tag` query syntax against a local tag stored as `namespace:name`
     * (or plain `name` when it has no namespace).
     *
     * The namespace matches when it equals the tag's own namespace, or when it is one of the
     * synthetic namespaces [LOCAL_TAG_NAMESPACE] / [LOCAL_TAG_NAMESPACE_ALIAS], which address any
     * local tag regardless of namespace. An empty tag part matches every tag of that namespace.
     */
    private fun matchesLocalTagNamespace(localTag: String, query: Namespace): Boolean {
        val queryNamespace = query.namespace
        if (queryNamespace.isBlank()) return false
        val separator = localTag.indexOf(':')
        val tagNamespace = localTag.substring(0, separator.coerceAtLeast(0)).trim().nullIfBlank()
        val tagName = if (separator > 0) localTag.substring(separator + 1).trim() else localTag
        val namespaceMatches = queryNamespace.equals(LOCAL_TAG_NAMESPACE, true) ||
            queryNamespace.equals(LOCAL_TAG_NAMESPACE_ALIAS, true) ||
            tagNamespace?.equals(queryNamespace, true) == true
        if (!namespaceMatches) return false
        val searchedTag = query.tag?.asQuery()
        return searchedTag.isNullOrBlank() || tagName.contains(searchedTag, true)
    }
    // MIKO <--

    private var lastSelectionCategory: Long? = null

    fun clearSelection() {
        lastSelectionCategory = null
        mutableState.update { it.copy(selection = setOf()) }
    }

    fun toggleSelection(category: Category, manga: LibraryManga) {
        mutableState.update { state ->
            val newSelection = state.selection.mutate { set ->
                if (!set.remove(manga.id)) set.add(manga.id)
            }
            lastSelectionCategory = category.id.takeIf { newSelection.isNotEmpty() }
            state.copy(selection = newSelection)
        }
    }

    /**
     * Selects all mangas between and including the given manga and the last pressed manga from the
     * same category as the given manga
     */
    fun toggleRangeSelection(category: Category, manga: LibraryManga) {
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                val lastSelected = list.lastOrNull()
                if (lastSelectionCategory != category.id) {
                    list.add(manga.id)
                    return@mutate
                }

                val items = state.getItemsForCategoryId(category.id).fastMap { it.id }
                val lastMangaIndex = items.indexOf(lastSelected)
                val curMangaIndex = items.indexOf(manga.id)

                val selectionRange = when {
                    lastMangaIndex < curMangaIndex -> lastMangaIndex..curMangaIndex
                    curMangaIndex < lastMangaIndex -> curMangaIndex..lastMangaIndex
                    // We shouldn't reach this point
                    else -> return@mutate
                }
                selectionRange.mapNotNull { items[it] }.let(list::addAll)
            }
            lastSelectionCategory = category.id
            state.copy(selection = newSelection)
        }
    }

    fun selectAll() {
        lastSelectionCategory = null
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                state.getItemsForCategoryId(state.activeCategory?.id).fastMap { it.id }.let(list::addAll)
            }
            state.copy(selection = newSelection)
        }
    }

    fun invertSelection() {
        lastSelectionCategory = null
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                val itemIds = state.getItemsForCategoryId(state.activeCategory?.id).fastMap { it.id }
                val (toRemove, toAdd) = itemIds.partition { it in list }
                list.removeAll(toRemove.toSet())
                list.addAll(toAdd)
            }
            state.copy(selection = newSelection)
        }
    }

    // KMK -->
    fun toggleGroupCollapsed(key: String) {
        val current = libraryPreferences.collapsedLibraryGroups().get()
        libraryPreferences.collapsedLibraryGroups().set(
            if (key in current) current - key else current + key,
        )
    }

    /** Collapses every group in the active category if any are expanded, otherwise expands all. */
    fun toggleCollapseAllGroups() {
        val category = state.value.activeCategory ?: return
        val keys = state.value.allGroupKeysForCategory(category)
        if (keys.isEmpty()) return
        val current = libraryPreferences.collapsedLibraryGroups().get()
        val allCollapsed = keys.all { it in current }
        libraryPreferences.collapsedLibraryGroups().set(
            if (allCollapsed) current - keys.toSet() else current + keys.toSet(),
        )
    }

    /** Long-press on a group header: select/deselect every manga in that section (recursively). */
    fun selectSection(key: String) {
        val ids = state.value.findSection(key)?.allMangaIds() ?: return
        mutableState.update { state ->
            val newSelection = state.selection.mutate { set ->
                if (ids.all { it in set }) {
                    set.removeAll(ids.toSet())
                } else {
                    set.addAll(ids)
                }
            }
            state.copy(selection = newSelection)
        }
    }
    // KMK <--

    fun search(query: String?) {
        mutableState.update { it.copy(searchQuery = query) }
    }

    fun updateActiveCategoryIndex(index: Int) {
        // MIKO -->
        val newState = mutableState.updateAndGet { state ->
            state.copy(
                activeCategoryIndex = index,
                // KMK -->
                activeCategoryId = state.displayedCategories.getOrNull(index)?.id,
                // KMK <--
            )
        }
        val newIndex = newState.coercedActiveCategoryIndex

        libraryPreferences.lastUsedCategory().set(newIndex)

        // Publish the real category id so History can follow it. In ungrouped mode the single
        // displayed "category" is a synthetic one whose id (0) would collide with Default, so
        // nothing is published.
        libraryPreferences.activeCategoryId().set(
            if (newState.groupType == LibraryGroup.UNGROUPED) {
                -1L
            } else {
                newState.displayedCategories.getOrNull(newIndex)?.id ?: -1L
            },
        )
        // MIKO <--
    }

    fun openChangeCategoryDialog() {
        screenModelScope.launchIO {
            // Create a copy of selected manga
            val mangaList = state.value.selectedManga

            // Hide the default category because it has a different behavior than the ones from db.
            // KMK -->
            val categories = state.value.libraryData.categories.fastFilter { it.id != 0L }
            // KMK <--

            // Get indexes of the common categories to preselect.
            val common = getCommonCategories(mangaList)
            // Get indexes of the mix categories to preselect.
            val mix = getMixCategories(mangaList)
            val preselected = categories
                .fastMap {
                    when (it) {
                        in common -> CheckboxState.State.Checked(it)
                        in mix -> CheckboxState.TriState.Exclude(it)
                        else -> CheckboxState.State.None(it)
                    }
                }
                .toImmutableList()
            mutableState.update { it.copy(dialog = Dialog.ChangeCategory(mangaList, preselected)) }
        }
    }

    fun openDeleteMangaDialog() {
        mutableState.update { it.copy(dialog = Dialog.DeleteManga(state.value.selectedManga)) }
    }

    fun closeDialog() {
        mutableState.update { it.copy(dialog = null) }
    }

    sealed interface Dialog {
        data object SettingsSheet : Dialog
        data class ChangeCategory(
            val manga: List<Manga>,
            val initialSelection: ImmutableList<CheckboxState<Category>>,
        ) : Dialog
        data class DeleteManga(val manga: List<Manga>) : Dialog

        // MIKO --> R1.6
        data class MoveSheet(val manga: List<Manga>, val sourceCategoryId: Long?) : Dialog

        /** "Remove and delete downloads": the downloads cannot be undone, so this one asks. */
        data class RemoveAndDeleteDownloads(val manga: List<Manga>) : Dialog
        // MIKO <--

        // SY -->
        data object SyncFavoritesWarning : Dialog
        data object SyncFavoritesConfirm : Dialog
        data class RecommendationSearchSheet(val manga: List<Manga>) : Dialog
        // SY <--
    }

    fun runRecommendationSearch(selection: List<Manga>) {
        recommendationSearch.runSearch(screenModelScope, selection)?.let {
            recommendationSearchJob = it
        }
    }

    fun cancelRecommendationSearch() {
        recommendationSearchJob?.cancel()
    }

    fun runSync() {
        favoritesSync.runSync(screenModelScope)
    }

    fun onAcceptSyncWarning() {
        exhPreferences.exhShowSyncIntro().set(false)
    }

    fun openFavoritesSyncDialog() {
        mutableState.update {
            it.copy(
                dialog = if (exhPreferences.exhShowSyncIntro().get()) {
                    Dialog.SyncFavoritesWarning
                } else {
                    Dialog.SyncFavoritesConfirm
                },
            )
        }
    }
    // SY <--

    // KMK -->
    /**
     * Will get first merged manga in the list as target merging.
     * If there is no merged manga, then it will use the first one in list to create a new target.
     */
    suspend fun smartSearchMerge(selectedMangas: PersistentList<Manga>): Long? {
        val mergedManga = selectedMangas.firstOrNull { it.source == MERGED_SOURCE_ID }?.let { listOf(it) }
            ?: emptyList()
        val mergingMangas = selectedMangas.fastFilterNot { it.source == MERGED_SOURCE_ID }
        val toMergeMangas = mergedManga + mergingMangas
        if (toMergeMangas.size <= 1) return null

        var mergingMangaId = toMergeMangas.first().id
        for (manga in toMergeMangas.drop(1)) {
            mergingMangaId = smartSearchMerge.smartSearchMerge(manga, mergingMangaId).id
        }
        return mergingMangaId
    }
    // KMK <--

    @Immutable
    private data class ItemPreferences(
        val downloadBadge: Boolean,
        val unreadBadge: Boolean,
        val localBadge: Boolean,
        val languageBadge: Boolean,
        // KMK -->
        val useLangIcon: Boolean,
        val sourceBadge: Boolean,
        // KMK <--
        val skipOutsideReleasePeriod: Boolean,

        val globalFilterDownloaded: Boolean,
        val filterDownloaded: TriState,
        val filterUnread: TriState,
        val filterStarted: TriState,
        val filterBookmarked: TriState,
        val filterCompleted: TriState,
        val filterIntervalCustom: TriState,
        // SY -->
        val filterLewd: TriState,
        // SY <--
        // KMK -->
        val filterCategories: Boolean,
        // KMK <--
        // MIKO -->
        val sourceKindBadge: Boolean,
        val filterRated: TriState,
        val filterTags: Boolean,
        // MIKO <--
    )

    @Immutable
    data class LibraryData(
        val isInitialized: Boolean = false,
        val categories: List<Category> = emptyList(),
        val favorites: List<LibraryItem> = emptyList(),
        val tracksMap: Map</* Manga */ Long, List<Track>> = emptyMap(),
        val loggedInTrackerIds: Set<Long> = emptySet(),
        // MIKO -->
        /** Items of each "special" category, filtered with that category's own bundle. */
        val specialFavorites: Map</* Category */ Long, List<LibraryItem>> = emptyMap(),
        val specialSettings: Map</* Category */ Long, CategoryLibrarySettings> = emptyMap(),
        // MIKO <--
    ) {
        val favoritesById by lazy {
            // MIKO --> a special category can surface entries the global filters hide
            if (specialFavorites.isEmpty()) {
                favorites.associateBy { it.id }
            } else {
                (favorites + specialFavorites.values.flatten()).associateBy { it.id }
            }
            // MIKO <--
        }
    }

    @Immutable
    data class State(
        val isInitialized: Boolean = false,
        val isLoading: Boolean = true,
        val searchQuery: String? = null,
        val selection: Set</* Manga */ Long> = setOf(),
        val hasActiveFilters: Boolean = false,
        val showCategoryTabs: Boolean = false,
        // MIKO -->
        val showCategoryDropdown: Boolean = false,
        // MIKO <--
        val showMangaCount: Boolean = false,
        val showMangaContinueButton: Boolean = false,
        val dialog: Dialog? = null,
        val libraryData: LibraryData = LibraryData(),
        private val activeCategoryIndex: Int = 0,
        // KMK -->
        private val activeCategoryId: Long? = null,
        // KMK <--
        private val groupedFavorites: Map<Category, List</* LibraryItem */ Long>> = emptyMap(),
        // SY -->
        val showSyncExh: Boolean = false,
        val isSyncEnabled: Boolean = false,
        val groupType: Int = LibraryGroup.BY_DEFAULT,
        // SY <--
        // KMK -->
        private val sectionsByCategory: Map<Category, List<LibrarySection>> = emptyMap(),
        val collapsedGroups: Set<String> = emptySet(),
        // KMK <--
        // KMK -->
        val filterCategory: Boolean = false,
        val includedCategories: ImmutableSet<Long> = persistentSetOf(),
        val excludedCategories: ImmutableSet<Long> = persistentSetOf(),
        // KMK <--
        // MIKO -->
        val filterTags: Boolean = false,
        /** Lowercased local tag names, see [eu.kanade.tachiyomi.ui.library.matchesTagFilter]. */
        val includedTags: ImmutableSet<String> = persistentSetOf(),
        val excludedTags: ImmutableSet<String> = persistentSetOf(),
        // MIKO <--
    ) {
        /**
         * The grouped tabs which is displayed above the library screen.
         * They can be actual [Category] or [Source], [Track]...
         */
        val displayedCategories: List<Category> = groupedFavorites.keys.toList()

        val coercedActiveCategoryIndex = /* KMK --> */ displayedCategories.indexOfFirst { it.id == activeCategoryId }
            .takeIf { it != -1 } ?: activeCategoryIndex
            // KMK <--
            .coerceIn(
                minimumValue = 0,
                maximumValue = displayedCategories.lastIndex.coerceAtLeast(0),
            )

        val activeCategory: Category? = displayedCategories.getOrNull(coercedActiveCategoryIndex)

        val isLibraryEmpty = libraryData.favorites.isEmpty()

        val selectionMode = selection.isNotEmpty()

        val selectedManga by lazy { selection.mapNotNull { libraryData.favoritesById[it]?.libraryManga?.manga } }

        // SY -->
        val showCleanTitles: Boolean by lazy {
            selectedManga.fastAny {
                it.isEhBasedManga() ||
                    it.source in nHentaiSourceIds
            }
        }

        val showAddToMangadex: Boolean by lazy {
            selectedManga.fastAny { it.source in mangaDexSourceIds }
        }

        val showResetInfo: Boolean by lazy {
            selectedManga.fastAny { manga ->
                manga.title != manga.ogTitle ||
                    manga.author != manga.ogAuthor ||
                    manga.artist != manga.ogArtist ||
                    manga.thumbnailUrl != manga.ogThumbnailUrl ||
                    manga.description != manga.ogDescription ||
                    manga.genre != manga.ogGenre ||
                    manga.status != manga.ogStatus
            }
        }
        // SY <--

        fun getItemsForCategoryId(categoryId: Long?): List<LibraryItem> {
            if (categoryId == null) return emptyList()
            val category = displayedCategories.find { it.id == categoryId } ?: return emptyList()
            return getItemsForCategory(category)
        }

        fun getItemsForCategory(category: Category): List<LibraryItem> {
            return groupedFavorites[category].orEmpty().fastMapNotNull { libraryData.favoritesById[it] }
        }

        // KMK -->
        /**
         * Flattened per-instance cache: the pager asks for the visible pages' items on every
         * recomposition, and with multi-valued grouping (genre/tags) the flattened list is
         * "every manga × every tag" — re-materialising it each time churned megabytes of
         * short-lived entries. [sectionsByCategory] and [collapsedGroups] are constructor
         * params, so a new State (and a fresh cache) is created whenever either changes.
         */
        private val uiItemsCache = java.util.concurrent.ConcurrentHashMap<Long, List<LibraryUiItem>>()

        fun getUiItemsForCategory(category: Category): List<LibraryUiItem> {
            return uiItemsCache.getOrPut(category.id) {
                sectionsByCategory[category].orEmpty().flatten(collapsedGroups)
            }
        }

        fun findSection(key: String): LibrarySection? {
            fun search(sections: List<LibrarySection>): LibrarySection? {
                for (section in sections) {
                    if (section.key == key) return section
                    search(section.subsections)?.let { return it }
                }
                return null
            }
            return sectionsByCategory.values.firstNotNullOfOrNull { search(it) }
        }

        fun allGroupKeysForCategory(category: Category): List<String> {
            fun collect(sections: List<LibrarySection>): List<String> {
                return sections.flatMap { listOf(it.key) + collect(it.subsections) }
            }
            return collect(sectionsByCategory[category].orEmpty())
        }

        fun allGroupsCollapsedForCategory(category: Category): Boolean {
            val keys = allGroupKeysForCategory(category)
            return keys.isNotEmpty() && keys.all { it in collapsedGroups }
        }
        // KMK <--

        fun getItemCountForCategory(category: Category): Int? {
            return if (showMangaCount || !searchQuery.isNullOrEmpty()) groupedFavorites[category]?.size else null
        }

        fun getToolbarTitle(
            defaultTitle: String,
            defaultCategoryTitle: String,
            page: Int,
        ): LibraryToolbarTitle {
            val category = displayedCategories.getOrNull(page) ?: return LibraryToolbarTitle(defaultTitle)
            val categoryName = category.let {
                if (it.isSystemCategory) defaultCategoryTitle else it.name
            }
            // MIKO -->
            // The dropdown selector always titles the toolbar with the active category, tabs or not.
            val showCategoryName = showCategoryDropdown || !showCategoryTabs
            // MIKO <--
            val title = if (showCategoryName) categoryName else defaultTitle
            val count = when {
                !showMangaCount -> null
                showCategoryName -> getItemCountForCategory(category)
                // Whole library count
                else -> libraryData.favorites.size
            }
            return LibraryToolbarTitle(title, count)
        }
    }

    // KMK -->
    companion object {
        /** List of MangaDex UUIDs subject to DMCA takedowns */
        @Volatile
        private var mangaDexDmcaUuids = hashSetOf<String>()

        /**
         * Loads the list of MangaDex UUIDs subject to DMCA takedowns from an external file.
         * The file should be placed at res/raw/mangadex_dmca_uuids.txt, one UUID per line.
         */
        private suspend fun loadMangaDexDmcaUuids(context: Context): HashSet<String> = withIOContext {
            try {
                val inputStream = context.resources.openRawResource(
                    eu.kanade.tachiyomi.R.raw.mangadex_dmca_uuids,
                )
                inputStream.bufferedReader().useLines { lines ->
                    lines.map { it.trim().lowercase() }
                        .filter { it.isNotEmpty() && !it.startsWith("#") }
                        .toHashSet()
                }
            } catch (e: Exception) {
                // Log the error and return an empty set if the file cannot be read.
                xLogE("Error loading MangaDex DMCA UUIDs", e)
                hashSetOf()
            }
        }
    }
    // KMK <--
}

// MIKO -->
/** Synthetic namespace addressing any local tag in library search: `tag:shounen`. */
private const val LOCAL_TAG_NAMESPACE = "tag"

/** Alias of [LOCAL_TAG_NAMESPACE]: `local:shounen`. */
private const val LOCAL_TAG_NAMESPACE_ALIAS = "local"
// MIKO <--
