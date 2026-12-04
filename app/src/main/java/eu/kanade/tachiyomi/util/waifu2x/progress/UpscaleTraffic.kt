package eu.kanade.tachiyomi.util.waifu2x.progress

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.ForwardingSource
import okio.Source
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

// MIKO --> F-34: the enhancement history's "Data: 1.2 MB sent · 3.4 MB received" (§2.4.4).
/**
 * Says which chapter a remote request belongs to, without adding a chapter id to every
 * `RemoteUpscaler` signature: the caller runs the request inside [withUpscaleTraffic] (or adds
 * this element to the context it already uses), and the upscaler reports what it sent and
 * received through [reportUpscaleTraffic]. Nobody listening means nothing is recorded.
 */
class UpscaleTrafficTarget(val chapterId: Long) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<UpscaleTrafficTarget>
}

/** Runs [block] with its remote traffic counted for [chapterId]; a null id counts nothing. */
suspend fun <T> withUpscaleTraffic(chapterId: Long?, block: suspend () -> T): T =
    if (chapterId == null) block() else withContext(UpscaleTrafficTarget(chapterId)) { block() }

/** Adds [sent] and [received] bytes to the chapter of the calling coroutine, if any. */
suspend fun reportUpscaleTraffic(sent: Long, received: Long) {
    if (sent <= 0L && received <= 0L) return
    val target = currentCoroutineContext()[UpscaleTrafficTarget] ?: return
    UpscaleEvents.traffic(target.chapterId, sent.coerceAtLeast(0L), received.coerceAtLeast(0L))
}

/** Counts the bytes read through it: the server's answer, whatever its encoding. */
class CountingSource(delegate: Source) : ForwardingSource(delegate) {
    var bytesRead: Long = 0L
        private set

    override fun read(sink: Buffer, byteCount: Long): Long {
        val read = super.read(sink, byteCount)
        if (read > 0L) bytesRead += read
        return read
    }
}
// MIKO <--
