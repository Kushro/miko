// MIKO --> Link: the progressive search, the event WebSocket, the image proxy and the web app files.
package tachiyomi.link.internal

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.defaultForFilePath
import io.ktor.http.withCharsetIfNeeded
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respondOutputStream
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import tachiyomi.link.LinkApiException
import tachiyomi.link.LinkBackend
import tachiyomi.link.LinkImageRequest
import tachiyomi.link.api.LinkErrorCode
import tachiyomi.link.api.LinkEvent
import tachiyomi.link.api.SearchStatus
import tachiyomi.link.api.SourceSearchResultDto
import java.io.InputStream

// ---------------------------------------------------------------------------------------------
// Search

/**
 * Page 1 of every source in [sourceIds], at most [concurrency] at once, in completion order. Each
 * source yields at least one line; a failure becomes an `error`/`challenge` line instead of
 * failing the stream, and a source still running after [timeoutMs] becomes an `error` line whose
 * `error` is `timeout`. Hits are cut to [perSourceLimit] and every line carries `elapsedMs`.
 * Cancelling the collector cancels every pending source.
 */
internal fun searchFlow(
    backend: LinkBackend,
    query: String,
    sourceIds: List<String>,
    names: Map<String, String>,
    concurrency: Int,
    // MIKO --> Link improvements
    perSourceLimit: Int = DEFAULT_PER_SOURCE_LIMIT,
    timeoutMs: Long = DEFAULT_SOURCE_TIMEOUT_MS,
    // MIKO <--
): Flow<SourceSearchResultDto> = channelFlow {
    val permits = Semaphore(concurrency.coerceAtLeast(1))
    sourceIds.forEach { sourceId ->
        launch {
            permits.withPermit {
                val started = System.nanoTime()
                fun elapsed() = (System.nanoTime() - started) / 1_000_000
                var answered = false
                val finished = try {
                    withTimeoutOrNull(timeoutMs) {
                        backend.search(query, listOf(sourceId), perSourceLimit).collect { result ->
                            send(result.limitedTo(perSourceLimit).copy(elapsedMs = result.elapsedMs ?: elapsed()))
                            answered = true
                        }
                        true
                    } ?: false
                } catch (e: CancellationException) {
                    throw e
                } catch (e: LinkApiException) {
                    val challenge = e.body.error == LinkErrorCode.CHALLENGE_REQUIRED
                    val name = e.body.sourceName ?: names[sourceId]
                    send(failedSearch(sourceId, name, challenge, e.body.message, elapsed()))
                    answered = true
                    true
                } catch (e: Exception) {
                    send(failedSearch(sourceId, names[sourceId], false, "Search failed", elapsed()))
                    answered = true
                    true
                }
                if (!answered) {
                    val message = if (finished) "Source not available" else SEARCH_TIMEOUT
                    send(failedSearch(sourceId, names[sourceId], false, message, elapsed()))
                }
            }
        }
    }
}

// MIKO --> Link improvements
/** `error` of a search line whose source did not answer within the per-source timeout. */
internal const val SEARCH_TIMEOUT = "timeout"
internal const val DEFAULT_SOURCE_TIMEOUT_MS = 20_000L

/** Cuts the hits to [limit]; a cut page reports `hasNextPage` so the web can still offer "more". */
private fun SourceSearchResultDto.limitedTo(limit: Int): SourceSearchResultDto =
    if (manga.size <= limit) this else copy(manga = manga.take(limit), hasNextPage = true)
// MIKO <--

private fun failedSearch(sourceId: String, name: String?, challenge: Boolean, message: String, elapsedMs: Long) =
    SourceSearchResultDto(
        sourceId = sourceId,
        sourceName = name ?: sourceId,
        page = 1,
        status = if (challenge) SearchStatus.CHALLENGE else SearchStatus.ERROR,
        error = message,
        elapsedMs = elapsedMs,
    )

// ---------------------------------------------------------------------------------------------
// WebSocket

/** Close code sent after `session.revoked` (api.md). */
private const val CLOSE_REVOKED: Short = 4401

internal suspend fun DefaultWebSocketServerSession.eventSocket(rt: LinkRuntime) {
    val device = call.device
    if (rt.stopping) {
        close(CloseReason(CloseReason.Codes.GOING_AWAY, "Link stopping"))
        return
    }
    // UNDISPATCHED: every collector is subscribed before the socket counts as connected, so an
    // event emitted right after the phone sees the device is not lost.
    val jobs = listOf(
        launchQuietly {
            // A broken event source leaves the socket open; heartbeats keep the web online.
            rt.backend.events.collect { emit(it) }
        },
        launchQuietly {
            val period = rt.config.heartbeatSeconds.coerceAtLeast(1) * 1000L
            while (true) {
                delay(period)
                emit(LinkEvent.Heartbeat(rt.clock()))
            }
        },
        launchQuietly {
            var scope = device.scope
            rt.pairingStore.devices.first { devices ->
                val current = devices.firstOrNull { it.id == device.id }
                if (current != null && current.scope != scope) {
                    scope = current.scope
                    emit(LinkEvent.ScopeChanged(current.scope))
                }
                current == null
            }
            emit(LinkEvent.SessionRevoked)
            close(CloseReason(CLOSE_REVOKED, "Revoked"))
        },
    )
    rt.registerSocket(this, device.id)
    try {
        for (frame in incoming) {
            // The browser sends nothing meaningful, but anything it sends counts as activity.
            rt.markActivity()
        }
    } finally {
        jobs.forEach { it.cancel() }
        rt.unregisterSocket(this)
    }
}

