package eu.kanade.tachiyomi.util.error

import android.content.ActivityNotFoundException
import android.content.Context
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.util.system.isOnline
import org.jsoup.HttpStatusException
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.chapter.model.NoChaptersException
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

// MIKO --> R0.5: one place that turns a Throwable into words a reader understands. Call sites
// keep their own logging; this only decides what the user sees, and never shows an exception
// class name or a stack line.

/** What went wrong, as far as the user is concerned. */
enum class HumanErrorKind {
    OFFLINE,
    TIMEOUT,
    CLOUDFLARE,
    NOT_FOUND,
    TOO_MANY_REQUESTS,
    SERVER,
    HTTP,
    NO_CHAPTERS,
    NO_APP,

    /** A plain `Exception("…")` whose message was written for people, e.g. "Page list is empty". */
    PLAIN_MESSAGE,
    UNKNOWN,
}

data class HumanError(
    val kind: HumanErrorKind,
    val httpCode: Int? = null,
    val message: String? = null,
)

/**
 * Pure classification, kept free of Android so it can be unit tested. [isOnline] is the
 * device's connectivity: an I/O failure while offline is reported as "no connection" even when
 * the exception itself does not say so.
 */
fun classifyError(error: Throwable, isOnline: Boolean = true): HumanError {
    val chain = causeChain(error)

    for (t in chain) {
        when {
            t is UnknownHostException || t is ConnectException || t is NoRouteToHostException ->
                return HumanError(HumanErrorKind.OFFLINE)
            t is SocketTimeoutException ||
                (t is InterruptedIOException && t.message.equals("timeout", ignoreCase = true)) ->
                return HumanError(HumanErrorKind.TIMEOUT)
            t.javaClass.name.contains("cloudflare", ignoreCase = true) ->
                return HumanError(HumanErrorKind.CLOUDFLARE)
            t is NoChaptersException -> return HumanError(HumanErrorKind.NO_CHAPTERS)
            t is ActivityNotFoundException -> return HumanError(HumanErrorKind.NO_APP)
            t.javaClass.name == KOTATSU_NOT_FOUND -> return httpError(404)
            t.javaClass.name == KOTATSU_TOO_MANY_REQUESTS -> return httpError(429)
        }
        httpCodeOf(t)?.let { return httpError(it) }
    }

    if (!isOnline && chain.any { it is IOException }) return HumanError(HumanErrorKind.OFFLINE)

    val message = error.message
    if (error.javaClass in PLAIN_EXCEPTION_CLASSES && message != null && isHumanReadable(message)) {
        return HumanError(HumanErrorKind.PLAIN_MESSAGE, message = message.trim())
    }
    return HumanError(HumanErrorKind.UNKNOWN)
}

/** Short message for a toast, snackbar or inline error. Null means "we don't know what failed". */
fun Context.humanizeError(error: Throwable?): String {
    if (error == null) return stringResource(MKMR.strings.humanized_error_generic)
    val human = classifyError(error, isOnline = isOnline())
    return when (human.kind) {
        HumanErrorKind.OFFLINE -> stringResource(MKMR.strings.humanized_error_offline)
        HumanErrorKind.TIMEOUT -> stringResource(MKMR.strings.humanized_error_timeout)
        HumanErrorKind.CLOUDFLARE -> stringResource(MKMR.strings.humanized_error_cloudflare)
        HumanErrorKind.NOT_FOUND -> stringResource(MKMR.strings.humanized_error_not_found)
        HumanErrorKind.TOO_MANY_REQUESTS -> stringResource(MKMR.strings.humanized_error_too_many_requests)
        HumanErrorKind.SERVER -> stringResource(MKMR.strings.humanized_error_server, human.httpCode ?: 500)
        HumanErrorKind.HTTP -> stringResource(MKMR.strings.humanized_error_http, human.httpCode ?: 0)
        HumanErrorKind.NO_CHAPTERS -> stringResource(MR.strings.no_chapters_error)
        HumanErrorKind.NO_APP -> stringResource(MKMR.strings.humanized_error_no_app)
        HumanErrorKind.PLAIN_MESSAGE -> human.message ?: stringResource(MKMR.strings.humanized_error_generic)
        HumanErrorKind.UNKNOWN -> stringResource(MKMR.strings.humanized_error_generic)
    }
}

private fun httpError(code: Int): HumanError {
    val kind = when (code) {
        404, 410 -> HumanErrorKind.NOT_FOUND
        429 -> HumanErrorKind.TOO_MANY_REQUESTS
        in 500..599 -> HumanErrorKind.SERVER
        else -> HumanErrorKind.HTTP
    }
    return HumanError(kind, httpCode = code)
}

private fun httpCodeOf(t: Throwable): Int? = when (t) {
    is HttpException -> t.code
    is HttpStatusException -> t.statusCode
    // Extensions built against the old extensions-lib throw Exception("HTTP error 404").
    else -> t.message?.let { HTTP_MESSAGE.find(it) }?.groupValues?.get(1)?.toIntOrNull()
}

private fun causeChain(error: Throwable): List<Throwable> {
    val chain = mutableListOf(error)
    var next = error.cause
    while (next != null && chain.size < MAX_CAUSE_DEPTH) {
        val cause: Throwable = next
        if (chain.any { it === cause }) break
        chain += cause
        next = cause.cause
    }
    return chain
}

internal fun isHumanReadable(message: String): Boolean {
    val text = message.trim()
    return text.isNotEmpty() &&
        text.length <= MAX_PLAIN_MESSAGE_LENGTH &&
        '\n' !in text &&
        !CLASS_NAME.containsMatchIn(text) &&
        !STACK_LINE.containsMatchIn(text)
}

private val PLAIN_EXCEPTION_CLASSES = setOf<Class<out Throwable>>(Exception::class.java, IOException::class.java)
private val HTTP_MESSAGE = Regex("""^HTTP error (\d{3})\b""")
private val CLASS_NAME = Regex("""\b[a-z][\w$]*(\.[\w$]+)+(Exception|Error)\b|\b\w+(Exception|Error):""")
private val STACK_LINE = Regex("""\bat [\w$.]+\(""")
private const val KOTATSU_NOT_FOUND = "org.koitharu.kotatsu.parsers.exception.NotFoundException"
private const val KOTATSU_TOO_MANY_REQUESTS = "org.koitharu.kotatsu.parsers.exception.TooManyRequestExceptions"
private const val MAX_CAUSE_DEPTH = 8
private const val MAX_PLAIN_MESSAGE_LENGTH = 160
// MIKO <--
