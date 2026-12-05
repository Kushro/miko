// MIKO --> Link: JSON format of the wire (api.md "Encoding") and the request/response helpers.
package tachiyomi.link.internal

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.withCharset
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.contentLength
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.utils.io.readAvailable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import tachiyomi.link.LinkApiException
import tachiyomi.link.api.ErrorResponse
import tachiyomi.link.api.LinkErrorCode
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.Base64

/** The one JSON configuration of Link; the web mirrors it in `types.ts`. */
internal val LinkJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
    classDiscriminator = "type"
}

internal val JsonUtf8: ContentType = ContentType.Application.Json.withCharset(Charsets.UTF_8)

internal val NdJson: ContentType = ContentType("application", "x-ndjson")

/** Largest request body the API accepts; every request body of api.md is far below it. */
internal const val MAX_BODY_BYTES = 1 shl 20

/** Largest id list a bulk request may carry. */
internal const val MAX_IDS = 10_000

internal fun apiError(
    status: HttpStatusCode,
    code: LinkErrorCode,
    message: String,
): LinkApiException = LinkApiException(status.value, ErrorResponse(error = code, message = message))

internal fun badRequest(message: String): LinkApiException =
    apiError(HttpStatusCode.BadRequest, LinkErrorCode.BAD_REQUEST, message)

internal fun notFound(message: String = "Not found"): LinkApiException =
    apiError(HttpStatusCode.NotFound, LinkErrorCode.NOT_FOUND, message)

internal suspend fun <T> ApplicationCall.respondJson(
    serializer: KSerializer<T>,
    value: T,
    status: HttpStatusCode = HttpStatusCode.OK,
) {
    respondText(LinkJson.encodeToString(serializer, value), JsonUtf8, status)
}

internal suspend inline fun <reified T> ApplicationCall.respondJson(
    value: T,
    status: HttpStatusCode = HttpStatusCode.OK,
) = respondJson(serializer<T>(), value, status)

internal suspend fun ApplicationCall.respondError(status: Int, body: ErrorResponse) {
    respondJson(ErrorResponse.serializer(), body, HttpStatusCode.fromValue(status))
}

// MIKO --> Link improvements: conditional GETs.
/**
 * Responds [value] as JSON with a weak `ETag` (a hash of the body) and `Cache-Control: no-cache`, so
 * the browser revalidates every time; a matching `If-None-Match` gets an empty 304 instead.
 */
internal suspend fun <T> ApplicationCall.respondJsonConditional(serializer: KSerializer<T>, value: T) {
    val body = LinkJson.encodeToString(serializer, value)
    val etag = weakEtag(body)
    response.headers.append(HttpHeaders.ETag, etag)
    response.headers.append(HttpHeaders.CacheControl, "private, no-cache")
    if (etagMatches(request.headers[HttpHeaders.IfNoneMatch], etag)) {
        respond(HttpStatusCode.NotModified)
    } else {
        respondText(body, JsonUtf8, HttpStatusCode.OK)
    }
}

internal suspend inline fun <reified T> ApplicationCall.respondJsonConditional(value: T) =
    respondJsonConditional(serializer<T>(), value)

/** `W/"<first 128 bits of sha256(body), base64url>"`. */
internal fun weakEtag(body: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(body.toByteArray(Charsets.UTF_8))
    return "W/\"" + Base64.getUrlEncoder().withoutPadding().encodeToString(digest.copyOf(16)) + "\""
}

/** Weak comparison (RFC 9110 §13.1.2): `*`, or any listed tag equal to [etag] ignoring `W/`. */
internal fun etagMatches(ifNoneMatch: String?, etag: String): Boolean {
    if (ifNoneMatch.isNullOrBlank()) return false
    val opaque = etag.removePrefix("W/")
    return ifNoneMatch.split(',').map { it.trim() }.any { it == "*" || it.removePrefix("W/") == opaque }
}
// MIKO <--

/** Reads the request body, refusing anything larger than [limit] bytes with 413. */
internal suspend fun ApplicationCall.receiveBounded(limit: Int = MAX_BODY_BYTES): ByteArray {
    val declared = request.contentLength()
    if (declared != null && declared > limit) throw payloadTooLarge()
    val channel = receiveChannel()
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    while (true) {
        val read = channel.readAvailable(buffer, 0, buffer.size)
        if (read == -1) break
        if (read == 0) continue
        if (out.size() + read > limit) throw payloadTooLarge()
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}

/** Decodes the body as [serializer]; any malformed or missing field is a 400 `bad_request`. */
internal suspend fun <T> ApplicationCall.receiveJson(serializer: KSerializer<T>): T {
    val text = receiveBounded().toString(Charsets.UTF_8)
    if (text.isBlank()) throw badRequest("Missing request body")
    return try {
        LinkJson.decodeFromString(serializer, text)
    } catch (e: IllegalArgumentException) {
        // SerializationException is an IllegalArgumentException; its message names the field only.
        throw badRequest("Malformed request body")
    }
}

internal suspend inline fun <reified T> ApplicationCall.receiveJson(): T = receiveJson(serializer<T>())

private fun payloadTooLarge(): LinkApiException =
    apiError(HttpStatusCode.PayloadTooLarge, LinkErrorCode.BAD_REQUEST, "Request body too large")
// MIKO <--
