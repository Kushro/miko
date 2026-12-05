// MIKO --> Link: owns the running LinkServer and everything around it (docs/features/link/en.md).
package eu.kanade.tachiyomi.link.service

import android.app.Application
import android.content.Context
import androidx.core.content.ContextCompat
import eu.kanade.domain.link.LinkPreferences
import eu.kanade.tachiyomi.link.LinkService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.link.LinkAssetSource
import tachiyomi.link.LinkBackend
import tachiyomi.link.LinkPairedDevice
import tachiyomi.link.LinkPairingCode
import tachiyomi.link.LinkPairingStore
import tachiyomi.link.LinkServer
import tachiyomi.link.LinkServerConfig
import tachiyomi.link.LinkServerState
import tachiyomi.link.api.LinkScope
import tachiyomi.link.api.StopReason
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** What the phone shows about Link: the More row, the Link screen and the notification. */
sealed interface LinkState {

    /** Not running. [reason] says why it last stopped (null before the first run). */
    data class Off(val reason: StopReason? = null) : LinkState

    /** Binding to Wi-Fi and starting the server. */
    data object Starting : LinkState

    /** Serving on `http://[address]:[port]` since [since] (epoch ms). */
    data class Running(val address: String, val port: Int, val since: Long) : LinkState {
        val url: String get() = "http://$address:$port"
    }

    /** Could not start; Link is off again. */
    data class Failed(val error: LinkStartError) : LinkState
}

/** Why Link could not start. */
sealed interface LinkStartError {

    /** The phone is not on a Wi-Fi network. */
    data object NoWifi : LinkStartError

    /** [port] is taken; [suggestedPort] is the next free one, if any. */
    data class PortInUse(val port: Int, val suggestedPort: Int?) : LinkStartError

    /** Android refused to start the foreground service (it was not started from a user action). */
    data object NotAllowed : LinkStartError

    data class Other(val message: String) : LinkStartError
}

