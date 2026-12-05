// MIKO --> Link: the API errors the backend raises (English messages; the web localises by code).
package eu.kanade.tachiyomi.link.backend

import tachiyomi.link.LinkApiException
import tachiyomi.link.api.DuplicateDto
import tachiyomi.link.api.ErrorResponse
import tachiyomi.link.api.LinkErrorCode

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

    fun alreadyInLibrary(mangaId: Long) = LinkApiException(
        409,
        ErrorResponse(LinkErrorCode.ALREADY_IN_LIBRARY, "Already in the library", mangaId = mangaId),
    )

    /**
     * A source failure: 503 `challenge_required` when the Cloudflare check failed (only the
     * phone's WebView can pass it), 502 `source_error` otherwise.
     */
    fun fromSourceFailure(error: Throwable, sourceName: String): LinkApiException {
        if (error is LinkApiException) return error
        return if (isChallenge(error)) {
            LinkApiException(
                503,
                ErrorResponse(
                    LinkErrorCode.CHALLENGE_REQUIRED,
                    "$sourceName needs a check that only the phone can do",
                    sourceName = sourceName,
                ),
            )
        } else {
            LinkApiException(
                502,
                ErrorResponse(
                    LinkErrorCode.SOURCE_ERROR,
                    error.message?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName,
                    sourceName = sourceName,
                ),
            )
        }
    }

    /**
     * `CloudflareInterceptor` throws a private `CloudflareBypassException`; it is matched by name,
     * anywhere in the cause chain.
     */
    fun isChallenge(error: Throwable): Boolean =
        generateSequence(error) { it.cause.takeIf { cause -> cause !== it } }
            .take(MAX_CAUSE_DEPTH)
            .any { it.javaClass.simpleName == CLOUDFLARE_EXCEPTION }

    private const val CLOUDFLARE_EXCEPTION = "CloudflareBypassException"
    private const val MAX_CAUSE_DEPTH = 8
}

val LinkApiException.isChallenge: Boolean
    get() = body.error == LinkErrorCode.CHALLENGE_REQUIRED
// MIKO <--
