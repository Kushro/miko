package eu.kanade.tachiyomi.util.waifu2x.progress

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> R2.1
/**
 * One-line entry points for the places that do the work outside the enhancer queue: the Coil
 * decoder and the page holders' direct path for the visible page. Keeps the edits inside those
 * shared files to a single call each.
 */
object UpscaleEvents {
    private val store by lazy { Injekt.get<UpscaleProgressStore>() }

    fun started(chapterId: Long, page: Int) = store.onPageStarted(chapterId, page)

    fun cacheHit(chapterId: Long, page: Int) = store.onPageResult(chapterId, page, UpscaleResult.Done(cacheHit = true))

    fun done(chapterId: Long, page: Int) = store.onPageResult(chapterId, page, UpscaleResult.Done())

    fun skipped(chapterId: Long, page: Int, reason: SkipReason = SkipReason.TOO_LARGE) =
        store.onPageResult(chapterId, page, UpscaleResult.Skipped(reason))

    /** R2.4: the result of [page] was shrunk to fit the device; [scale] is what it really got. */
    fun limited(chapterId: Long, page: Int, scale: Float) = store.onEffectiveScale(chapterId, page, scale)

    /** F-34: bytes a remote request for [chapterId] sent and received ([reportUpscaleTraffic]). */
    fun traffic(chapterId: Long, sent: Long, received: Long) = store.onTraffic(chapterId, sent, received)

    fun failed(chapterId: Long, page: Int, cause: FailCause = FailCause.DECODE, detail: String? = null) =
        store.onPageResult(chapterId, page, UpscaleResult.Failed(cause, detail))

    /**
     * Runs one remote request for [page] and reports how it ended. The remote upscaler answers
     * `null` on failure; the cause it recorded on the way (refused, timeout, HTTP error, not
     * configured) is what reaches the store, before the caller falls back to the original.
     */
    suspend fun <T : Any> trackRemote(chapterId: Long, page: Int, block: suspend () -> T?): T? {
        started(chapterId, page)
        val (value, failure) = try {
            // F-34: the bytes of the request count for this chapter's history row
            captureUpscaleFailure { withUpscaleTraffic(chapterId, block) }
        } catch (e: CancellationException) {
            store.onPageSettled(chapterId, page)
            throw e
        } catch (e: Exception) {
            failed(chapterId, page, classifyUpscaleFailure(e), e.message)
            throw e
        }
        if (value != null) {
            done(chapterId, page)
        } else if (!currentCoroutineContext().isActive) {
            // Cancelled while the request was failing (the call is closed on cancel): the page
            // was left behind, so it goes back to no state instead of counting as failed.
            store.onPageSettled(chapterId, page)
            currentCoroutineContext().ensureActive()
        } else {
            store.onPageResult(chapterId, page, failure ?: UpscaleResult.Failed(FailCause.SERVER_ERROR))
        }
        return value
    }
}
// MIKO <--
