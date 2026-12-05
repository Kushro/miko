// MIKO --> Link: per-server state shared by the Ktor module and LinkServer (activity, sockets, pairing).
package tachiyomi.link.internal

import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.close
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import tachiyomi.link.LinkAssetSource
import tachiyomi.link.LinkBackend
import tachiyomi.link.LinkPairingStore
import tachiyomi.link.LinkServerConfig
import tachiyomi.link.api.LinkEvent
import tachiyomi.link.api.StopReason
import java.util.concurrent.ConcurrentHashMap

/**
 * Everything the routes need besides Ktor: the collaborators, the clock, and the mutable state the
 * phone observes. One instance lives as long as its [tachiyomi.link.LinkServer].
 */
internal class LinkRuntime(
    val backend: LinkBackend,
    val pairingStore: LinkPairingStore,
    val config: LinkServerConfig,
    val assets: LinkAssetSource,
    val clock: () -> Long = System::currentTimeMillis,
) {
    val pairing = PairingGate(config, clock)

    /** Port actually listened on; the Host check compares against it. */
    @Volatile
    var boundPort: Int = config.port

    private val _lastActivity = MutableStateFlow(clock())
    val lastActivity: StateFlow<Long> = _lastActivity.asStateFlow()

    private val _connectedDevices = MutableStateFlow<Set<String>>(emptySet())
    val connectedDevices: StateFlow<Set<String>> = _connectedDevices.asStateFlow()

    private val socketLock = Any()
    private val sockets = LinkedHashMap<WebSocketSession, String>()
    private val lastTouch = ConcurrentHashMap<String, Long>()

    /** True while [closeAllSockets] runs: new sockets are refused. */
    @Volatile
    var stopping: Boolean = false

    fun markActivity() {
        _lastActivity.value = clock()
    }

    /** Records activity of [deviceId] in the store, at most once a minute. */
    suspend fun touchDevice(deviceId: String) {
        val now = clock()
        val previous = lastTouch[deviceId]
        if (previous != null && now - previous < TOUCH_INTERVAL_MS) return
        lastTouch[deviceId] = now
        try {
            pairingStore.touch(deviceId, now)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Bookkeeping only; a failing store must not fail the request.
        }
    }

    fun registerSocket(session: WebSocketSession, deviceId: String) = synchronized(socketLock) {
        sockets[session] = deviceId
        _connectedDevices.value = sockets.values.toSet()
    }

    fun unregisterSocket(session: WebSocketSession) = synchronized(socketLock) {
        sockets.remove(session)
        _connectedDevices.value = sockets.values.toSet()
    }

    /** Sends `link.stopping` to every socket and closes it with 1001, each bounded in time. */
    suspend fun closeAllSockets(reason: StopReason) {
        val open = synchronized(socketLock) { sockets.keys.toList() }
        val frame = LinkJson.encodeToString(LinkEvent.serializer(), LinkEvent.LinkStopping(reason))
        coroutineScope {
            open.forEach { session ->
                launch {
                    withTimeoutOrNull(SOCKET_CLOSE_TIMEOUT_MS) {
                        try {
                            session.send(Frame.Text(frame))
                            session.close(CloseReason(CloseReason.Codes.GOING_AWAY, "Link stopping"))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            // Already gone.
                        }
                    }
                }
            }
        }
        synchronized(socketLock) {
            sockets.clear()
            _connectedDevices.value = emptySet()
        }
    }

    /** Called when a run starts: fresh pairing state and activity clock. */
    fun onStart() {
        stopping = false
        pairing.resetRun()
        lastTouch.clear()
        markActivity()
    }

    private companion object {
        const val TOUCH_INTERVAL_MS = 60_000L
        const val SOCKET_CLOSE_TIMEOUT_MS = 1_000L
    }
}
// MIKO <--
