// MIKO --> Link: how the backend reports an API error to the server.
package tachiyomi.link

import tachiyomi.link.api.ErrorResponse

/** Thrown by [LinkBackend] (and the server) to answer with HTTP [status] and [body]. */
class LinkApiException(
    val status: Int,
    val body: ErrorResponse,
) : RuntimeException(body.message)
// MIKO <--
