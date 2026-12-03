package eu.kanade.tachiyomi.util.waifu2x.progress

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

// MIKO --> R2.1: the remote upscaler used to swallow its failures into a bare `null` (C2-01).
/**
 * Carries the cause of a remote failure up to whoever made the call, without changing the
 * upscaler's `null`-on-failure return types. The caller runs the call through [captureUpscaleFailure];
 * the upscaler's catch blocks call [reportUpscaleFailure], which writes into the capture of the
 * calling coroutine (a no-op when nobody is listening).
 */
class UpscaleFailureCapture : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<UpscaleFailureCapture>

    @Volatile
    var failure: UpscaleResult.Failed? = null
        private set

    fun record(failure: UpscaleResult.Failed) {
        this.failure = failure
    }
}

/** Runs [block] with a fresh capture and returns its value together with the failure it saw. */
suspend fun <T> captureUpscaleFailure(block: suspend () -> T): Pair<T, UpscaleResult.Failed?> {
    val capture = UpscaleFailureCapture()
    val value = withContext(capture) { block() }
    return value to capture.failure
}

suspend fun reportUpscaleFailure(cause: FailCause, detail: String? = null) {
    currentCoroutineContext()[UpscaleFailureCapture]?.record(UpscaleResult.Failed(cause, detail))
}

suspend fun reportUpscaleFailure(error: Throwable, server: String) {
    val cause = classifyUpscaleFailure(error)
    reportUpscaleFailure(cause, if (cause.isServerUnreachable) server else error.message)
}

/** HTTP status of a failed answer: 404/405 mean something else is listening on that port. */
fun failCauseForHttpStatus(code: Int): FailCause =
    if (code == 404 || code == 405) FailCause.WRONG_SERVICE else FailCause.SERVER_ERROR

fun classifyUpscaleFailure(error: Throwable): FailCause = when (error) {
    is SocketTimeoutException -> FailCause.TIMEOUT
    is ConnectException, is NoRouteToHostException, is UnknownHostException -> FailCause.CONNECTION_REFUSED
    else -> FailCause.SERVER_ERROR
}
// MIKO <--
