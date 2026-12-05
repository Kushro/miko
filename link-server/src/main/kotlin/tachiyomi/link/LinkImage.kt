// MIKO --> Link: image proxy contract (`GET /img/…`).
package tachiyomi.link

import java.io.Closeable
import java.io.InputStream

/** Which image `GET /img/…` asks for. */
sealed interface LinkImageRequest {

    /** `GET /img/cover/{mangaId}`. */
    data class Cover(val mangaId: Long) : LinkImageRequest

    /** `GET /img/page/{chapterId}/{index}`. */
    data class Page(val chapterId: Long, val index: Int) : LinkImageRequest

    /** `GET /img/source/{sourceId}`: the extension or parser icon. */
    data class SourceIcon(val sourceId: String) : LinkImageRequest
}

/** An image ready to stream; the server closes it after sending. */
class LinkImage(
    val contentType: String,
    val contentLength: Long?,
    val stream: InputStream,
) : Closeable {
    override fun close() = stream.close()
}
// MIKO <--
