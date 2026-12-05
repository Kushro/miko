// MIKO --> Link: LinkBackend implemented on the app's own interactors (docs/features/link/api.md).
package eu.kanade.tachiyomi.link.backend

import android.app.Application
import android.os.BatteryManager
import android.os.Build
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.chapter.interactor.SetReadStatus
import eu.kanade.domain.journal.LibraryActions
import eu.kanade.domain.link.LinkPreferences
import eu.kanade.domain.link.interactor.SaveReadingProgress
import eu.kanade.domain.manga.interactor.UpdateManga
import eu.kanade.domain.manga.model.toSManga
import eu.kanade.domain.source.interactor.GetIncognitoState
import eu.kanade.domain.source.model.kind
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.track.interactor.AddTracks
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.data.cache.CoverCache
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.library.CategoryLibrarySettingsResolver
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import exh.source.MERGED_SOURCE_ID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import logcat.LogPriority
import mihon.domain.migration.models.MigrationFlag
import mihon.domain.migration.usecases.MigrateMangaUseCase
import mihon.domain.source.interactor.UpdateMangaFromRemote
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.interactor.GetCategoryLibrarySettings
import tachiyomi.domain.category.interactor.ReorderCategory
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.chapter.interactor.GetChapter
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.interactor.GetMergedChaptersByMangaId
import tachiyomi.domain.chapter.interactor.UpdateChapter
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.chapter.service.getChapterSort
import tachiyomi.domain.journal.interactor.LibraryMutations
import tachiyomi.domain.journal.model.ActionOrigin
import tachiyomi.domain.journal.model.CategoryAssignment
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.PossibleDuplicates
import tachiyomi.domain.manga.interactor.GetDuplicateLibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.domain.manga.model.MangaWithChapterCount
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.link.LinkApiException
import tachiyomi.link.LinkBackend
import tachiyomi.link.LinkImage
import tachiyomi.link.LinkImageRequest
import tachiyomi.link.api.AddMangaRequest
import tachiyomi.link.api.AddMangaResponse
import tachiyomi.link.api.CategoriesChangeResponse
import tachiyomi.link.api.CategoriesResponse
import tachiyomi.link.api.CategoryDto
import tachiyomi.link.api.CategoryOrderDto
import tachiyomi.link.api.ChapterReadStateDto
import tachiyomi.link.api.ChaptersResponse
import tachiyomi.link.api.DownloadItemDto
import tachiyomi.link.api.DownloadQueueResponse
import tachiyomi.link.api.DownloadStateDto
import tachiyomi.link.api.DuplicateCheckResponse
import tachiyomi.link.api.DuplicateDto
import tachiyomi.link.api.DuplicateKind
import tachiyomi.link.api.LibraryResponse
import tachiyomi.link.api.LinkEvent
import tachiyomi.link.api.MangaCategoriesDto
import tachiyomi.link.api.MangaDetailDto
import tachiyomi.link.api.MigrateMangaRequest
import tachiyomi.link.api.MigrateMangaResponse
import tachiyomi.link.api.MigrationFlagDto
import tachiyomi.link.api.MoveMangaRequest
import tachiyomi.link.api.PageDto
import tachiyomi.link.api.PagesResponse
import tachiyomi.link.api.PhoneInfoDto
import tachiyomi.link.api.PresetRequest
import tachiyomi.link.api.ProgressRequest
import tachiyomi.link.api.ProgressResponse
import tachiyomi.link.api.ReadStateChangeResponse
import tachiyomi.link.api.ReaderModeDto
import tachiyomi.link.api.RemoveFromLibraryResponse
import tachiyomi.link.api.RemovedMangaDto
import tachiyomi.link.api.ReorderCategoriesResponse
import tachiyomi.link.api.RestoreCategoriesRequest
import tachiyomi.link.api.RestoreReadStateRequest
import tachiyomi.link.api.RestoreToLibraryRequest
import tachiyomi.link.api.SetCategoriesRequest
import tachiyomi.link.api.SetReadRequest
import tachiyomi.link.api.SourcePresetDto
import tachiyomi.link.api.SourceSearchResultDto
import tachiyomi.link.api.SourcesResponse
import tachiyomi.link.api.WebSettingsDto
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException

/**
 * Everything Link does to the phone, on the interactors the app's screens use. Every call runs on
 * the IO dispatcher. Writes go through the journaled [LibraryActions]/[LibraryMutations] (so the
 * phone's "Undo" history sees them too) and always keep the category memberships the web cannot
 * see ([LinkLibraryVisibility]).
 */
