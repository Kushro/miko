// MIKO --> Link: fakes and a testApplication harness for the server tests.
package tachiyomi.link

import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import tachiyomi.link.api.AddMangaRequest
import tachiyomi.link.api.AddMangaResponse
import tachiyomi.link.api.CategoriesChangeResponse
import tachiyomi.link.api.CategoriesResponse
import tachiyomi.link.api.ChaptersResponse
import tachiyomi.link.api.DownloadQueueResponse
import tachiyomi.link.api.DuplicateCheckResponse
import tachiyomi.link.api.ErrorResponse
import tachiyomi.link.api.LibraryResponse
import tachiyomi.link.api.LinkErrorCode
import tachiyomi.link.api.LinkEvent
import tachiyomi.link.api.LinkScope
import tachiyomi.link.api.MangaDetailDto
import tachiyomi.link.api.MangaStatusDto
import tachiyomi.link.api.MigrateMangaRequest
import tachiyomi.link.api.MigrateMangaResponse
import tachiyomi.link.api.MoveMangaRequest
import tachiyomi.link.api.PagesResponse
import tachiyomi.link.api.PhoneInfoDto
import tachiyomi.link.api.PresetRequest
import tachiyomi.link.api.ProgressRequest
import tachiyomi.link.api.ProgressResponse
import tachiyomi.link.api.ReadStateChangeResponse
import tachiyomi.link.api.ReaderModeDto
import tachiyomi.link.api.RemoveFromLibraryResponse
import tachiyomi.link.api.ReorderCategoriesResponse
import tachiyomi.link.api.RestoreCategoriesRequest
import tachiyomi.link.api.RestoreReadStateRequest
import tachiyomi.link.api.RestoreToLibraryRequest
import tachiyomi.link.api.SearchStatus
import tachiyomi.link.api.SetCategoriesRequest
import tachiyomi.link.api.SetReadRequest
import tachiyomi.link.api.SourceDto
import tachiyomi.link.api.SourceGroupDto
import tachiyomi.link.api.SourceGroupKind
import tachiyomi.link.api.SourceKindDto
import tachiyomi.link.api.SourcePresetDto
import tachiyomi.link.api.SourceSearchResultDto
import tachiyomi.link.api.SourcesResponse
import tachiyomi.link.api.WebSettingsDto
import tachiyomi.link.internal.LinkJson
import tachiyomi.link.internal.LinkRuntime
import tachiyomi.link.internal.LinkTokens
import tachiyomi.link.internal.linkModule
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/** Host the harness answers on (the test client talks to `http://localhost`). */
const val TEST_HOST = "localhost"
const val TEST_ORIGIN = "http://$TEST_HOST"

class FakeClock(var now: Long = 1_700_000_000_000L) {
    fun advanceSeconds(seconds: Int) {
        now += seconds * 1000L
    }
}

class InMemoryPairingStore : LinkPairingStore {
    val state = MutableStateFlow<List<LinkPairedDevice>>(emptyList())
    val touches = CopyOnWriteArrayList<Pair<String, Long>>()

    override val devices: Flow<List<LinkPairedDevice>> = state

    override suspend fun findByTokenHash(tokenHash: String): LinkPairedDevice? =
        state.value.firstOrNull { it.tokenHash == tokenHash }

    override suspend fun add(device: LinkPairedDevice) {
        state.update { it + device }
    }

    override suspend fun revoke(deviceId: String) {
        state.update { list -> list.filterNot { it.id == deviceId } }
    }

    override suspend fun setScope(deviceId: String, scope: LinkScope) {
        state.update { list -> list.map { if (it.id == deviceId) it.copy(scope = scope) else it } }
    }

    override suspend fun touch(deviceId: String, lastSeen: Long) {
        touches += deviceId to lastSeen
        state.update { list -> list.map { if (it.id == deviceId) it.copy(lastSeen = lastSeen) else it } }
    }
}

class ClosingStream(bytes: ByteArray) : ByteArrayInputStream(bytes) {
    val closed = AtomicBoolean(false)
    override fun close() {
        closed.set(true)
        super.close()
    }
}

/** Every operation returns a small fixed answer and records what it was called with. */
class FakeBackend : LinkBackend {
    val eventFlow = MutableSharedFlow<LinkEvent>(extraBufferCapacity = 16)
    val calls = CopyOnWriteArrayList<String>()
    val progressCalls = CopyOnWriteArrayList<Triple<Long, ProgressRequest, String>>()

    /** Overrides for tests; null keeps the default behaviour. */
    var addToLibraryHandler: (suspend (AddMangaRequest) -> AddMangaResponse)? = null
    var libraryHandler: (suspend () -> LibraryResponse)? = null
    var searchHandler: ((String, String) -> Flow<SourceSearchResultDto>)? = null
    var imageHandler: (suspend (LinkImageRequest) -> LinkImage?)? = null
    var sourceList: List<SourceDto> = listOf(source("1"), source("2"), source("3"))

    override val events: Flow<LinkEvent> = eventFlow

