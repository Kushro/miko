// MIKO --> Link: the source list and the search, filtered exactly like global search.
package eu.kanade.tachiyomi.link.backend

import eu.kanade.domain.source.interactor.CreateSourceCategory
import eu.kanade.domain.source.interactor.DeleteSourceCategory
import eu.kanade.domain.source.interactor.RenameSourceCategory
import eu.kanade.domain.source.model.kind
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.ui.browse.source.AdultSourceFilter
import eu.kanade.tachiyomi.ui.browse.source.collapseVariantsBy
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SourceFilter
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.resolveSourceFilter
import eu.kanade.tachiyomi.ui.browse.source.parseVariantChoices
import eu.kanade.tachiyomi.ui.browse.source.preferredVariantLanguages
import eu.kanade.tachiyomi.ui.browse.source.sourceIdsInPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import mihon.domain.manga.model.toDomainManga
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.core.common.util.QuerySanitizer.sanitize
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.link.LinkServerConfig
import tachiyomi.link.api.PresetRequest
import tachiyomi.link.api.SearchMangaDto
import tachiyomi.link.api.SearchStatus
import tachiyomi.link.api.SourceDto
import tachiyomi.link.api.SourceGroupDto
import tachiyomi.link.api.SourceGroupKind
import tachiyomi.link.api.SourcePresetDto
import tachiyomi.link.api.SourceSearchResultDto
import tachiyomi.link.api.SourcesResponse
import tachiyomi.source.kotatsu.KotatsuSource
import kotlin.coroutines.cancellation.CancellationException
import tachiyomi.domain.source.model.Source as DomainSource

/**
 * `GET /sources` and the searches. The source set is global search's: visible online sources in an
 * enabled language, not disabled, inside the active source preset when one is set, and past the
 * adult built-in rule ([AdultSourceFilter]). Extensions flagged NSFW are already absent when
 * `show_nsfw_source` is off (the extension loader skips them). Hits are stored with
 * [NetworkToLocalManga] like the app's browse, so they have a manga id.
 */
