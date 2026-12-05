// MIKO --> Link: the API errors the backend raises (English messages; the web localises by code).
package eu.kanade.tachiyomi.link.backend

import eu.kanade.tachiyomi.network.HttpException
import tachiyomi.link.LinkApiException
import tachiyomi.link.api.DuplicateDto
import tachiyomi.link.api.ErrorResponse
import tachiyomi.link.api.LinkErrorCode
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException

object LinkErrors {

    fun notFound(message: String = "Not found") =
        LinkApiException(404, ErrorResponse(LinkErrorCode.NOT_FOUND, message))

    fun badRequest(message: String) =
        LinkApiException(400, ErrorResponse(LinkErrorCode.BAD_REQUEST, message))

    fun internal(message: String) =
        LinkApiException(500, ErrorResponse(LinkErrorCode.INTERNAL, message))

    fun duplicate(duplicates: List<DuplicateDto>) = LinkApiException(
        409,
        ErrorResponse(LinkErrorCode.DUPLICATE, "The library already has similar titles", duplicates = duplicates),
    )

    fun presetExists(name: String) = LinkApiException(
        409,
        ErrorResponse(LinkErrorCode.PRESET_EXISTS, "A group named \"$name\" already exists"),
    )

    fun alreadyInLibrary(mangaId: Long) = LinkApiException(
        409,
        ErrorResponse(LinkErrorCode.ALREADY_IN_LIBRARY, "Already in the library", mangaId = mangaId),
    )

    /**
     * A source failure: 503 `challenge_required` when the Cloudflare check failed (only the
     * phone's WebView can pass it), 502 `source_error` otherwise.
     *
     * The contract has no `detail` field, so the message is `"<code>: <English sentence>"`, plus
     * the raw exception text in parentheses when there is one. The code is one of [SourceFailure]
     * (`http_<status>`, `cloudflare`, `timeout`, `network`, `parse`, `unknown`); the web localises
     * by it and may show the parenthesis as a technical detail.
     */
    fun fromSourceFailure(error: Throwable, sourceName: String): LinkApiException {
        if (error is LinkApiException) return error
        val failure = classifySourceFailure(error)
        val message = sourceFailureMessage(failure, rawDetail(error))
        return if (failure == SourceFailure.Cloudflare) {
            LinkApiException(
                503,
                ErrorResponse(LinkErrorCode.CHALLENGE_REQUIRED, message, sourceName = sourceName),
            )
        } else {
            LinkApiException(
                502,
                ErrorResponse(LinkErrorCode.SOURCE_ERROR, message, sourceName = sourceName),
            )
        }
    }

    /** `"<code>: <sentence>"`, then ` (<raw>)` when [detail] is not blank. */
    fun sourceFailureMessage(failure: SourceFailure, detail: String?): String {
        val head = "${failure.code}: ${failure.text}"
        return if (detail.isNullOrBlank()) head else "$head ($detail)"
    }

    /** The first non-blank message of the cause chain, shortened. */
    private fun rawDetail(error: Throwable): String? = causes(error)
        .mapNotNull { it.message?.trim()?.takeIf(String::isNotEmpty) }
        .firstOrNull()
        ?.let { if (it.length > MAX_DETAIL_LENGTH) it.take(MAX_DETAIL_LENGTH) + "…" else it }

    /**
     * What went wrong, looking through the whole cause chain. Classes from other modules (the
     * Cloudflare interceptor's private exception, org.json, kotlinx.serialization, jsoup, the
     * Kotatsu parsers) are matched by simple name so this file needs none of them.
     */
    fun classifySourceFailure(error: Throwable): SourceFailure {
        val chain = causes(error).toList()
        val names = chain.map { it.javaClass.simpleName }
        if (names.any { it in CLOUDFLARE_EXCEPTIONS }) return SourceFailure.Cloudflare
        chain.firstNotNullOfOrNull(::httpStatusOf)?.let { return SourceFailure.Http(it) }
        if (chain.any(::isTimeout)) return SourceFailure.Timeout
        if (names.any { name -> PARSE_EXCEPTION_MARKERS.any { name.contains(it) } }) return SourceFailure.Parse
        if (chain.any { it is IOException }) return SourceFailure.Network
        return SourceFailure.Unknown
    }

    /**
     * `CloudflareInterceptor` throws a private `CloudflareBypassException`; it is matched by name,
     * anywhere in the cause chain.
     */
    fun isChallenge(error: Throwable): Boolean = classifySourceFailure(error) == SourceFailure.Cloudflare

    private fun causes(error: Throwable): Sequence<Throwable> =
        generateSequence(error) { it.cause.takeIf { cause -> cause !== it } }.take(MAX_CAUSE_DEPTH)

    private fun httpStatusOf(error: Throwable): Int? = when {
        error is HttpException -> error.code
        error.javaClass.simpleName == "NotFoundException" -> 404
        error.javaClass.simpleName == "TooManyRequestExceptions" -> 429
        else -> error.message?.let { HTTP_STATUS_IN_MESSAGE.find(it) }?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun isTimeout(error: Throwable): Boolean =
        error is SocketTimeoutException ||
            error.javaClass.simpleName == "TimeoutCancellationException" ||
            (error is InterruptedIOException && error.message?.contains("timeout", ignoreCase = true) == true)

    private val CLOUDFLARE_EXCEPTIONS = setOf("CloudflareBypassException", "CloudFlareProtectedException")
    private val PARSE_EXCEPTION_MARKERS = listOf("JSON", "Json", "Serialization", "ParseException", "Selector")
    private val HTTP_STATUS_IN_MESSAGE = Regex("""\bHTTP(?: error)? (\d{3})\b""", RegexOption.IGNORE_CASE)
    private const val MAX_CAUSE_DEPTH = 8
    private const val MAX_DETAIL_LENGTH = 200
}

/** Stable kinds of source failure; [code] is what the web localises. */
sealed class SourceFailure(val code: String, val text: String) {
    data class Http(val status: Int) : SourceFailure("http_$status", "The source answered with HTTP $status")
    data object Cloudflare : SourceFailure("cloudflare", "The source needs a check that only the phone can do")
    data object Timeout : SourceFailure("timeout", "The source took too long to answer")
    data object Network : SourceFailure("network", "The source could not be reached")
    data object Parse : SourceFailure("parse", "The source sent a page that could not be read")
    data object Unknown : SourceFailure("unknown", "The source failed")
}

val LinkApiException.isChallenge: Boolean
    get() = body.error == LinkErrorCode.CHALLENGE_REQUIRED
// MIKO <--
