// MIKO --> Link: the Ktor module — every endpoint of docs/features/link/api.md.
package tachiyomi.link.internal

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytesWriter
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.utils.io.writeStringUtf8
import tachiyomi.link.LinkPairedDevice
import tachiyomi.link.api.AddMangaRequest
import tachiyomi.link.api.ChapterIdsRequest
import tachiyomi.link.api.DuplicateCheckRequest
import tachiyomi.link.api.MigrateMangaRequest
import tachiyomi.link.api.MoveMangaRequest
import tachiyomi.link.api.OkResponse
import tachiyomi.link.api.PairRequest
import tachiyomi.link.api.PresetRequest
import tachiyomi.link.api.ProgressRequest
import tachiyomi.link.api.RemoveFromLibraryRequest
import tachiyomi.link.api.ReorderCategoriesRequest
import tachiyomi.link.api.RestoreCategoriesRequest
import tachiyomi.link.api.RestoreReadStateRequest
import tachiyomi.link.api.RestoreToLibraryRequest
import tachiyomi.link.api.SessionResponse
import tachiyomi.link.api.SetCategoriesRequest
import tachiyomi.link.api.SetReadRequest
import tachiyomi.link.api.SourceSearchResultDto

private const val MAX_QUERY_LENGTH = 256
private const val MAX_DEVICE_NAME = 64
private const val MAX_FRAME_BYTES = 64L * 1024

/** Installs StatusPages, WebSockets, the guard and every route on [runtime]. */
internal fun Application.linkModule(runtime: LinkRuntime) {
    install(StatusPages) { linkErrors() }
    install(WebSockets) {
        pingPeriodMillis = runtime.config.heartbeatSeconds * 1000L
        timeoutMillis = runtime.config.heartbeatSeconds * 2000L + 5_000L
        maxFrameSize = MAX_FRAME_BYTES
        masking = false
    }
    install(linkGuard(runtime))
    routing {
        route(API_PREFIX) {
            apiRoutes(runtime)
            webSocket("/ws") { eventSocket(runtime) }
            route("{...}") { handle { throw notFound("Unknown endpoint") } }
        }
        route(IMG_PREFIX) {
            imageRoutes(runtime)
        }
        staticRoutes(runtime)
    }
}