class LinkSearch(
    private val sourceManager: SourceManager,
    private val sourcePreferences: SourcePreferences,
    private val extensionManager: ExtensionManager,
    private val networkToLocalManga: NetworkToLocalManga,
    private val createSourceCategory: CreateSourceCategory,
    private val renameSourceCategory: RenameSourceCategory,
    private val deleteSourceCategory: DeleteSourceCategory,
    /** Sources searched at once, like global search (`LinkServerConfig.searchConcurrency`). */
    private val concurrency: Int = LinkServerConfig().searchConcurrency,
    private val cache: LinkSearchCache = LinkSearchCache(),
) {

    /** Preset writes read-modify-write two preferences; one at a time. */
    private val presetMutex = Mutex()

    /**
     * Every source the web may see and search, whatever preset is active: online, in an enabled
     * language, not disabled, past the adult built-in rule. Pinned first, then by name and language.
     */
    fun webSources(): List<CatalogueSource> {
        val enabledLanguages = sourcePreferences.enabledLanguages().get()
        val disabledSources = sourcePreferences.disabledSources().get()
        val pinnedSources = sourcePreferences.pinnedSources().get()
        val adultFilter = AdultSourceFilter.current(sourcePreferences, sourceManager)
        return sourceManager.getVisibleOnlineSources()
            .asSequence()
            .filter { it.lang in enabledLanguages && "${it.id}" !in disabledSources }
            .filter { adultFilter.isVisible(it.id) }
            .sortedWith(
                compareBy(
                    { "${it.id}" !in pinnedSources },
                    { "${it.name.lowercase()} (${it.lang})" },
                ),
            )
            .toList()
    }

    /** [webSources] inside the active preset: what the phone's Sources tab and global search start from. */
    fun visibleSources(): List<CatalogueSource> {
        val activePreset = sourcePreferences.activeSourcePreset().get()
        if (activePreset.isEmpty()) return webSources()
        val inPreset = sourceIdsInPreset(sourcePreferences.sourcesTabSourcesInCategories().get(), activePreset)
        return webSources().filter { it.id in inPreset }
    }

    /**
     * What the phone's global search would search right now (`GlobalSearchScreenModel`): the filter
     * it starts with ([effectiveSearchFilter] over `global_search_pinned_toggle_state`, the active
     * preset and the pins), applied like its chips, then one source per multi-language site as the
     * Sources tab shows it.
     */
    fun defaultSearchSources(): List<CatalogueSource> {
        val visible = visibleSources()
        val pinned = sourcePreferences.pinnedSources().get()
        val savedFilter = sourcePreferences.globalSearchPinnedState()
        val filter = effectiveSearchFilter(
            saved = savedFilter.get().takeIf { savedFilter.isSet() },
            activePreset = sourcePreferences.activeSourcePreset().get(),
            presets = sourcePreferences.sourcesTabCategories().get(),
            hasPinnedSources = visible.any { "${it.id}" in pinned },
        )
        val scope = when (filter) {
            SourceFilter.All -> visible
            SourceFilter.PinnedOnly -> visible.filter { "${it.id}" in pinned }
            // A preset chip replaces the active-preset restriction, as SearchScreenModel.sourcesInPreset does.
            is SourceFilter.Preset -> sourcesInPreset(filter.name)
        }
        return collapseVariantsBy(
            items = scope,
            toVariant = { source ->
                DomainSource(source.id, source.lang, source.name, supportsLatest = false, isStub = false) to source.kind
            },
            preferredLangs = preferredVariantLanguages(),
            chosen = parseVariantChoices(sourcePreferences.sourceVariantChoices().get()),
        )
    }

    /** Sources of [preset] in an enabled language and not disabled, in global search's order. */
    private fun sourcesInPreset(preset: String): List<CatalogueSource> {
        val enabledLanguages = sourcePreferences.enabledLanguages().get()
        val disabledSources = sourcePreferences.disabledSources().get()
        val pinnedSources = sourcePreferences.pinnedSources().get()
        val inPreset = sourceIdsInPreset(sourcePreferences.sourcesTabSourcesInCategories().get(), preset)
        return sourceManager.getVisibleOnlineSources()
            .filter { it.lang in enabledLanguages && "${it.id}" !in disabledSources && it.id in inPreset }
            .sortedWith(
                compareBy(
                    { "${it.id}" !in pinnedSources },
                    { "${it.name.lowercase()} (${it.lang})" },
                ),
            )
    }

    /** Every source the web may search: all listed ones plus a preset chip's scope. */
    private fun searchableSources(): List<CatalogueSource> =
        (webSources() + defaultSearchSources()).distinctBy { it.id }

    /**
     * Every web source, whatever preset is active, so the web can pick one source or build a new
     * group; the phone's own scope stays the default of `GET /search`. [SourcesResponse.presets]
     * lists the phone's groups with their web-visible members and the active one.
     */
    fun sources(): SourcesResponse {
        val pinned = sourcePreferences.pinnedSources().get()
        val installed = extensionManager.installedExtensionsFlow.value
        val web = webSources()
        val dtos = web.mapNotNull { source ->
            val kind = sourceKindDtoOf(source.kind) ?: return@mapNotNull null
            val nsfw = (source as? KotatsuSource)?.isNsfw
                ?: installed.any { ext -> ext.isNsfw && ext.sources.any { it.id == source.id } }
            SourceDto(
                id = source.id.toString(),
                name = source.name,
                lang = source.lang,
                kind = kind,
                nsfw = nsfw,
                pinned = "${source.id}" in pinned,
                supportsLatest = source.supportsLatest,
                iconUrl = sourceIconUrlOf(source.id),
            )
        }
        val groups = listOf(SourceGroupKind.BUILT_IN, SourceGroupKind.EXTENSIONS).mapNotNull { group ->
            dtos.filter { sourceGroupOf(it.kind) == group }
                .takeIf { it.isNotEmpty() }
                ?.let { SourceGroupDto(kind = group, sources = it) }
        }
        return SourcesResponse(
            groups = groups,
            languages = sourcePreferences.enabledLanguages().get().sorted(),
            presets = presetDtos(web.map { it.id }),
        )
    }

    // region Presets

    private fun presetDtos(webIds: List<Long>) = LinkPresets.toDtos(
        presets = sourcePreferences.sourcesTabCategories().get(),
        membership = sourcePreferences.sourcesTabSourcesInCategories().get(),
        activePreset = sourcePreferences.activeSourcePreset().get(),
        visibleIds = webIds,
    )

    private fun presetDto(name: String): SourcePresetDto =
        presetDtos(webSources().map { it.id }).firstOrNull { it.name == name } ?: throw LinkErrors.notFound()

    /** `POST /presets`, as the phone's "New group" plus "Add to group" (CreateSourceCategory). */
    suspend fun createPreset(request: PresetRequest): SourcePresetDto = presetMutex.withLock {
        val name = validPresetName(request.name)
        val members = requestedMembers(request.sourceIds)
        if (name in sourcePreferences.sourcesTabCategories().get()) throw LinkErrors.presetExists(name)
        if (createSourceCategory.await(name) is CreateSourceCategory.Result.InvalidName) {
            throw LinkErrors.badRequest("Invalid group name")
        }
        writeMembers(name, members)
        presetDto(name)
    }

    /** `PUT /presets/{name}`: RenameSourceCategory (which also moves the active and search presets), then members. */
    suspend fun updatePreset(name: String, request: PresetRequest): SourcePresetDto = presetMutex.withLock {
        val presets = sourcePreferences.sourcesTabCategories().get()
        if (name !in presets) throw LinkErrors.notFound("Unknown group")
        val newName = validPresetName(request.name)
        val members = requestedMembers(request.sourceIds)
        if (newName != name) {
            if (newName in presets) throw LinkErrors.presetExists(newName)
            if (renameSourceCategory.await(name, newName) is CreateSourceCategory.Result.InvalidName) {
                throw LinkErrors.badRequest("Invalid group name")
            }
        }
        writeMembers(newName, members)
        presetDto(newName)
    }

    /** `DELETE /presets/{name}`: DeleteSourceCategory, which clears the active preset if it was this one. */
    suspend fun deletePreset(name: String): Unit = presetMutex.withLock {
        if (name !in sourcePreferences.sourcesTabCategories().get()) throw LinkErrors.notFound("Unknown group")
        deleteSourceCategory.await(name)
    }

    private fun validPresetName(raw: String): String {
        val name = raw.trim()
        LinkPresets.invalidNameReason(name)?.let { throw LinkErrors.badRequest(it) }
        return name
    }

    /** The requested members; 400 when empty or when one is not a web source. */
    private fun requestedMembers(sourceIds: List<String>): Set<Long> {
        if (sourceIds.isEmpty()) throw LinkErrors.badRequest("A group needs at least one source")
        val webIds = webSources().mapTo(mutableSetOf()) { it.id }
        return sourceIds.mapTo(mutableSetOf()) { raw ->
            raw.toLongOrNull()?.takeIf { it in webIds } ?: throw LinkErrors.badRequest("Unknown source $raw")
        }
    }

    /** The web-visible members of [preset] become [members]; the others are kept. */
    private fun writeMembers(preset: String, members: Set<Long>) {
        val webIds = webSources().mapTo(mutableSetOf()) { it.id }
        sourcePreferences.sourcesTabSourcesInCategories().getAndSet { membership ->
            LinkPresets.replaceVisibleMembers(membership, preset, members, webIds)
        }
    }

    // endregion

    /**
     * Page 1 of each of [sourceIds], one result per source as it finishes. Without [sourceIds] the
     * scope is [defaultSearchSources]: exactly what the phone's global search would search.
     */
    fun search(
        query: String,
        sourceIds: List<String>?,
        perSourceLimit: Int = Int.MAX_VALUE,
    ): Flow<SourceSearchResultDto> = channelFlow {
        val wanted = sourceIds?.mapNotNullTo(mutableSetOf()) { it.toLongOrNull() }
        val sources = if (wanted == null) {
            defaultSearchSources()
        } else {
            searchableSources().filter { it.id in wanted }
        }
        val permits = Semaphore(concurrency.coerceAtLeast(1))
        sources.forEach { source ->
            launch {
                val result = permits.withPermit {
                    try {
                        searchPage(source, query, 1, perSourceLimit)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        val failure = LinkErrors.fromSourceFailure(e, source.name)
                        SourceSearchResultDto(
                            sourceId = source.id.toString(),
                            sourceName = source.name,
                            page = 1,
                            status = if (failure.isChallenge) SearchStatus.CHALLENGE else SearchStatus.ERROR,
                            error = failure.body.message,
                        )
                    }
                }
                send(result)
            }
        }
    }.flowOn(Dispatchers.IO)

    /** One page of one visible source; failures are [tachiyomi.link.LinkApiException] (404/502/503). */
    suspend fun searchSource(sourceId: String, query: String, page: Int): SourceSearchResultDto {
        val id = sourceId.toLongOrNull() ?: throw LinkErrors.notFound("Unknown source")
        val source = searchableSources().firstOrNull { it.id == id } ?: throw LinkErrors.notFound("Unknown source")
        return try {
            searchPage(source, query, page.coerceAtLeast(1), Int.MAX_VALUE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw LinkErrors.fromSourceFailure(e, source.name)
        }
    }

    /**
     * One page of one source with the source's own client. The network page is cached for
     * [LinkSearchCache.DEFAULT_TTL_MS]; only the [limit] hits sent are stored as manga rows, in one
     * transaction (`NetworkToLocalManga` batches the list). A cached page stores without
     * overwriting (`updateInfo = false`), which also reads back the current library state.
     */
    private suspend fun searchPage(
        source: CatalogueSource,
        query: String,
        page: Int,
        limit: Int,
    ): SourceSearchResultDto =
        withIOContext {
            val cached = cache.get(source.id, query, page)
            val result = cached ?: source.getSearchManga(page, query.sanitize(), source.getFilterList()).let {
                LinkSearchCache.Page(
                    manga = it.mangas.map { manga -> manga.toDomainManga(source.id) }.distinctBy { manga -> manga.url },
                    hasNextPage = it.hasNextPage,
                ).also { fresh -> cache.put(source.id, query, page, fresh) }
            }
            val hits = result.manga.take(limit.coerceAtLeast(0))
            val titles = if (hits.isEmpty()) emptyList() else networkToLocalManga(hits, updateInfo = cached == null)
            SourceSearchResultDto(
                sourceId = source.id.toString(),
                sourceName = source.name,
                page = page,
                status = SearchStatus.OK,
                manga = titles.map { manga ->
                    SearchMangaDto(
                        mangaId = manga.id,
                        sourceId = source.id.toString(),
                        title = manga.title,
                        coverUrl = coverUrlOf(manga.id, manga.coverLastModified),
                        author = manga.author?.takeIf { it.isNotBlank() },
                        inLibrary = manga.favorite,
                    )
                },
                hasNextPage = result.hasNextPage,
            )
        }
}
/**
 * The filter the phone's global search starts with: `resolveSourceFilter` (saved choice, else the
 * active preset, else the pins, else all) plus the two corrections the screen makes when it opens:
 * a saved preset that no longer exists reads as All, and "pinned only" with nothing pinned reads as
 * All (`shouldPinnedSourcesHidden`). Nothing is written back.
 */
internal fun effectiveSearchFilter(
    saved: SourceFilter?,
    activePreset: String,
    presets: Collection<String>,
    hasPinnedSources: Boolean,
): SourceFilter {
    val filter = resolveSourceFilter(saved, activePreset, presets, hasPinnedSources)
    return when {
        filter is SourceFilter.Preset && filter.name !in presets -> SourceFilter.All
        filter == SourceFilter.PinnedOnly && !hasPinnedSources -> SourceFilter.All
        else -> filter
    }
}
// MIKO <--