class AppLinkBackend(
    private val context: Application,
    private val linkPreferences: LinkPreferences,
    private val basePreferences: BasePreferences,
    private val libraryPreferences: LibraryPreferences,
    private val readerPreferences: ReaderPreferences,
    private val sourcePreferences: SourcePreferences,
    private val sourceManager: SourceManager,
    private val getManga: GetManga,
    private val getLibraryManga: GetLibraryManga,
    private val getCategories: GetCategories,
    private val getCategoryLibrarySettings: GetCategoryLibrarySettings,
    private val reorderCategory: ReorderCategory,
    private val getChapter: GetChapter,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val getMergedChaptersByMangaId: GetMergedChaptersByMangaId,
    private val updateChapter: UpdateChapter,
    private val setReadStatus: SetReadStatus,
    private val getDuplicateLibraryManga: GetDuplicateLibraryManga,
    private val libraryActions: LibraryActions,
    private val libraryMutations: LibraryMutations,
    private val updateManga: UpdateManga,
    private val updateMangaFromRemote: UpdateMangaFromRemote,
    private val migrateMangaUseCase: MigrateMangaUseCase,
    private val getIncognitoState: GetIncognitoState,
    private val saveReadingProgress: SaveReadingProgress,
    private val downloadManager: DownloadManager,
    private val coverCache: CoverCache,
    private val linkSearch: LinkSearch,
    private val images: LinkImageProvider,
    private val linkEvents: LinkEvents,
    private val addTracks: AddTracks,
) : LinkBackend {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** One set of database/download subscriptions, whatever the number of open sockets. */
    override val events: Flow<LinkEvent> = linkEvents.flow()
        .shareIn(scope, SharingStarted.WhileSubscribed(EVENTS_STOP_TIMEOUT_MS))

    /** `POST /manga/check` and the `POST /manga` that follows it share one duplicate scan. */
    private val duplicateMemo = TtlMemo<Long, List<MangaWithChapterCount>>(DUPLICATE_MEMO_MS)

    /** One source fetch per title at a time, and when the last automatic one failed. */
    private val fetchLocks = ConcurrentHashMap<Long, Mutex>()
    private val recentFetchFailures = ConcurrentHashMap<Long, Long>()

    /** First unread chapter per title, valid while the title's counters do not change. */
    private val nextChapterCache = ConcurrentHashMap<Long, Pair<List<Long>, Long?>>()

    // region Session and settings

    override suspend fun phoneInfo(): PhoneInfoDto = withIOContext {
        val battery = context.getSystemService(BatteryManager::class.java)
        val capacity = battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        PhoneInfoDto(
            model = phoneModel(),
            appVersion = BuildConfig.VERSION_NAME,
            batteryPercent = capacity?.takeIf { it in 0..100 },
            charging = battery?.isCharging,
            // Reading the SSID needs the location permission; Link never asks for it.
            wifiName = null,
            incognito = basePreferences.incognitoMode().get(),
        )
    }

    override suspend fun settings(): WebSettingsDto = withIOContext {
        val visibility = visibility()
        val defaultCategory = libraryPreferences.defaultCategory().get().toLong()
        val readingMode = ReadingMode.fromPreference(readerPreferences.defaultReadingMode().get())
        WebSettingsDto(
            showHiddenCategories = visibility.showHidden,
            saveProgress = linkPreferences.saveProgress().get(),
            updateTrackers = linkPreferences.updateTrackers().get(),
            incognito = basePreferences.incognitoMode().get(),
            defaultCategoryId = defaultCategory.takeIf {
                it >= 0 && it in visibility.allCategoryIds && visibility.isCategoryVisible(it)
            },
            readerMode = if (readingMode == ReadingMode.WEBTOON || readingMode == ReadingMode.CONTINUOUS_VERTICAL) {
                ReaderModeDto.WEBTOON
            } else {
                ReaderModeDto.PAGED
            },
            preloadPages = readerPreferences.preloadSize().get(),
            showNsfwSources = sourcePreferences.showNsfwSource().get(),
            autoStopMinutes = linkPreferences.autoStopMinutes().get(),
        )
    }

    // endregion

    // region Library and categories

    override suspend fun library(): LibraryResponse = withIOContext {
        val categories = getCategories.await()
        val visibility = LinkLibraryVisibility(linkPreferences.showHiddenCategories().get(), categories)
        val library = getLibraryManga.await()
            .distinctBy { it.id }
            .filter { visibility.isMangaVisible(favorite = true, categoryIds = it.categories) }
        val special = getCategoryLibrarySettings.awaitAll()
        val randomSeed = libraryPreferences.randomSortSeed().get()

        val visibleCategories = visibleCategoryDtos(categories, visibility, library)
        val byCategory = visibleCategories.associate { category ->
            category.id to library.filter { category.id in it.categories }
        }
        val order = visibleCategories.map { dto ->
            val category = categories.first { it.id == dto.id }
            val sorted = sortLibrary(
                items = byCategory[dto.id].orEmpty(),
                sort = CategoryLibrarySettingsResolver.sortFor(category, special),
                titleOf = { it.manga.title },
                randomSeed = randomSeed,
            )
            CategoryOrderDto(categoryId = dto.id, mangaIds = sorted.map { it.id })
        }
        val allOrder = sortLibrary(
            items = library,
            sort = libraryPreferences.sortingMode().get(),
            titleOf = { it.manga.title },
            randomSeed = randomSeed,
        ).map { it.id }

        LibraryResponse(
            categories = visibleCategories,
            manga = library.map { toLibraryDto(it, visibility) },
            order = order,
            allOrder = allOrder,
        )
    }

    override suspend fun categories(): CategoriesResponse = withIOContext {
        val categories = getCategories.await()
        val visibility = LinkLibraryVisibility(linkPreferences.showHiddenCategories().get(), categories)
        val library = getLibraryManga.await()
            .distinctBy { it.id }
            .filter { visibility.isMangaVisible(favorite = true, categoryIds = it.categories) }
        CategoriesResponse(visibleCategoryDtos(categories, visibility, library))
    }

    override suspend fun reorderCategories(categoryIds: List<Long>): ReorderCategoriesResponse = withIOContext {
        val visibility = visibility()
        val userCategories = getCategories.await()
            .filterNot { it.isSystemCategory }
            .sortedBy { it.order }
        val previous = userCategories.filter { it.id in visibility.visibleUserCategoryIds }.map { it.id }
        if (categoryIds.size != previous.size || categoryIds.toSet() != previous.toSet()) {
            throw LinkErrors.badRequest("categoryIds must list every visible category exactly once")
        }
        val target = mergeCategoryOrder(
            current = userCategories.map { it.id },
            visibleInNewOrder = categoryIds,
            visible = visibility.visibleUserCategoryIds,
        )
        // ReorderCategory moves one category at a time; walking the target in order converges on it.
        val working = userCategories.map { it.id }.toMutableList()
        val byId = userCategories.associateBy { it.id }
        target.forEachIndexed { index, id ->
            if (working[index] == id) return@forEachIndexed
            when (val result = reorderCategory.await(byId.getValue(id), index)) {
                is ReorderCategory.Result.InternalError -> throw LinkErrors.internal(
                    result.error.message ?: "Could not reorder categories",
                )
                else -> Unit
            }
            working.remove(id)
            working.add(index, id)
        }
        ReorderCategoriesResponse(previous = previous)
    }

    // endregion

    // region Sources and search

    override suspend fun sources(): SourcesResponse = withIOContext { linkSearch.sources() }

    override fun search(query: String, sourceIds: List<String>?): Flow<SourceSearchResultDto> {
        if (query.isBlank()) throw LinkErrors.badRequest("Empty query")
        return linkSearch.search(query, sourceIds)
    }

    /** Cuts each source's hits to [perSourceLimit] before they are stored, which is where the time goes. */
    override fun search(query: String, sourceIds: List<String>?, perSourceLimit: Int): Flow<SourceSearchResultDto> {
        if (query.isBlank()) throw LinkErrors.badRequest("Empty query")
        return linkSearch.search(query, sourceIds, perSourceLimit.coerceAtLeast(1))
    }

    override suspend fun createPreset(request: PresetRequest): SourcePresetDto =
        withIOContext { linkSearch.createPreset(request) }

    override suspend fun updatePreset(name: String, request: PresetRequest): SourcePresetDto =
        withIOContext { linkSearch.updatePreset(name, request) }

    override suspend fun deletePreset(name: String): Unit = withIOContext { linkSearch.deletePreset(name) }

    override suspend fun searchSource(sourceId: String, query: String, page: Int): SourceSearchResultDto {
        if (query.isBlank()) throw LinkErrors.badRequest("Empty query")
        return linkSearch.searchSource(sourceId, query, page)
    }

    // endregion

    // region Adding, duplicates and migration

    override suspend fun checkDuplicates(mangaId: Long): DuplicateCheckResponse = withIOContext {
        val visibility = visibility()
        val manga = requireVisibleManga(mangaId, visibility)
        DuplicateCheckResponse(
            inLibrary = manga.favorite,
            duplicates = duplicatesOf(manga, visibility),
            defaultCategoryIds = defaultCategoryIds().filter { visibility.isCategoryVisible(it) },
        )
    }

    override suspend fun addToLibrary(request: AddMangaRequest): AddMangaResponse = withIOContext {
        val visibility = visibility()
        val manga = requireVisibleManga(request.mangaId, visibility)
        if (manga.favorite) throw LinkErrors.alreadyInLibrary(manga.id)
        request.categoryIds?.let { requireValidCategories(it, visibility) }
        if (!request.force) {
            val duplicates = duplicatesOf(manga, visibility)
            if (duplicates.isNotEmpty()) throw LinkErrors.duplicate(duplicates)
        }
        val categoryIds = request.categoryIds?.filter { it != Category.UNCATEGORIZED_ID } ?: defaultCategoryIds()
        // As BrowseSourceScreenModel's add: favourite + dateAdded + default chapter flags in one
        // journaled transaction. The network part (enhanced trackers, details, chapters) follows in
        // the background, so the web gets its answer as soon as the title is in the library.
        libraryActions.add(
            mangas = listOf(manga),
            assignment = CategoryAssignment.Replace(categoryIds),
            origin = ActionOrigin.GLOBAL_SEARCH,
            bindTrackers = false,
            fetchRemote = false,
        ) ?: throw LinkErrors.internal("Could not add to the library")
        duplicateMemo.remove(manga.id)
        val pending = !manga.initialized || chaptersOf(manga).isEmpty()
        completeAddInBackground(manga)
        AddMangaResponse(
            mangaId = manga.id,
            categoryIds = visibility.visibleCategoryIds(categoryIds),
            detailsPending = pending,
        )
    }

    /**
     * What LibraryActions' follow-up does after an add, on the backend's scope: enhanced trackers,
     * then details and chapters by the same rule as opening the title ([syncWithSource]), then one
     * `manga.changed`. Failures are logged; the title is already in the library.
     */
    private fun completeAddInBackground(manga: Manga) {
        scope.launch {
            try {
                addTracks.bindEnhancedTrackers(manga, sourceManager.getOrStub(manga.source))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e) { "Link: could not bind trackers for ${manga.ogTitle}" }
            }
            syncWithSource(manga, refreshDetails = false, refreshChapters = false, throwOnError = false)
            linkEvents.emit(LinkEvent.MangaChanged(manga.id))
        }
    }

    override suspend fun migrateManga(request: MigrateMangaRequest): MigrateMangaResponse = withIOContext {
        val visibility = visibility()
        val from = requireVisibleManga(request.fromMangaId, visibility)
        val to = requireVisibleManga(request.toMangaId, visibility)
        if (!from.favorite) throw LinkErrors.badRequest("fromMangaId is not in the library")
        if (from.id == to.id) throw LinkErrors.badRequest("Cannot migrate a title to itself")
        val flags = request.flags?.mapTo(mutableSetOf(), ::migrationFlagOf)
        try {
            migrateMangaUseCase(
                current = from,
                target = to,
                replace = request.replace,
                presetFlags = flags,
                rethrowErrors = true,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw LinkErrors.fromSourceFailure(e, sourceManager.getOrStub(to.source).name)
        }
        MigrateMangaResponse(mangaId = to.id)
    }

    // endregion

    // region Bulk library edits

    override suspend fun setCategories(request: SetCategoriesRequest): CategoriesChangeResponse = withIOContext {
        val visibility = visibility()
        requireValidCategories(request.categoryIds, visibility)
        val previous = previousCategories(request.mangaIds, visibility)
        val wanted = request.categoryIds.filter { it != Category.UNCATEGORIZED_ID }.distinct()
        applyCategories(request.mangaIds, visibleReplace(wanted, visibility))
        CategoriesChangeResponse(previous)
    }

    override suspend fun moveManga(request: MoveMangaRequest): CategoriesChangeResponse = withIOContext {
        val visibility = visibility()
        requireValidCategories(request.addCategoryIds + request.removeCategoryIds, visibility)
        val previous = previousCategories(request.mangaIds, visibility)
        // LibraryScreenModel.setMangaCategories(list, add, remove): current − remove + add.
        applyCategories(
            request.mangaIds,
            CategoryAssignment.Delta(
                add = request.addCategoryIds.filter { it != Category.UNCATEGORIZED_ID },
                remove = request.removeCategoryIds.filter { it != Category.UNCATEGORIZED_ID },
            ),
        )
        CategoriesChangeResponse(previous)
    }

    override suspend fun restoreCategories(request: RestoreCategoriesRequest): CategoriesChangeResponse =
        withIOContext {
            val visibility = visibility()
            requireValidCategories(request.entries.flatMap { it.categoryIds }, visibility)
            val previous = previousCategories(request.entries.map { it.mangaId }, visibility)
            request.entries
                .groupBy({ it.categoryIds.filter { id -> id != Category.UNCATEGORIZED_ID }.toSet() }, { it.mangaId })
                .forEach { (categoryIds, mangaIds) ->
                    applyCategories(mangaIds, visibleReplace(categoryIds.toList(), visibility))
                }
            CategoriesChangeResponse(previous)
        }

    override suspend fun removeFromLibrary(mangaIds: List<Long>): RemoveFromLibraryResponse = withIOContext {
        val visibility = visibility()
        val mangas = mangaIds.distinct().map { requireVisibleManga(it, visibility) }.filter { it.favorite }
        val previous = mangas.map { manga ->
            RemovedMangaDto(
                mangaId = manga.id,
                categoryIds = getCategories.await(manga.id).map { it.id },
                dateAdded = manga.dateAdded,
            )
        }
        if (mangas.isNotEmpty()) {
            // The cached cover goes as in the app; the custom cover and the downloads stay, so undo is complete.
            mangas.forEach { coverCache.deleteFromCache(it, deleteCustomCover = false) }
            try {
                libraryMutations.removeFromLibrary(mangas.map { it.id }, ActionOrigin.LIBRARY)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw LinkErrors.internal(e.message ?: "Could not remove from the library")
            }
        }
        RemoveFromLibraryResponse(previous)
    }

    override suspend fun restoreToLibrary(request: RestoreToLibraryRequest): Unit = withIOContext {
        val known = getCategories.await().mapTo(mutableSetOf()) { it.id }
        request.entries.forEach { entry ->
            // Ids come from our own `previous`, hidden ones included; unknown ones are dropped.
            val manga = getManga.await(entry.mangaId) ?: throw LinkErrors.notFound()
            val categoryIds = entry.categoryIds.filter { it != Category.UNCATEGORIZED_ID && it in known }
            if (!manga.favorite) {
                libraryActions.add(
                    mangas = listOf(manga),
                    assignment = CategoryAssignment.Replace(categoryIds),
                    origin = ActionOrigin.LIBRARY,
                    bindTrackers = false,
                    fetchRemote = false,
                ) ?: throw LinkErrors.internal("Could not restore to the library")
            } else {
                applyCategories(listOf(manga.id), CategoryAssignment.Replace(categoryIds))
            }
            updateManga.await(MangaUpdate(id = manga.id, dateAdded = entry.dateAdded))
        }
    }

    // endregion

    // region Details, chapters and the reader

    override suspend fun mangaDetail(mangaId: Long, refresh: Boolean): MangaDetailDto = withIOContext {
        val visibility = visibility()
        // As opening a title on the phone; a failed fetch still answers with what is stored.
        val manga = syncWithSource(
            requireVisibleManga(mangaId, visibility),
            refreshDetails = refresh,
            refreshChapters = refresh,
            throwOnError = false,
        )
        val source = sourceManager.get(manga.source)
        val chapters = chaptersOf(manga)
        MangaDetailDto(
            id = manga.id,
            title = manga.title,
            author = manga.author?.takeIf { it.isNotBlank() },
            artist = manga.artist?.takeIf { it.isNotBlank() },
            description = manga.description?.takeIf { it.isNotBlank() },
            genres = manga.genre.orEmpty(),
            status = mangaStatusOf(manga.status),
            sourceId = manga.source.toString(),
            sourceName = sourceManager.getOrStub(manga.source).name,
            sourceKind = source?.let { sourceKindDtoOf(it.kind) },
            coverUrl = coverUrlOf(manga.id, manga.coverLastModified),
            webUrl = (source as? HttpSource)?.let { runCatching { it.getMangaUrl(manga.toSManga()) }.getOrNull() },
            inLibrary = manga.favorite,
            categoryIds = visibility.visibleCategoryIds(getCategories.await(manga.id).map { it.id }),
            dateAdded = manga.dateAdded.takeIf { manga.favorite && it > 0 },
            lastUpdatedAt = manga.lastUpdate.takeIf { it > 0 },
            chapterCount = chapters.size,
            unreadCount = chapters.count { !it.read },
        )
    }

    override suspend fun chapters(mangaId: Long, refresh: Boolean): ChaptersResponse = withIOContext {
        val visibility = visibility()
        // The explicit refresh reports its failure (the web shows it); the automatic fetch only logs.
        val manga = syncWithSource(
            requireVisibleManga(mangaId, visibility),
            refreshDetails = false,
            refreshChapters = refresh,
            throwOnError = refresh,
        )
        val chapters = chaptersOf(manga).sortedWith(getChapterSort(manga))
        val owners = mutableMapOf(manga.id to manga)
        ChaptersResponse(
            mangaId = manga.id,
            chapters = chapters.map { chapter ->
                val owner = owners[chapter.mangaId]
                    ?: getManga.await(chapter.mangaId)?.also { owners[chapter.mangaId] = it }
                    ?: manga
                val queued = downloadManager.getQueuedDownloadOrNull(chapter.id)
                val state = when {
                    queued != null -> downloadStateOf(queued.status)
                    downloadManager.isChapterDownloaded(
                        chapter.name,
                        chapter.scanlator,
                        chapter.url,
                        owner.ogTitle,
                        owner.source,
                    ) -> DownloadStateDto.DOWNLOADED
                    else -> DownloadStateDto.NONE
                }
                chapter.toLinkDto(
                    download = state,
                    downloadProgress = queued?.progress?.coerceIn(0, 100)
                        ?.takeIf { state == DownloadStateDto.DOWNLOADING },
                )
            },
        )
    }

    override suspend fun setRead(request: SetReadRequest): ReadStateChangeResponse = withIOContext {
        val visibility = visibility()
        val chapters = buildList {
            request.chapterIds.distinct().forEach { add(requireVisibleChapter(it, visibility).second) }
            request.mangaIds.distinct().forEach { addAll(chaptersOf(requireVisibleManga(it, visibility))) }
        }.distinctBy { it.id }
        // The same selection SetReadStatus makes: only chapters whose state changes.
        val changing = chapters.filter { if (request.read) !it.read else it.read || it.lastPageRead > 0 }
        if (changing.isNotEmpty()) {
            val result = setReadStatus.await(request.read, *changing.toTypedArray())
            if (result is SetReadStatus.Result.InternalError) {
                throw LinkErrors.internal(result.error.message ?: "Could not change the read state")
            }
        }
        ReadStateChangeResponse(changing.map { ChapterReadStateDto(it.id, it.read, it.lastPageRead.toInt()) })
    }

    override suspend fun restoreReadState(request: RestoreReadStateRequest): ReadStateChangeResponse =
        withIOContext {
            val visibility = visibility()
            val current = request.entries.map { requireVisibleChapter(it.chapterId, visibility).second }
            updateChapter.awaitAll(
                request.entries.map {
                    ChapterUpdate(id = it.chapterId, read = it.read, lastPageRead = it.lastPageRead.toLong())
                },
            )
            ReadStateChangeResponse(current.map { ChapterReadStateDto(it.id, it.read, it.lastPageRead.toInt()) })
        }

    override suspend fun pages(chapterId: Long): PagesResponse = withIOContext {
        val (manga, chapter) = requireVisibleChapter(chapterId, visibility())
        val count = try {
            images.pageCount(manga, chapter)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw LinkErrors.fromSourceFailure(e, sourceManager.getOrStub(manga.source).name)
        }
        val readingOrder = chaptersOf(manga).sortedWith(getChapterSort(manga, sortDescending = false))
        val position = readingOrder.indexOfFirst { it.id == chapter.id }
        PagesResponse(
            chapterId = chapter.id,
            mangaId = manga.id,
            chapterName = chapter.name,
            pages = (0..<count).map { PageDto(index = it, url = pageUrlOf(chapter.id, it)) },
            startPage = startPageOf(chapter).coerceAtMost((count - 1).coerceAtLeast(0)),
            prevChapterId = readingOrder.getOrNull(position - 1)?.id?.takeIf { position > 0 },
            nextChapterId = readingOrder.getOrNull(position + 1)?.id?.takeIf { position >= 0 },
            incognito = getIncognitoState.await(manga.source),
        )
    }

    override suspend fun saveProgress(chapterId: Long, request: ProgressRequest, deviceId: String): ProgressResponse =
        withIOContext {
            if (request.page < 0 || request.totalPages < 0) throw LinkErrors.badRequest("Negative page")
            requireVisibleChapter(chapterId, visibility())
            val result = saveReadingProgress.await(
                chapterId = chapterId,
                page = request.page,
                totalPages = request.totalPages,
                finished = request.finished,
                readDurationMs = request.readDurationMs,
            ) ?: throw LinkErrors.notFound()
            if (result.saved) {
                linkEvents.rememberBrowserProgress(result.chapterId, result.page, result.read)
                linkEvents.emit(
                    LinkEvent.ChapterProgress(
                        mangaId = result.mangaId,
                        chapterId = result.chapterId,
                        page = result.page,
                        read = result.read,
                        deviceId = deviceId,
                    ),
                )
            }
            ProgressResponse(saved = result.saved, read = result.read, trackersUpdated = result.trackersUpdated)
        }

    override suspend fun openImage(request: LinkImageRequest): LinkImage? = withIOContext {
        when (request) {
            is LinkImageRequest.Cover -> {
                val manga = try {
                    requireVisibleManga(request.mangaId, visibility())
                } catch (_: LinkApiException) {
                    return@withIOContext null
                }
                sourceCall(manga) { images.openCover(manga) }
            }
            is LinkImageRequest.Page -> {
                val (manga, chapter) = try {
                    requireVisibleChapter(request.chapterId, visibility())
                } catch (_: LinkApiException) {
                    return@withIOContext null
                }
                sourceCall(manga) { images.openPage(manga, chapter, request.index) }
            }
            is LinkImageRequest.SourceIcon -> request.sourceId.toLongOrNull()?.let { images.openSourceIcon(it) }
        }
    }

    // endregion

    // region Downloads

    override suspend fun downloadQueue(): DownloadQueueResponse = withIOContext {
        val visibility = visibility()
        val hidden = hiddenLibraryMangaIds(visibility)
        DownloadQueueResponse(
            running = downloadManager.isRunning,
            // The Miko restriction that holds the queue is decided inside DownloadJob; not exposed yet.
            waitingReason = null,
            items = downloadManager.queueState.value
                .filter { it.manga.id !in hidden }
                .map { download ->
                    DownloadItemDto(
                        chapterId = download.chapter.id,
                        mangaId = download.manga.id,
                        mangaTitle = download.manga.title,
                        chapterName = download.chapter.name,
                        state = downloadStateOf(download.status),
                        progress = download.progress.coerceIn(0, 100),
                        pagesDownloaded = download.pages?.let { download.downloadedImages },
                        totalPages = download.pages?.size,
                    )
                },
        )
    }

    override suspend fun enqueueDownloads(chapterIds: List<Long>): Unit = withIOContext {
        val visibility = visibility()
        chapterIds.distinct()
            .map { requireVisibleChapter(it, visibility) }
            .groupBy({ it.first.id }, { it })
            .forEach { (_, pairs) ->
                downloadManager.downloadChapters(pairs.first().first, pairs.map { it.second })
            }
    }

    override suspend fun pauseDownloads(): Unit = withIOContext { downloadManager.pauseDownloads() }

    /** A manual start, like the queue screen's button (charging/off-peak waived, Wi-Fi never). */
    override suspend fun resumeDownloads(): Unit = withIOContext { downloadManager.startDownloads(force = true) }

    override suspend fun cancelDownloads(chapterIds: List<Long>): Unit = withIOContext {
        val ids = chapterIds.toSet()
        val downloads = downloadManager.queueState.value.filter { it.chapter.id in ids }
        if (downloads.isNotEmpty()) downloadManager.cancelQueuedDownloads(downloads)
    }

    // endregion

    // region Helpers

    private suspend fun visibility(): LinkLibraryVisibility =
        LinkLibraryVisibility(linkPreferences.showHiddenCategories().get(), getCategories.await())

    /** The title, or 404 when it does not exist or the hidden-categories rule hides it. */
    private suspend fun requireVisibleManga(mangaId: Long, visibility: LinkLibraryVisibility): Manga {
        val manga = getManga.await(mangaId) ?: throw LinkErrors.notFound()
        if (manga.favorite && !visibility.showHidden) {
            val categoryIds = getCategories.await(manga.id).map { it.id }
            if (!visibility.isMangaVisible(favorite = true, categoryIds = categoryIds)) throw LinkErrors.notFound()
        }
        return manga
    }

    /** The chapter and the title that owns it (for a merged title: the member it comes from). */
    private suspend fun requireVisibleChapter(
        chapterId: Long,
        visibility: LinkLibraryVisibility,
    ): Pair<Manga, Chapter> {
        val chapter = getChapter.await(chapterId) ?: throw LinkErrors.notFound()
        val manga = requireVisibleManga(chapter.mangaId, visibility)
        return manga to chapter
    }

    private fun requireValidCategories(categoryIds: Collection<Long>, visibility: LinkLibraryVisibility) {
        if (!visibility.areRequestCategoriesValid(categoryIds)) throw LinkErrors.notFound("Unknown category")
    }

    /** Every chapter of [manga], unfiltered; a merged title lists its members' chapters. */
    private suspend fun chaptersOf(manga: Manga): List<Chapter> = if (manga.source == MERGED_SOURCE_ID) {
        getMergedChaptersByMangaId.await(manga.id, applyFilter = false)
    } else {
        getChaptersByMangaId.await(manga.id, applyFilter = false)
    }

    /**
     * What `MangaScreenModel` does when a title opens: details from the source when the title is
     * not initialised, chapters when it has none, in one `UpdateMangaFromRemote` call. A refresh
     * asks for them regardless, as the phone's refresh does (`manualFetch`). One fetch per title at
     * a time (the web asks for details and chapters together), and an automatic fetch that just
     * failed is not retried for [AUTO_FETCH_RETRY_MS]. Emits `manga.changed` after a fetch.
     *
     * @return the title as stored after the fetch (or before it, when it failed and
     *   [throwOnError] is false).
     */
    private suspend fun syncWithSource(
        manga: Manga,
        refreshDetails: Boolean,
        refreshChapters: Boolean,
        throwOnError: Boolean,
    ): Manga = fetchLocks.getOrPut(manga.id) { Mutex() }.withLock {
        val current = getManga.await(manga.id) ?: manga
        val failedAt = recentFetchFailures[manga.id]
        val plan = sourceFetchPlan(
            initialized = current.initialized,
            hasChapters = chaptersOf(current).isNotEmpty(),
            refreshDetails = refreshDetails,
            refreshChapters = refreshChapters,
            recentlyFailed = failedAt != null && System.currentTimeMillis() - failedAt < AUTO_FETCH_RETRY_MS,
        ) ?: return@withLock current

        val error = updateMangaFromRemote(
            manga = current,
            fetchDetails = plan.details,
            fetchChapters = plan.chapters,
            manualFetch = plan.manual,
        ).exceptionOrNull()
        if (error != null) {
            recentFetchFailures[manga.id] = System.currentTimeMillis()
            if (throwOnError) throw LinkErrors.fromSourceFailure(error, sourceManager.getOrStub(current.source).name)
            logcat(LogPriority.WARN, error) { "Link: could not fetch ${current.ogTitle} from its source" }
            return@withLock current
        }
        recentFetchFailures.remove(manga.id)
        linkEvents.emit(LinkEvent.MangaChanged(manga.id))
        getManga.await(manga.id) ?: current
    }

    private suspend fun <T> sourceCall(manga: Manga, block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw LinkErrors.fromSourceFailure(e, sourceManager.getOrStub(manga.source).name)
    }

    private fun phoneModel(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
        val model = Build.MODEL.orEmpty()
        return if (model.startsWith(manufacturer, ignoreCase = true)) model else "$manufacturer $model".trim()
    }

    /** The phone's default category for a new title ("ask" and "Default" both mean none). */
    private suspend fun defaultCategoryIds(): List<Long> {
        val id = libraryPreferences.defaultCategory().get().toLong()
        if (id <= 0) return emptyList()
        return listOfNotNull(getCategories.await().firstOrNull { it.id == id && !it.isSystemCategory }?.id)
    }

    /** Same list the phone's DuplicateMangaDialog shows, minus titles hidden from the web. */
    private suspend fun duplicatesOf(manga: Manga, visibility: LinkLibraryVisibility): List<DuplicateDto> {
        val found = duplicateMemo.getOrCompute(manga.id) { getDuplicateLibraryManga(manga) }
            .filter { it.manga.id != manga.id }
        if (found.isEmpty()) return emptyList()
        // The event stream's snapshot (at most a debounce old) instead of running the library view again.
        val library = (linkEvents.latestLibrary ?: getLibraryManga.await()).associateBy { it.id }
            .takeIf { snapshot -> found.all { it.manga.id in snapshot } }
            ?: getLibraryManga.await().associateBy { it.id }
        return found.mapNotNull { duplicate ->
            val entry = library[duplicate.manga.id] ?: return@mapNotNull null
            if (!visibility.isMangaVisible(favorite = true, categoryIds = entry.categories)) return@mapNotNull null
            DuplicateDto(
                manga = toLibraryDto(entry, visibility),
                kind = if (PossibleDuplicates.isSimilarOnly(manga.title, duplicate.manga.title)) {
                    DuplicateKind.POSSIBLE
                } else {
                    DuplicateKind.EXACT
                },
            )
        }
    }

    /** Visible categories in the phone's order; "Default" only when it has titles. */
    private fun visibleCategoryDtos(
        categories: List<Category>,
        visibility: LinkLibraryVisibility,
        visibleLibrary: List<LibraryManga>,
    ): List<CategoryDto> {
        val counts = HashMap<Long, Int>()
        visibleLibrary.forEach { item -> item.categories.distinct().forEach { counts[it] = (counts[it] ?: 0) + 1 } }
        return categories
            .sortedBy { it.order }
            .filter { visibility.isCategoryVisible(it.id) }
            .filter { !it.isSystemCategory || (counts[it.id] ?: 0) > 0 }
            .map { it.toLinkDto(mangaCount = counts[it.id] ?: 0) }
    }

    private suspend fun toLibraryDto(item: LibraryManga, visibility: LinkLibraryVisibility) = item.toLinkDto(
        sourceName = sourceManager.getOrStub(item.manga.source).name,
        visibleCategoryIds = visibility.visibleCategoryIds(item.categories.distinct()),
        downloadedCount = downloadManager.getDownloadCount(item.manga),
        nextChapterId = nextChapterId(item),
    )

    private suspend fun nextChapterId(item: LibraryManga): Long? {
        if (item.unreadCount <= 0L) return null
        val key = listOf(item.readCount, item.totalChapters, item.lastRead, item.manga.chapterFlags)
        nextChapterCache[item.id]?.let { (cachedKey, id) -> if (cachedKey == key) return id }
        val id = nextUnreadChapterId(
            chaptersOf(item.manga).sortedWith(getChapterSort(item.manga, sortDescending = false)),
        )
        nextChapterCache[item.id] = key to id
        return id
    }

    private suspend fun hiddenLibraryMangaIds(visibility: LinkLibraryVisibility): Set<Long> {
        if (visibility.showHidden) return emptySet()
        return getLibraryManga.await()
            .filterNot { visibility.isMangaVisible(favorite = true, categoryIds = it.categories) }
            .mapTo(mutableSetOf()) { it.id }
    }

    /** Visible categories of each title before a change, in the shape the restore call takes. */
    private suspend fun previousCategories(
        mangaIds: List<Long>,
        visibility: LinkLibraryVisibility,
    ): List<MangaCategoriesDto> = mangaIds.distinct().map { id ->
        requireVisibleManga(id, visibility)
        MangaCategoriesDto(
            mangaId = id,
            categoryIds = visibility.visibleCategoryIds(getCategories.await(id).map { it.id }),
        )
    }

    /**
     * "Exactly these visible categories", keeping the hidden ones: add the wanted, remove every
     * other visible category. With hidden categories shown this is a plain replace.
     */
    private fun visibleReplace(wanted: List<Long>, visibility: LinkLibraryVisibility): CategoryAssignment =
        CategoryAssignment.Delta(add = wanted, remove = (visibility.visibleUserCategoryIds - wanted.toSet()).toList())

    private suspend fun applyCategories(mangaIds: List<Long>, assignment: CategoryAssignment) {
        if (mangaIds.isEmpty()) return
        libraryActions.setCategories(mangaIds.distinct(), assignment, ActionOrigin.LIBRARY)
            ?: throw LinkErrors.internal("Could not change categories")
    }

    private fun migrationFlagOf(flag: MigrationFlagDto): MigrationFlag = when (flag) {
        MigrationFlagDto.CHAPTERS -> MigrationFlag.CHAPTER
        MigrationFlagDto.CATEGORIES -> MigrationFlag.CATEGORY
        MigrationFlagDto.TRACKS -> MigrationFlag.TRACK
        MigrationFlagDto.CUSTOM_COVER -> MigrationFlag.CUSTOM_COVER
        MigrationFlagDto.NOTES -> MigrationFlag.NOTES
        MigrationFlagDto.REMOVE_DOWNLOAD -> MigrationFlag.REMOVE_DOWNLOAD
    }

    // endregion

    private companion object {
        const val EVENTS_STOP_TIMEOUT_MS = 5_000L
        const val AUTO_FETCH_RETRY_MS = 60_000L
        const val DUPLICATE_MEMO_MS = 15_000L
    }
}