/**
 * Starts and stops the [LinkServer] (one instance per run, because [LinkServerConfig] is fixed
 * at construction), binds it to the Wi-Fi network, holds the Wi-Fi and wake locks while a browser
 * is connected, and stops Link when it is idle or the phone leaves Wi-Fi.
 *
 * [LinkService] calls [start] and [stop]; the UI calls [requestStart] (only ever from a user action,
 * so Android 12+ lets the foreground service start) and [requestStop].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LinkController(
    private val app: Application,
    private val preferences: LinkPreferences,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val wifi = LinkWifiBinding(app)
    private val locks = LinkLocks(app)

    private val server = MutableStateFlow<LinkServer?>(null)
    private var runJob: Job? = null

    private val _state = MutableStateFlow<LinkState>(LinkState.Off())
    val state: StateFlow<LinkState> = _state.asStateFlow()

    /** Ids of the devices with an open WebSocket right now. */
    val connectedDevices: StateFlow<Set<String>> = server
        .flatMapLatest { it?.connectedDevices ?: flowOf(emptySet()) }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    /** The code on screen, or null when pairing is closed (or Link is off). */
    val pairingCode: StateFlow<LinkPairingCode?> = server
        .flatMapLatest { it?.pairingCode ?: flowOf(null) }
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** Epoch ms when the pairing lockout ends, or null when pairing is not locked (or Link is off). */
    val pairingLockedUntil: StateFlow<Long?> = server
        .flatMapLatest { it?.pairingLockedUntil ?: flowOf(null) }
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** W2 registers the store; resolved lazily so DI order does not matter. */
    private val pairingStore: LinkPairingStore by lazy { Injekt.get() }

    /** Every paired browser, live. */
    val devices: Flow<List<LinkPairedDevice>> get() = pairingStore.devices

    init {
        // A process that died while Link ran must not look "on": Android 12+ would not let us
        // restart the foreground service from here anyway.
        if (preferences.enabled().get()) preferences.enabled().set(false)
    }

    // ---- UI ----

    /**
     * Turns Link on. Call only from a user action (a tap on the Link screen): Android 12+ refuses
     * to start a foreground service from the background.
     */
    fun requestStart(context: Context) {
        if (_state.value is LinkState.Running || _state.value is LinkState.Starting) return
        _state.value = LinkState.Starting
        try {
            ContextCompat.startForegroundService(context, LinkService.startIntent(context))
        } catch (e: IllegalStateException) {
            // ForegroundServiceStartNotAllowedException (API 31+) extends IllegalStateException.
            logcat(LogPriority.ERROR, e) { "Link: foreground service start refused" }
            _state.value = LinkState.Failed(LinkStartError.NotAllowed)
        } catch (e: SecurityException) {
            logcat(LogPriority.ERROR, e) { "Link: foreground service start refused" }
            _state.value = LinkState.Failed(LinkStartError.NotAllowed)
        }
    }

    /** Turns Link off (screen switch or the notification's Stop). */
    fun requestStop(reason: StopReason = StopReason.USER) {
        scope.launch { stop(reason) }
    }

    /** Clears a [LinkState.Failed] once the screen has shown it. */
    fun dismissError() {
        if (_state.value is LinkState.Failed) _state.value = LinkState.Off()
    }

    /** Opens pairing with a fresh code; null when Link is not running. */
    fun openPairing(): LinkPairingCode? = server.value?.openPairing()

    /** Closes pairing (Link screen left). */
    fun closePairing() {
        server.value?.closePairing()
    }

    suspend fun revoke(deviceId: String) = pairingStore.revoke(deviceId)

    suspend fun setScope(deviceId: String, scope: LinkScope) = pairingStore.setScope(deviceId, scope)

    // ---- LinkService ----

    /** Marks a start in progress before the service runs [start]; also covers a service restart. */
    internal fun onServiceStarting() {
        if (_state.value !is LinkState.Running) _state.value = LinkState.Starting
    }

    /** Reports that Android refused `startForeground`. */
    internal fun onForegroundRefused() {
        _state.value = LinkState.Failed(LinkStartError.NotAllowed)
        preferences.enabled().set(false)
    }

    /** Binds to Wi-Fi, checks the port and starts the server. Returns once Running or Failed. */
    suspend fun start() = mutex.withLock {
        if (server.value != null) return@withLock
        _state.value = LinkState.Starting

        val network = wifi.acquire()
        if (network == null) {
            fail(LinkStartError.NoWifi)
            return@withLock
        }

        val port = preferences.port().get()
        val portFree = withContext(Dispatchers.IO) { LinkPorts.isFree(network.address, port) }
        if (!portFree) {
            val suggested = withContext(Dispatchers.IO) { LinkPorts.nextFree(network.address, port) }
            wifi.release()
            fail(LinkStartError.PortInUse(port, suggested))
            return@withLock
        }

        val linkServer = try {
            LinkServer(
                backend = Injekt.get<LinkBackend>(),
                pairingStore = pairingStore,
                config = buildConfig(network.address, port),
                assets = Injekt.get<LinkAssetSource>(),
            )
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Link: could not build the server" }
            wifi.release()
            fail(LinkStartError.Other(e.message ?: e.javaClass.simpleName))
            return@withLock
        }

        try {
            linkServer.start()
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Link: server failed to start" }
        }

        when (val serverState = linkServer.state.value) {
            is LinkServerState.Running -> {
                server.value = linkServer
                preferences.enabled().set(true)
                val since = System.currentTimeMillis()
                _state.value = LinkState.Running(serverState.address, serverState.port, since)
                runJob = scope.launch { watch(linkServer, since) }
            }
            is LinkServerState.Error -> {
                runCatching { linkServer.stop(StopReason.ERROR) }
                wifi.release()
                val error = if (serverState.portInUse) {
                    val suggested = withContext(Dispatchers.IO) { LinkPorts.nextFree(network.address, port) }
                    LinkStartError.PortInUse(port, suggested)
                } else {
                    LinkStartError.Other(serverState.message)
                }
                fail(error)
            }
            else -> {
                runCatching { linkServer.stop(StopReason.ERROR) }
                wifi.release()
                fail(LinkStartError.Other(serverState.toString()))
            }
        }
    }

    /** Stops the server, releases the locks and the Wi-Fi request. */
    suspend fun stop(reason: StopReason) = mutex.withLock {
        runJob?.cancel()
        runJob = null
        val running = server.value
        server.value = null
        if (running != null) {
            runCatching { running.stop(reason) }
                .onFailure { logcat(LogPriority.ERROR, it) { "Link: error while stopping" } }
        }
        locks.release()
        wifi.release()
        preferences.enabled().set(false)
        if (_state.value !is LinkState.Failed) _state.value = LinkState.Off(reason)
    }

    private fun fail(error: LinkStartError) {
        logcat(LogPriority.WARN) { "Link: could not start: $error" }
        preferences.enabled().set(false)
        _state.value = LinkState.Failed(error)
    }

    private fun buildConfig(address: String, port: Int) = LinkServerConfig(
        port = port,
        bindAddress = address,
        codeExpirySeconds = preferences.codeExpiryMinutes().get() * 60,
        maxAttempts = preferences.maxAttempts().get(),
        lockoutSeconds = preferences.lockoutSeconds().get(),
        defaultScope = preferences.defaultScope().get(),
        showHiddenCategories = preferences.showHiddenCategories().get(),
    )

    /** Everything that runs while Link is on; cancelled by [stop]. */
    private suspend fun watch(linkServer: LinkServer, since: Long) = coroutineScope {
        // Locks only while a browser is connected.
        var lastBusy = since
        launch {
            linkServer.connectedDevices.collect { connected ->
                locks.hold(connected.isNotEmpty())
                lastBusy = System.currentTimeMillis()
            }
        }

        // The server crashed or stopped on its own.
        launch {
            linkServer.state
                .filter { it is LinkServerState.Error || it is LinkServerState.Stopped }
                .first()
            requestStop(StopReason.ERROR)
        }

        // Leaving the Wi-Fi network: the address is gone, so the server is unreachable anyway.
        launch {
            wifi.lost.filter { it }.first()
            if (preferences.stopOnWifiLost().get()) requestStop(StopReason.WIFI_LOST)
        }

        // Auto-stop after N minutes with no connected browser and no request.
        launch {
            while (isActive) {
                delay(AUTO_STOP_TICK_MS)
                val minutes = preferences.autoStopMinutes().get()
                if (minutes <= 0) continue
                if (linkServer.connectedDevices.value.isNotEmpty()) {
                    lastBusy = System.currentTimeMillis()
                    continue
                }
                val idleSince = maxOf(lastBusy, linkServer.lastActivity.value)
                if (System.currentTimeMillis() - idleSince >= minutes * 60_000L) {
                    requestStop(StopReason.IDLE)
                    break
                }
            }
        }
    }

    private companion object {
        const val AUTO_STOP_TICK_MS = 30_000L
    }
}
// MIKO <--
