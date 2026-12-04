package eu.kanade.tachiyomi.util.waifu2x

import eu.kanade.tachiyomi.util.waifu2x.progress.FailCause
import eu.kanade.tachiyomi.util.waifu2x.progress.ServerState
import eu.kanade.tachiyomi.util.waifu2x.progress.failCauseForHttpStatus

// MIKO --> R2.6: the server fields are checked before they are saved, and "Save and test" says in
// words what it found (proposal 2.4.5). Everything here is pure so it can be unit-tested.

/** Why the address field can't be saved. A server that doesn't answer is never one of these. */
enum class HostProblem { EMPTY, SPACES, INVALID }

/** Why the port field can't be saved. */
enum class PortProblem { EMPTY, OUT_OF_RANGE }

/**
 * What the user typed in the address field after "smart paste": a pasted
 * `http://192.168.1.20:8282/` becomes host `192.168.1.20` and port `8282`, and [split] says so,
 * so the screen can tell the user ("Address and port separated.").
 */
data class HostInput(val host: String, val port: String?, val split: Boolean)

/** Both server fields after an address edit; [split] says a port or URL was taken apart. */
data class HostFieldUpdate(val host: String, val port: String, val split: Boolean)

/** The validated pair. [port] is non-null only when [portProblem] is null. */
data class ServerAddressCheck(
    val host: String,
    val port: Int?,
    val hostProblem: HostProblem?,
    val portProblem: PortProblem?,
) {
    val isValid: Boolean get() = hostProblem == null && portProblem == null && port != null
}

object ServerAddress {

    /** The port the enhancement server listens on unless told otherwise. */
    const val DEFAULT_PORT = 8282

    private val schemeRegex = Regex("^[A-Za-z][A-Za-z0-9+.-]*://")
    private val bracketedWithPort = Regex("^(\\[[^\\]]*])(?::(\\d*))?$")
    private val hostWithPort = Regex("^([^:\\[\\]]+):(\\d*)$")
    private val label = Regex("^[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?$")
    private val ipv6Body = Regex("^[0-9A-Fa-f:.]+(%[A-Za-z0-9._-]+)?$")

    /**
     * Splits a pasted URL or `host:port` into its parts. Text that is already a bare host
     * (or an unbracketed IPv6 address, which the validator then rejects) is returned unchanged.
     */
    fun splitHostInput(raw: String): HostInput {
        var text = raw.trim()
        var changed = false
        schemeRegex.find(text)?.let {
            text = text.removeRange(it.range)
            changed = true
        }
        // Path, query or fragment after the authority.
        val cut = text.indexOfFirst { it == '/' || it == '?' || it == '#' }
        if (cut >= 0) {
            text = text.substring(0, cut)
            changed = true
        }
        // user:password@host
        val at = text.lastIndexOf('@')
        if (changed && at >= 0) text = text.substring(at + 1)

        bracketedWithPort.matchEntire(text)?.let { match ->
            val port = match.groupValues[2].takeIf { match.groups[2] != null }
            return HostInput(match.groupValues[1], port, changed || port != null)
        }
        hostWithPort.matchEntire(text)?.let { match ->
            return HostInput(match.groupValues[1], match.groupValues[2], true)
        }
        return HostInput(text, null, changed)
    }

    /**
     * How many characters one edit of a text field inserted: the new text minus what it shares
     * with the old one at both ends. Typing inserts one; a paste (also over a selection) inserts
     * the pasted text.
     */
    fun insertedLength(previous: String, current: String): Int {
        var prefix = 0
        val max = minOf(previous.length, current.length)
        while (prefix < max && previous[prefix] == current[prefix]) prefix++
        var suffix = 0
        while (
            suffix < max - prefix &&
            previous[previous.length - 1 - suffix] == current[current.length - 1 - suffix]
        ) {
            suffix++
        }
        return current.length - prefix - suffix
    }

    /**
     * What the address and port fields hold after the address changed to [newHost].
     *
     * - [commit] false (an edit): only a paste is split, and only when the paste is complete: it
     *   carried a scheme or path (`http://pc.local/`) or a port with digits (`ip:8282`). Typing
     *   `192.168.1.20:` one key at a time, or pasting `host:`, leaves the text as it is.
     * - [commit] true (the field lost focus, or "Save and test"): anything splittable is split.
     *
     * Either way [port] is replaced only by a port that has digits; an empty `host:` never clears
     * what the user typed in the port field.
     */
    fun applyHostEdit(previousHost: String, newHost: String, port: String, commit: Boolean): HostFieldUpdate {
        val unchanged = HostFieldUpdate(newHost, port, split = false)
        if (!commit && insertedLength(previousHost, newHost) <= 1) return unchanged
        val input = splitHostInput(newHost)
        if (!input.split) return unchanged
        val parsedPort = input.port?.takeIf { it.isNotEmpty() }
        val trimmed = newHost.trim()
        val hadSchemeOrPath = schemeRegex.containsMatchIn(trimmed) ||
            trimmed.any { it == '/' || it == '?' || it == '#' }
        val complete = parsedPort != null || hadSchemeOrPath
        if (!commit && !complete) return unchanged
        // On commit a bare trailing ":" is dropped without claiming a split.
        return HostFieldUpdate(input.host, parsedPort ?: port, split = complete)
    }

    fun hostProblem(host: String): HostProblem? = when {
        host.isEmpty() -> HostProblem.EMPTY
        host.any { it.isWhitespace() } -> HostProblem.SPACES
        !isValidHost(host) -> HostProblem.INVALID
        else -> null
    }

    fun portProblem(port: String): PortProblem? {
        if (port.isEmpty()) return PortProblem.EMPTY
        val value = port.toIntOrNull() ?: return PortProblem.OUT_OF_RANGE
        return if (value in 1..65535) null else PortProblem.OUT_OF_RANGE
    }