/** What to ask the source for; see [sourceFetchPlan]. */
internal data class SourceFetchPlan(val details: Boolean, val chapters: Boolean, val manual: Boolean)

/**
 * `MangaScreenModel`'s rule when a title opens: details when it is not initialised, chapters when
 * it has none; a refresh asks for its part regardless and counts as a manual fetch. Null when
 * nothing is needed, or when an automatic fetch failed a moment ago.
 */
internal fun sourceFetchPlan(
    initialized: Boolean,
    hasChapters: Boolean,
    refreshDetails: Boolean,
    refreshChapters: Boolean,
    recentlyFailed: Boolean,
): SourceFetchPlan? {
    val manual = refreshDetails || refreshChapters
    val details = refreshDetails || !initialized
    val chapters = refreshChapters || !hasChapters
    if (!details && !chapters) return null
    if (!manual && recentlyFailed) return null
    return SourceFetchPlan(details = details, chapters = chapters, manual = manual)
}

/**
 * The full order of user categories after a reorder from the web: [visibleInNewOrder] fills the
 * slots the visible categories held, hidden ones keep their place.
 */
internal fun mergeCategoryOrder(current: List<Long>, visibleInNewOrder: List<Long>, visible: Set<Long>): List<Long> {
    val queue = ArrayDeque(visibleInNewOrder)
    return current.map { id -> if (id in visible) queue.removeFirst() else id }
}
// MIKO <--