/** A child of the socket whose failure (e.g. sending on a closed socket) never fails the socket. */
private fun DefaultWebSocketServerSession.launchQuietly(block: suspend () -> Unit): Job =
    launch(start = CoroutineStart.UNDISPATCHED) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The socket is closing or the source broke; the read loop decides when it ends.
        }
    }

private suspend fun DefaultWebSocketServerSession.emit(event: LinkEvent) {
    send(Frame.Text(LinkJson.encodeToString(LinkEvent.serializer(), event)))
}

// ---------------------------------------------------------------------------------------------
// Images

private const val CACHE_PAGE = "private, max-age=86400, immutable"
private const val CACHE_COVER = "private, max-age=31536000, immutable"
private const val CACHE_SOURCE_ICON = "private, max-age=86400"

internal fun Route.imageRoutes(rt: LinkRuntime) {
    get("/cover/{mangaId}") {
        serveImage(rt, call, LinkImageRequest.Cover(call.idParam("mangaId")), CACHE_COVER)
    }
    get("/page/{chapterId}/{index}") {
        val index = call.parameters["index"]?.toIntOrNull()?.takeIf { it >= 0 } ?: throw badRequest("Bad page")
        serveImage(rt, call, LinkImageRequest.Page(call.idParam("chapterId"), index), CACHE_PAGE)
    }
    get("/source/{sourceId}") {
        val sourceId = call.parameters["sourceId"]?.takeIf { it.isNotBlank() } ?: throw badRequest("Missing source")
        serveImage(rt, call, LinkImageRequest.SourceIcon(sourceId), CACHE_SOURCE_ICON)
    }
    route("{...}") { handle { throw notFound() } }
}

private suspend fun serveImage(rt: LinkRuntime, call: ApplicationCall, request: LinkImageRequest, cache: String) {
    val image = rt.backend.openImage(request) ?: throw notFound("No such image")
    val type = try {
        ContentType.parse(image.contentType)
    } catch (e: Exception) {
        ContentType.Application.OctetStream
    }
    call.response.headers.append(HttpHeaders.CacheControl, cache)
    call.response.headers.append("X-Content-Type-Options", "nosniff")
    streamAndClose(call, image.stream, type, image.contentLength, image)
}

/** Streams [stream] and always closes [closeable], even if the response never starts. */
private suspend fun streamAndClose(
    call: ApplicationCall,
    stream: InputStream,
    type: ContentType,
    length: Long?,
    closeable: AutoCloseable,
) {
    var started = false
    try {
        call.respondOutputStream(contentType = type, status = HttpStatusCode.OK, contentLength = length) {
            started = true
            closeable.use { stream.copyTo(this) }
        }
    } finally {
        if (!started) runCatching { closeable.close() }
    }
}

// ---------------------------------------------------------------------------------------------
// Static web app

private const val INDEX = "index.html"
private const val CACHE_HASHED = "public, max-age=31536000, immutable"
private const val CACHE_REVALIDATE = "no-cache"

internal fun Route.staticRoutes(rt: LinkRuntime) {
    get("/") { serveStatic(rt, call, emptyList()) }
    get("{path...}") { serveStatic(rt, call, call.parameters.getAll("path").orEmpty()) }
}

private suspend fun serveStatic(rt: LinkRuntime, call: ApplicationCall, segments: List<String>) {
    val first = segments.firstOrNull()
    if (first == "api" || first == "img") throw notFound("Unknown endpoint")
    if (segments.any { it.isEmpty() || it == "." || it == ".." || it.contains('\\') || it.contains('\u0000') }) {
        throw notFound()
    }
    val requested = segments.joinToString("/").ifEmpty { INDEX }
    var path = requested
    var stream = openAsset(rt, requested)
    if (stream == null && !segments.lastOrNull().orEmpty().contains('.')) {
        // A client route of the single-page app (e.g. /library/42): serve the shell.
        path = INDEX
        stream = openAsset(rt, INDEX)
    }
    if (stream == null) throw notFound()

    val type = ContentType.defaultForFilePath(path).withCharsetIfNeeded(Charsets.UTF_8)
    val cache = if (path.startsWith("assets/")) CACHE_HASHED else CACHE_REVALIDATE
    call.response.headers.append(HttpHeaders.CacheControl, cache)
    call.response.headers.append("X-Content-Type-Options", "nosniff")
    if (path == INDEX) {
        call.response.headers.append("X-Frame-Options", "DENY")
        call.response.headers.append("Referrer-Policy", "no-referrer")
    }
    streamAndClose(call, stream, type, null, stream)
}

private suspend fun openAsset(rt: LinkRuntime, path: String): InputStream? = withContext(Dispatchers.IO) {
    try {
        rt.assets.open(path)
    } catch (e: Exception) {
        null
    }
}
// MIKO <--