private fun Route.apiRoutes(rt: LinkRuntime) {
    val backend = rt.backend

    // Pairing and session
    post("/pair") { pair(rt, call) }
    get("/session") {
        call.respondJson(sessionOf(call.device, rt))
    }
    delete("/session") {
        rt.pairingStore.revoke(call.device.id)
        call.response.headers.append(HttpHeaders.SetCookie, clearedSessionCookie())
        call.respondJson(OkResponse())
    }

    // Settings, library and categories
    get("/settings") { call.respondJson(backend.settings()) }
    // MIKO --> Link improvements: conditional GETs (weak ETag / 304) on the polled reads.
    get("/library") { call.respondJsonConditional(backend.library()) }
    get("/categories") { call.respondJsonConditional(backend.categories()) }
    // MIKO <--
    put("/categories/order") {
        call.requireFull()
        val request = call.receiveJson<ReorderCategoriesRequest>()
        checkIds(request.categoryIds)
        call.respondJson(backend.reorderCategories(request.categoryIds))
    }

    // Sources and search
    // MIKO --> Link improvements
    get("/sources") { call.respondJsonConditional(backend.sources()) }
    post("/presets") {
        call.requireFull()
        val request = call.receiveJson<PresetRequest>().validated()
        call.respondJson(backend.createPreset(request), HttpStatusCode.Created)
    }
    put("/presets/{name}") {
        call.requireFull()
        val name = call.presetNameParam()
        val request = call.receiveJson<PresetRequest>().validated()
        call.respondJson(backend.updatePreset(name, request))
    }
    delete("/presets/{name}") {
        call.requireFull()
        backend.deletePreset(call.presetNameParam())
        call.respond(HttpStatusCode.NoContent)
    }
    // MIKO <--
    get("/search") { searchStream(rt, call) }
    get("/sources/{sourceId}/search") {
        val sourceId = call.parameters["sourceId"]?.takeIf { it.isNotBlank() } ?: throw badRequest("Missing source")
        val query = call.queryParam()
        val page = call.parameters["page"]?.let { it.toIntOrNull() ?: throw badRequest("Bad page") } ?: 1
        if (page < 1) throw badRequest("Bad page")
        call.respondJson(backend.searchSource(sourceId, query, page))
    }

    // Adding, duplicates and migration
    post("/manga/check") {
        val request = call.receiveJson<DuplicateCheckRequest>()
        call.respondJson(backend.checkDuplicates(request.mangaId))
    }
    post("/manga") {
        call.requireFull()
        val request = call.receiveJson<AddMangaRequest>()
        request.categoryIds?.let(::checkIds)
        call.respondJson(backend.addToLibrary(request), HttpStatusCode.Created)
    }
    post("/manga/migrate") {
        call.requireFull()
        val request = call.receiveJson<MigrateMangaRequest>()
        call.respondJson(backend.migrateManga(request))
    }

    // Bulk library edits
    put("/library/categories") {
        call.requireFull()
        val request = call.receiveJson<SetCategoriesRequest>()
        checkIds(request.mangaIds)
        checkIds(request.categoryIds)
        call.respondJson(backend.setCategories(request))
    }
    post("/library/move") {
        call.requireFull()
        val request = call.receiveJson<MoveMangaRequest>()
        checkIds(request.mangaIds)
        checkIds(request.addCategoryIds)
        checkIds(request.removeCategoryIds)
        call.respondJson(backend.moveManga(request))
    }
    put("/library/categories/restore") {
        call.requireFull()
        val request = call.receiveJson<RestoreCategoriesRequest>()
        checkSize(request.entries.size)
        call.respondJson(backend.restoreCategories(request))
    }
    post("/library/remove") {
        call.requireFull()
        val request = call.receiveJson<RemoveFromLibraryRequest>()
        checkIds(request.mangaIds)
        call.respondJson(backend.removeFromLibrary(request.mangaIds))
    }
    post("/library/restore") {
        call.requireFull()
        val request = call.receiveJson<RestoreToLibraryRequest>()
        checkSize(request.entries.size)
        backend.restoreToLibrary(request)
        call.respondJson(OkResponse())
    }
    post("/chapters/read") {
        call.requireFull()
        val request = call.receiveJson<SetReadRequest>()
        checkIds(request.chapterIds)
        checkIds(request.mangaIds)
        call.respondJson(backend.setRead(request))
    }
    post("/chapters/read/restore") {
        call.requireFull()
        val request = call.receiveJson<RestoreReadStateRequest>()
        checkSize(request.entries.size)
        call.respondJson(backend.restoreReadState(request))
    }

    // Details, chapters and the reader
    get("/manga/{id}") {
        // MIKO --> Link improvements: conditional
        call.respondJsonConditional(backend.mangaDetail(call.idParam("id"), call.refreshParam()))
        // MIKO <--
    }
    get("/manga/{id}/chapters") {
        // MIKO --> Link improvements: conditional
        call.respondJsonConditional(backend.chapters(call.idParam("id"), call.refreshParam()))
        // MIKO <--
    }
    get("/chapters/{id}/pages") {
        call.respondJson(backend.pages(call.idParam("id")))
    }
    put("/chapters/{id}/progress") {
        val chapterId = call.idParam("id")
        val request = call.receiveJson<ProgressRequest>()
        if (request.totalPages < 1 || request.page < 0 || request.page >= request.totalPages) {
            throw badRequest("Page out of range")
        }
        if (request.readDurationMs < 0) throw badRequest("Negative read duration")
        call.respondJson(backend.saveProgress(chapterId, request, call.device.id))
    }

    // Downloads
    get("/downloads") { call.respondJson(backend.downloadQueue()) }
    post("/downloads") {
        call.requireFull()
        val request = call.receiveJson<ChapterIdsRequest>()
        checkIds(request.chapterIds)
        backend.enqueueDownloads(request.chapterIds)
        call.respondJson(OkResponse())
    }
    post("/downloads/pause") {
        call.requireFull()
        backend.pauseDownloads()
        call.respondJson(OkResponse())
    }
    post("/downloads/resume") {
        call.requireFull()
        backend.resumeDownloads()
        call.respondJson(OkResponse())
    }
    post("/downloads/cancel") {
        call.requireFull()
        val request = call.receiveJson<ChapterIdsRequest>()
        checkIds(request.chapterIds)
        backend.cancelDownloads(request.chapterIds)
        call.respondJson(OkResponse())
    }
}

private suspend fun pair(rt: LinkRuntime, call: ApplicationCall) {
    val request = call.receiveJson<PairRequest>()
    val code = request.code.trim()
    if (code.length != 6 || !code.all { it in '0'..'9' }) throw badRequest("The code has six digits")
    rt.pairing.consume(code)

    val name = request.deviceName
        .filterNot { it.isISOControl() }
        .trim()
        .take(MAX_DEVICE_NAME)
        .ifEmpty { "Browser" }
    val token = LinkTokens.newToken()
    val now = rt.clock()
    val device = LinkPairedDevice(
        id = LinkTokens.newDeviceId(),
        name = name,
        tokenHash = LinkTokens.hash(token),
        scope = rt.config.defaultScope,
        pairedAt = now,
        lastSeen = now,
    )
    val phone = rt.backend.phoneInfo()
    rt.pairingStore.add(device)
    rt.markActivity()
    call.response.headers.append(HttpHeaders.SetCookie, sessionCookie(token))
    call.respondJson(
        SessionResponse(
            deviceId = device.id,
            deviceName = device.name,
            scope = device.scope,
            pairedAt = device.pairedAt,
            phone = phone,
        ),
    )
}