    override suspend fun phoneInfo() = PhoneInfoDto(model = "Pixel Test", appVersion = "1.4.0", incognito = false)

    override suspend fun settings() = WebSettingsDto(
        showHiddenCategories = false,
        saveProgress = true,
        updateTrackers = true,
        incognito = false,
        defaultCategoryId = null,
        readerMode = ReaderModeDto.WEBTOON,
        preloadPages = 4,
        showNsfwSources = false,
        autoStopMinutes = 30,
    )

    override suspend fun library(): LibraryResponse {
        calls += "library"
        return libraryHandler?.invoke() ?: LibraryResponse(emptyList(), emptyList(), emptyList(), emptyList())
    }

    override suspend fun categories() = CategoriesResponse(emptyList())

    override suspend fun reorderCategories(categoryIds: List<Long>): ReorderCategoriesResponse {
        calls += "reorderCategories"
        return ReorderCategoriesResponse(categoryIds.reversed())
    }

    override suspend fun sources() = SourcesResponse(
        groups = listOf(SourceGroupDto(SourceGroupKind.BUILT_IN, sourceList)),
        languages = listOf("en"),
        presets = presets.toList(),
    )

    // MIKO --> Link improvements
    val presets = CopyOnWriteArrayList<SourcePresetDto>()
    val searchLimits = CopyOnWriteArrayList<Int>()
    var detailVersion = 0

    override suspend fun createPreset(request: PresetRequest): SourcePresetDto {
        calls += "createPreset:${request.name}"
        if (presets.any { it.name == request.name }) throw presetExists()
        return SourcePresetDto(request.name, request.sourceIds, active = false).also { presets += it }
    }

    override suspend fun updatePreset(name: String, request: PresetRequest): SourcePresetDto {
        calls += "updatePreset:$name"
        val index = presets.indexOfFirst { it.name == name }
        if (index < 0) throw notFoundError()
        if (request.name != name && presets.any { it.name == request.name }) throw presetExists()
        return presets[index].copy(name = request.name, sourceIds = request.sourceIds).also { presets[index] = it }
    }

    override suspend fun deletePreset(name: String) {
        calls += "deletePreset:$name"
        if (!presets.removeIf { it.name == name }) throw notFoundError()
    }

    override fun search(query: String, sourceIds: List<String>?, perSourceLimit: Int): Flow<SourceSearchResultDto> {
        searchLimits += perSourceLimit
        return search(query, sourceIds)
    }
    // MIKO <--

    override fun search(query: String, sourceIds: List<String>?): Flow<SourceSearchResultDto> {
        val ids = sourceIds ?: sourceList.map { it.id }
        return flow {
            ids.forEach { id ->
                val custom = searchHandler
                if (custom != null) {
                    custom(query, id).collect { emit(it) }
                } else {
                    emit(okResult(id))
                }
            }
        }
    }

    override suspend fun searchSource(sourceId: String, query: String, page: Int) = okResult(sourceId, page)

    override suspend fun checkDuplicates(mangaId: Long) =
        DuplicateCheckResponse(inLibrary = false, duplicates = emptyList(), defaultCategoryIds = emptyList())

    override suspend fun addToLibrary(request: AddMangaRequest): AddMangaResponse {
        calls += "addToLibrary"
        return addToLibraryHandler?.invoke(request) ?: AddMangaResponse(request.mangaId, request.categoryIds.orEmpty())
    }

    override suspend fun migrateManga(request: MigrateMangaRequest): MigrateMangaResponse {
        calls += "migrateManga"
        return MigrateMangaResponse(request.toMangaId)
    }

    override suspend fun setCategories(request: SetCategoriesRequest): CategoriesChangeResponse {
        calls += "setCategories"
        return CategoriesChangeResponse(emptyList())
    }

    override suspend fun moveManga(request: MoveMangaRequest): CategoriesChangeResponse {
        calls += "moveManga"
        return CategoriesChangeResponse(emptyList())
    }

    override suspend fun restoreCategories(request: RestoreCategoriesRequest): CategoriesChangeResponse {
        calls += "restoreCategories"
        return CategoriesChangeResponse(emptyList())
    }

    override suspend fun removeFromLibrary(mangaIds: List<Long>): RemoveFromLibraryResponse {
        calls += "removeFromLibrary"
        return RemoveFromLibraryResponse(emptyList())
    }

    override suspend fun restoreToLibrary(request: RestoreToLibraryRequest) {
        calls += "restoreToLibrary"
    }

    override suspend fun mangaDetail(mangaId: Long, refresh: Boolean): MangaDetailDto {
        calls += "mangaDetail:$mangaId:$refresh"
        return MangaDetailDto(
            id = mangaId,
            title = "Title $mangaId v$detailVersion",
            status = MangaStatusDto.ONGOING,
            sourceId = "1",
            sourceName = "Source 1",
            coverUrl = "/img/cover/$mangaId?v=0",
            inLibrary = true,
            categoryIds = emptyList(),
            chapterCount = 0,
            unreadCount = 0,
        )
    }

