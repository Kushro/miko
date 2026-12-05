// MIKO --> Link: the per-request gate (private peer, Host, Origin, cookie) and the error mapping.
package tachiyomi.link.internal

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.ApplicationPlugin
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.statuspages.StatusPagesConfig
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.response.respond
import io.ktor.util.AttributeKey
import kotlinx.coroutines.CancellationException
import tachiyomi.link.LinkApiException
import tachiyomi.link.LinkPairedDevice
import tachiyomi.link.api.ErrorResponse
import tachiyomi.link.api.LinkErrorCode
import tachiyomi.link.api.LinkScope

internal const val API_PREFIX = "/api/v1"
internal const val PAIR_PATH = "$API_PREFIX/pair"
internal const val WS_PATH = "$API_PREFIX/ws"
internal const val IMG_PREFIX = "/img"
internal const val SESSION_COOKIE = "miko_link"

/** The paired device behind an authenticated call. */
internal val DeviceKey = AttributeKey<LinkPairedDevice>("LinkDevice")

internal val ApplicationCall.device: LinkPairedDevice
    get() = attributes[DeviceKey]

/** 403 `read_only` unless this call's device has the Full scope. */
internal fun ApplicationCall.requireFull() {
    if (device.scope != LinkScope.FULL) {
        throw apiError(HttpStatusCode.Forbidden, LinkErrorCode.READ_ONLY, "This browser is read-only")
    }
}

internal fun sessionCookie(token: String): String =
    "$SESSION_COOKIE=$token; HttpOnly; SameSite=Strict; Path=/"

internal fun clearedSessionCookie(): String =
    "$SESSION_COOKIE=; HttpOnly; SameSite=Strict; Path=/; Max-Age=0"

/** Thrown for a non-private peer: answered with an empty 403 and `Connection: close`. */
internal class PeerRefusedException : RuntimeException("Peer is not on a private network")

private val writeMethods = setOf(HttpMethod.Post, HttpMethod.Put, HttpMethod.Delete, HttpMethod.Patch)

/** Runs before routing on every call; throws so StatusPages answers with the api.md error. */
internal fun linkGuard(runtime: LinkRuntime): ApplicationPlugin<Unit> =
    createApplicationPlugin("LinkGuard") {
        onCall { call -> runtime.guard(call) }
    }

private suspend fun LinkRuntime.guard(call: ApplicationCall) {
    if (!NetworkRules.isPrivatePeer(call.request.local.remoteAddress)) throw PeerRefusedException()

    val host = NetworkRules.parseHostHeader(call.request.headers[HttpHeaders.Host]) ?: throw badOrigin()
    val expected = config.bindAddress?.let { NetworkRules.parseHostHeader(hostAuthority(it, boundPort)) }
    if (expected != null && !NetworkRules.sameHost(host, expected)) throw badOrigin()

    val path = call.request.path()
    val method = call.request.httpMethod
    if (method in writeMethods || path == WS_PATH) {
        val origin = NetworkRules.parseOrigin(call.request.headers[HttpHeaders.Origin]) ?: throw badOrigin()
        if (!NetworkRules.sameHost(origin, host)) throw badOrigin()
    }

    val needsAuth = path == API_PREFIX ||
        path.startsWith("$API_PREFIX/") ||
        path.startsWith("$IMG_PREFIX/")
    if (!needsAuth || (path == PAIR_PATH && method == HttpMethod.Post)) return

    val token = call.request.cookies[SESSION_COOKIE]
    if (token == null || !LinkTokens.isWellFormed(token)) throw notPaired()
    val device = pairingStore.findByTokenHash(LinkTokens.hash(token)) ?: throw notPaired()
    call.attributes.put(DeviceKey, device)
    markActivity()
    touchDevice(device.id)
}

internal fun hostAuthority(address: String, port: Int): String =
    if (address.contains(':') && !address.startsWith("[")) "[$address]:$port" else "$address:$port"

private fun badOrigin() = apiError(HttpStatusCode.Forbidden, LinkErrorCode.BAD_ORIGIN, "Host or Origin not allowed")

private fun notPaired() = apiError(HttpStatusCode.Unauthorized, LinkErrorCode.NOT_PAIRED, "This browser is not paired")

/** Every failure becomes the api.md error JSON; nothing else (no stack trace) reaches the wire. */
internal fun StatusPagesConfig.linkErrors() {
    exception<PeerRefusedException> { call, _ ->
        call.response.headers.append(HttpHeaders.Connection, "close")
        call.respond(HttpStatusCode.Forbidden)
    }
    exception<LinkApiException> { call, cause ->
        if (!call.response.isCommitted) call.respondError(cause.status, cause.body)
    }
    exception<BadRequestException> { call, _ ->
        if (!call.response.isCommitted) {
            call.respondError(400, ErrorResponse(LinkErrorCode.BAD_REQUEST, "Bad request"))
        }
    }
    exception<Throwable> { call, cause ->
        if (cause is CancellationException) throw cause
        if (!call.response.isCommitted) {
            call.respondError(500, ErrorResponse(LinkErrorCode.INTERNAL, "Internal error"))
        }
    }
}
// MIKO <--
