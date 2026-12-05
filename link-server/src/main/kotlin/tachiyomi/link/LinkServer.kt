// MIKO --> Link: the Ktor CIO server.
package tachiyomi.link

import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import tachiyomi.link.api.StopReason
import tachiyomi.link.internal.LinkRuntime
import tachiyomi.link.internal.linkModule
import java.net.BindException

/** Lifecycle of the server. */
sealed interface LinkServerState {

    /** Not listening. */
    data object Stopped : LinkServerState

    /** Binding the port. */
    data object Starting : LinkServerState

    /** Listening on [address]:[port]. */
    data class Running(val address: String, val port: Int) : LinkServerState

    /** Failed to start or crashed; [portInUse] lets the app propose another port. */
    data class Error(val message: String, val portInUse: Boolean = false) : LinkServerState
}

/** A pairing code on screen and when it stops working (epoch ms). */
data class LinkPairingCode(val code: String, val expiresAt: Long)

/**
 * Serves the web app, `/api/v1`, `/api/v1/ws` and `/img`. It listens on every interface but answers
 * only private-network peers whose `Host` is the Wi-Fi address ([LinkServerConfig.bindAddress]).
 * [start] and [stop] are idempotent and may be called from any coroutine.
 */
class LinkServer(
    private val backend: LinkBackend,
    private val pairingStore: LinkPairingStore,
    private val config: LinkServerConfig,
    private val assets: LinkAssetSource,
) {

    private val runtime = LinkRuntime(backend, pairingStore, config, assets)
    private val lifecycle = Mutex()
    private var server: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null

    private val _state = MutableStateFlow<LinkServerState>(LinkServerState.Stopped)

    /** Current lifecycle state. */
    val state: StateFlow<LinkServerState> get() = _state.asStateFlow()

    /** Epoch ms of the last authenticated request or WebSocket frame; drives auto-stop. */
    val lastActivity: StateFlow<Long> get() = runtime.lastActivity

    /** Ids of devices with an open WebSocket; drives the notification count and the Wi-Fi lock. */
    val connectedDevices: StateFlow<Set<String>> get() = runtime.connectedDevices

    /** The code currently accepted by `POST /pair`, or null when pairing is closed. */
    val pairingCode: StateFlow<LinkPairingCode?> get() = runtime.pairing.code

    // MIKO --> Link fix round (item 9): lets the phone show the pairing lockout.
    /**
     * Epoch ms at which the current pairing lockout ends (`POST /pair` answers `pairing_locked`
     * until then), or null when pairing is not locked. It is set when the last allowed wrong code
     * starts a lockout and reset on [start]; once the time has passed it turns null only on the next
     * [openPairing] or `POST /pair`, so compare it with the clock to show a countdown.
     */
    val pairingLockedUntil: StateFlow<Long?> get() = runtime.pairing.lockedUntilFlow
    // MIKO <--

    /** Binds and starts serving; returns once [state] is Running or Error. */
    suspend fun start() {
        lifecycle.withLock {
            if (server != null) return
            _state.value = LinkServerState.Starting
            runtime.onStart()
            var candidate: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null
            try {
                val created = embeddedServer(CIO, port = config.port, host = ALL_INTERFACES) {
                    linkModule(runtime)
                }
                candidate = created
                created.startSuspend(wait = false)
                val port = created.engine.resolvedConnectors().firstOrNull()?.port ?: config.port
                runtime.boundPort = port
                server = created
                _state.value = LinkServerState.Running(config.bindAddress ?: ALL_INTERFACES, port)
            } catch (e: CancellationException) {
                candidate?.let { releaseQuietly(it) }
                _state.value = LinkServerState.Stopped
                throw e
            } catch (e: Throwable) {
                candidate?.let { releaseQuietly(it) }
                val portInUse = e.isBindFailure()
                val reason = if (portInUse) {
                    "Port ${config.port} is already in use"
                } else {
                    "Could not start Link: ${e.message ?: e::class.java.simpleName}"
                }
                _state.value = LinkServerState.Error(reason, portInUse)
            }
        }
    }

    /** Sends `link.stopping` with [reason], closes every socket and releases the port. */
    suspend fun stop(reason: StopReason = StopReason.USER) {
        withContext(NonCancellable) {
            lifecycle.withLock {
                val running = server
                server = null
                runtime.pairing.close()
                if (running == null) {
                    _state.value = LinkServerState.Stopped
                    return@withLock
                }
                runtime.stopping = true
                runtime.closeAllSockets(reason)
                releaseQuietly(running)
                _state.value = LinkServerState.Stopped
            }
        }
    }

    /** Issues a fresh single-use code (Link screen open, app unlocked). */
    fun openPairing(): LinkPairingCode = runtime.pairing.open()

    /** Invalidates the current code (Link screen left). */
    fun closePairing() {
        runtime.pairing.close()
    }

    private suspend fun releaseQuietly(server: EmbeddedServer<*, *>) {
        try {
            server.stopSuspend(GRACE_PERIOD_MS, STOP_TIMEOUT_MS)
        } catch (e: Exception) {
            // Already released.
        }
    }

    private fun Throwable.isBindFailure(): Boolean {
        var current: Throwable? = this
        var depth = 0
        while (current != null && depth < MAX_CAUSE_DEPTH) {
            if (current is BindException) return true
            if (current.message?.contains("address already in use", ignoreCase = true) == true) return true
            current = current.cause
            depth++
        }
        return false
    }

    private companion object {
        const val ALL_INTERFACES = "0.0.0.0"
        const val GRACE_PERIOD_MS = 500L
        const val STOP_TIMEOUT_MS = 2_000L
        const val MAX_CAUSE_DEPTH = 8
    }
}
// MIKO <--