    override suspend fun chapters(mangaId: Long, refresh: Boolean) = ChaptersResponse(mangaId, emptyList())

    override suspend fun setRead(request: SetReadRequest): ReadStateChangeResponse {
        calls += "setRead"
        return ReadStateChangeResponse(emptyList())
    }

    override suspend fun restoreReadState(request: RestoreReadStateRequest): ReadStateChangeResponse {
        calls += "restoreReadState"
        return ReadStateChangeResponse(emptyList())
    }

    override suspend fun pages(chapterId: Long) = PagesResponse(
        chapterId = chapterId,
        mangaId = 1,
        chapterName = "Chapter",
        pages = emptyList(),
        startPage = 0,
        incognito = false,
    )

    override suspend fun saveProgress(chapterId: Long, request: ProgressRequest, deviceId: String): ProgressResponse {
        progressCalls += Triple(chapterId, request, deviceId)
        return ProgressResponse(saved = true, read = request.finished, trackersUpdated = false)
    }

    override suspend fun openImage(request: LinkImageRequest): LinkImage? {
        imageHandler?.let { return it(request) }
        return null
    }

    override suspend fun downloadQueue() = DownloadQueueResponse(running = false, items = emptyList())

    override suspend fun enqueueDownloads(chapterIds: List<Long>) {
        calls += "enqueueDownloads"
    }

    override suspend fun pauseDownloads() {
        calls += "pauseDownloads"
    }

    override suspend fun resumeDownloads() {
        calls += "resumeDownloads"
    }

    override suspend fun cancelDownloads(chapterIds: List<Long>) {
        calls += "cancelDownloads"
    }

    companion object {
        fun presetExists() = LinkApiException(409, ErrorResponse(LinkErrorCode.PRESET_EXISTS, "Preset exists"))

        fun notFoundError() = LinkApiException(404, ErrorResponse(LinkErrorCode.NOT_FOUND, "Not found"))

        fun source(id: String) = SourceDto(
            id = id,
            name = "Source $id",
            lang = "en",
            kind = SourceKindDto.BUILT_IN,
            nsfw = false,
            pinned = false,
            supportsLatest = true,
        )

        fun okResult(sourceId: String, page: Int = 1) = SourceSearchResultDto(
            sourceId = sourceId,
            sourceName = "Source $sourceId",
            page = page,
            status = SearchStatus.OK,
        )
    }
}

class MapAssets(private val files: Map<String, String>) : LinkAssetSource {
    override fun open(path: String): InputStream? = files[path]?.let { ByteArrayInputStream(it.toByteArray()) }
}

/** Collaborators of one test server. */
class LinkHarness(
    val config: LinkServerConfig,
    val clock: FakeClock = FakeClock(),
) {
    val backend = FakeBackend()
    val store = InMemoryPairingStore()
    val assets = MapAssets(
        mapOf(
            "index.html" to "<!doctype html><title>Miko Link</title>",
            "assets/app-1234.js" to "console.log('miko')",
        ),
    )
    internal val runtime = LinkRuntime(backend, store, config, assets) { clock.now }

    /** Stores a paired device directly and returns its cookie token. */
    suspend fun pairDevice(scope: LinkScope = LinkScope.FULL, id: String = "device-${scope.name}"): String {
        val token = LinkTokens.newToken()
        store.add(
            LinkPairedDevice(
                id = id,
                name = "Test browser",
                tokenHash = LinkTokens.hash(token),
                scope = scope,
                pairedAt = clock.now,
                lastSeen = clock.now,
            ),
        )
        return token
    }
}

fun testConfig(
    bindAddress: String? = "localhost",
    port: Int = 80,
    heartbeatSeconds: Int = 15,
    searchConcurrency: Int = 5,
) = LinkServerConfig(
    port = port,
    bindAddress = bindAddress,
    heartbeatSeconds = heartbeatSeconds,
    searchConcurrency = searchConcurrency,
)

fun linkTest(
    config: LinkServerConfig = testConfig(),
    clock: FakeClock = FakeClock(),
    block: suspend ApplicationTestBuilder.(LinkHarness) -> Unit,
) = testApplication {
    val harness = LinkHarness(config, clock)
    application { linkModule(harness.runtime) }
    // Browsers always send Host; the test engine does not unless asked.
    client = createClient { defaultRequest { header(HttpHeaders.Host, TEST_HOST) } }
    block(harness)
}

fun HttpRequestBuilder.session(token: String) {
    header(HttpHeaders.Cookie, "miko_link=$token")
}

fun HttpRequestBuilder.sameOrigin() {
    header(HttpHeaders.Origin, TEST_ORIGIN)
}

fun HttpRequestBuilder.jsonBody(json: String) {
    contentType(ContentType.Application.Json)
    setBody(json)
}

suspend fun HttpResponse.json(): JsonObject = LinkJson.parseToJsonElement(bodyAsText()).jsonObject
// MIKO <--