    fun check(host: String, port: String): ServerAddressCheck {
        val trimmedHost = host.trim()
        val trimmedPort = port.trim()
        val portProblem = portProblem(trimmedPort)
        return ServerAddressCheck(
            host = trimmedHost,
            port = if (portProblem == null) trimmedPort.toInt() else null,
            hostProblem = hostProblem(trimmedHost),
            portProblem = portProblem,
        )
    }

    /** IPv4, a host name, or an IPv6 address in brackets. */
    fun isValidHost(host: String): Boolean {
        if (host.startsWith("[") || host.endsWith("]")) {
            if (!host.startsWith("[") || !host.endsWith("]")) return false
            val body = host.substring(1, host.length - 1)
            return body.count { it == ':' } >= 2 && ipv6Body.matches(body)
        }
        if (host.length > 253) return false
        val labels = host.removeSuffix(".").split('.')
        if (labels.any { !label.matches(it) }) return false
        // All-numeric labels mean the user meant an IPv4 address: it must be a whole, valid one.
        if (labels.all { part -> part.all(Char::isDigit) }) {
            return labels.size == 4 && labels.all { it.length <= 3 && it.toInt() in 0..255 }
        }
        return true
    }
}

/** What "Save and test" found. Every case has its own sentence on screen. */
sealed interface ServerTestResult {
    /** Responds as an enhancement server. [model] is the server's display name of its model. */
    data class Connected(val model: String?, val latencyMs: Long) : ServerTestResult

    /** Responds as an enhancement server that says it can't enhance yet (model or files missing). */
    data class NotReady(val latencyMs: Long) : ServerTestResult

    data class Failed(val cause: FailCause, val httpCode: Int? = null, val detail: String? = null) : ServerTestResult
}

/**
 * The four strategies as two plain questions (proposal 2.4.5): what is sent (the image or its
 * link) and how (one at a time or in batches). The screen still writes the same integer.
 */
object RemoteStrategyChoice {
    fun sendsLink(strategy: Int): Boolean =
        strategy == RemoteUpscaleStrategy.URL || strategy == RemoteUpscaleStrategy.BATCH_URL

    fun batched(strategy: Int): Boolean =
        strategy == RemoteUpscaleStrategy.BATCH_IMAGE || strategy == RemoteUpscaleStrategy.BATCH_URL

    fun strategy(sendLink: Boolean, batch: Boolean): Int = when {
        sendLink && batch -> RemoteUpscaleStrategy.BATCH_URL
        sendLink -> RemoteUpscaleStrategy.URL
        batch -> RemoteUpscaleStrategy.BATCH_IMAGE
        else -> RemoteUpscaleStrategy.IMAGE
    }
}

object ServerTestRules {

    /**
     * Fields of `/status` that only an enhancement server sends. A JSON answer with none of them
     * comes from some other service on that port.
     */
    val UPSCALER_STATUS_KEYS = setOf(
        "upscaler_ready",
        "binaries_ready",
        "model",
        "model_display_name",
        "scale",
        "noise",
        "gpu",
        "uptime_seconds",
        "requests_processed",
        "input_formats",
    )

    /**
     * Classifies a `/status` answer. [status] is the parsed JSON object, or null when the body was
     * not a JSON object at all.
     */
    fun classify(httpCode: Int, status: Map<String, Any?>?, latencyMs: Long): ServerTestResult = when {
        httpCode !in 200..299 -> ServerTestResult.Failed(failCauseForHttpStatus(httpCode), httpCode)
        status == null || status.keys.none { it in UPSCALER_STATUS_KEYS } ->
            ServerTestResult.Failed(FailCause.WRONG_SERVICE, httpCode)
        // Only an explicit false counts: older servers omit the fields.
        status["upscaler_ready"] == false || status["binaries_ready"] == false -> ServerTestResult.NotReady(latencyMs)
        else -> ServerTestResult.Connected(modelName(status), latencyMs)
    }

    /**
     * One name for the model everywhere: the server's display name, else its id. Batch K (mockup
     * 11): with its scale, "Real-ESRGAN Anime ×2", when the server reports one above 1.
     */
    fun modelName(status: Map<String, Any?>): String? {
        val name = (status["model_display_name"] as? String)?.takeIf(String::isNotBlank)
            ?: (status["model"] as? String)?.takeIf(String::isNotBlank)
            ?: return null
        val scale = (status["scale"] as? Number)?.toInt()?.takeIf { it > 1 } ?: return name
        return if (name.contains("×") || name.contains("x$scale", ignoreCase = true)) name else "$name ×$scale"
    }

    /**
     * "Nobody answers" and "didn't answer in time" add the usual port as a hint when another one
     * was used: a firewall that drops a wrong port gives a timeout, not a refusal.
     */
    fun suggestsDefaultPort(result: ServerTestResult, port: Int): Boolean =
        result is ServerTestResult.Failed &&
            (result.cause == FailCause.CONNECTION_REFUSED || result.cause == FailCause.TIMEOUT) &&
            port != ServerAddress.DEFAULT_PORT

    /** The same answer, written into the progress store so the reader's indicator agrees. */
    fun toServerState(result: ServerTestResult, hostPort: String): ServerState? = when (result) {
        is ServerTestResult.Connected, is ServerTestResult.NotReady -> ServerState.Ok
        is ServerTestResult.Failed -> when {
            result.cause == FailCause.NOT_CONFIGURED -> ServerState.NotConfigured
            result.cause.isServerUnreachable -> ServerState.Offline(hostPort, result.cause)
            else -> null
        }
    }
}
// MIKO <--
