// MIKO --> Link: the Ktor CIO server. Contract only; the implementation lands with W1.
package tachiyomi.link

import kotlinx.coroutines.flow.StateFlow
import tachiyomi.link.api.StopReason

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

/** Serves the web app, `/api/v1`, `/api/v1/ws` and `/img` on the Wi-Fi interface only. */
class LinkServer(
    private val backend: LinkBackend,
    private val pairingStore: LinkPairingStore,
    private val config: LinkServerConfig,
    private val assets: LinkAssetSource,
) {

    /** Current lifecycle state. */
    val state: StateFlow<LinkServerState> get() = TODO()

    /** Epoch ms of the last authenticated request or WebSocket frame; drives auto-stop. */
    val lastActivity: StateFlow<Long> get() = TODO()

    /** Ids of devices with an open WebSocket; drives the notification count and the Wi-Fi lock. */
    val connectedDevices: StateFlow<Set<String>> get() = TODO()

    /** The code currently accepted by `POST /pair`, or null when pairing is closed. */
    val pairingCode: StateFlow<LinkPairingCode?> get() = TODO()

    /** Binds and starts serving; returns once [state] is Running or Error. */
    suspend fun start(): Unit = TODO()

    /** Sends `link.stopping` with [reason], closes every socket and releases the port. */
    suspend fun stop(reason: StopReason = StopReason.USER): Unit = TODO()

    /** Issues a fresh single-use code (Link screen open, app unlocked). */
    fun openPairing(): LinkPairingCode = TODO()

    /** Invalidates the current code (Link screen left). */
    fun closePairing(): Unit = TODO()
}
// MIKO <--