private suspend fun sessionOf(device: LinkPairedDevice, rt: LinkRuntime) = SessionResponse(
    deviceId = device.id,
    deviceName = device.name,
    scope = device.scope,
    pairedAt = device.pairedAt,
    phone = rt.backend.phoneInfo(),
)

/** `GET /search`: one NDJSON line per source as each finishes; cancelled when the client goes. */
private suspend fun searchStream(rt: LinkRuntime, call: ApplicationCall) {
    val query = call.queryParam()
    val requested = call.parameters["sources"]
        ?.split(',')
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        ?.distinct()
        .orEmpty()
    val sourceIds: List<String>
    val names: Map<String, String>
    if (requested.isEmpty()) {
        val all = rt.backend.sources().groups.flatMap { it.sources }
        sourceIds = all.map { it.id }.distinct()
        names = all.associate { it.id to it.name }
    } else {
        sourceIds = requested
        names = emptyMap()
    }
    checkSize(sourceIds.size)
    // MIKO --> Link improvements: per-source hit cap, per-source timeout, headers sent at once.
    val perSourceLimit = call.perSourceLimitParam()

    val results = searchFlow(
        backend = rt.backend,
        query = query,
        sourceIds = sourceIds,
        names = names,
        concurrency = rt.config.searchConcurrency,
        perSourceLimit = perSourceLimit,
        timeoutMs = rt.config.sourceTimeoutSeconds.coerceAtLeast(1) * 1000L,
    )
    call.response.headers.append(HttpHeaders.CacheControl, "no-store")
    call.response.headers.append("X-Content-Type-Options", "nosniff")
    call.respondBytesWriter(contentType = NdJson, status = HttpStatusCode.OK) {
        // Commit the headers now so the browser's fetch resolves before the first source answers.
        flush()
        // MIKO <--
        results.collect { result ->
            writeStringUtf8(LinkJson.encodeToString(SourceSearchResultDto.serializer(), result) + "\n")
            flush()
        }
    }
}

private fun ApplicationCall.queryParam(): String {
    val query = parameters["q"]?.trim().orEmpty()
    if (query.isEmpty()) throw badRequest("Empty query")
    if (query.length > MAX_QUERY_LENGTH) throw badRequest("Query too long")
    return query
}

internal fun ApplicationCall.idParam(name: String): Long =
    parameters[name]?.toLongOrNull() ?: throw badRequest("Bad id")

// MIKO --> Link improvements
internal const val DEFAULT_PER_SOURCE_LIMIT = 20
internal const val MAX_PER_SOURCE_LIMIT = 50
private const val MAX_PRESET_NAME = 64

private fun ApplicationCall.perSourceLimitParam(): Int {
    val raw = parameters["perSourceLimit"] ?: return DEFAULT_PER_SOURCE_LIMIT
    val limit = raw.toIntOrNull() ?: throw badRequest("Bad perSourceLimit")
    if (limit !in 1..MAX_PER_SOURCE_LIMIT) throw badRequest("perSourceLimit must be 1..$MAX_PER_SOURCE_LIMIT")
    return limit
}

private fun ApplicationCall.presetNameParam(): String =
    parameters["name"]?.trim()?.takeIf { it.isNotEmpty() } ?: throw badRequest("Missing preset name")

/** Trimmed name (1..64 chars, no control characters) and a non-empty, de-duplicated id list. */
private fun PresetRequest.validated(): PresetRequest {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) throw badRequest("The preset name is empty")
    if (cleanName.length > MAX_PRESET_NAME || cleanName.any { it.isISOControl() }) {
        throw badRequest("Bad preset name")
    }
    val ids = sourceIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    if (ids.isEmpty()) throw badRequest("A preset needs at least one source")
    checkSize(ids.size)
    return PresetRequest(cleanName, ids)
}
// MIKO <--

private fun ApplicationCall.refreshParam(): Boolean =
    parameters["refresh"]?.equals("true", ignoreCase = true) == true

private fun checkIds(ids: List<Long>) = checkSize(ids.size)

private fun checkSize(size: Int) {
    if (size > MAX_IDS) throw badRequest("Too many ids")
}
// MIKO <--
