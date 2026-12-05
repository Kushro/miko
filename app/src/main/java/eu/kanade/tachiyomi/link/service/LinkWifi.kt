// MIKO --> Link: the Wi-Fi network Link binds to, the free-port probe and the radio/CPU locks.
package eu.kanade.tachiyomi.link.service

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.PowerManager
import androidx.core.content.getSystemService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.ServerSocket

/** The Wi-Fi network Link serves on and its IPv4 address. */
data class LinkWifiNetwork(val network: Network, val address: String)

/**
 * Holds a [ConnectivityManager.requestNetwork] request for a Wi-Fi network while Link runs, so the
 * server binds to the Wi-Fi address (never 0.0.0.0, never mobile data or a VPN) and Link learns
 * when the phone leaves that network.
 */
internal class LinkWifiBinding(context: Context) {

    private val connectivityManager = context.getSystemService<ConnectivityManager>()!!
    private var callback: ConnectivityManager.NetworkCallback? = null
    private var current: Network? = null

    private val _lost = MutableStateFlow(false)

    /** True once the bound Wi-Fi network went away. */
    val lost: StateFlow<Boolean> = _lost.asStateFlow()

    /**
     * Requests a Wi-Fi network and waits up to [timeoutMs] for it. Null when the phone is not on
     * Wi-Fi or the network has no IPv4 address; the request is released in that case.
     */
    suspend fun acquire(timeoutMs: Long = WIFI_TIMEOUT_MS): LinkWifiNetwork? {
        release()
        _lost.value = false
        val available = CompletableDeferred<Network>()
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            // A home network without internet access is still a fine LAN for Link.
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                available.complete(network)
            }

            override fun onLost(network: Network) {
                if (network == current) _lost.value = true
            }
        }
        try {
            connectivityManager.requestNetwork(request, networkCallback)
        } catch (_: RuntimeException) {
            // SecurityException without CHANGE_NETWORK_STATE, or too many requests.
            return null
        }
        callback = networkCallback
        val network = withTimeoutOrNull(timeoutMs) { available.await() }
        val address = network?.let(::ipv4Of)
        if (network == null || address == null) {
            release()
            return null
        }
        current = network
        return LinkWifiNetwork(network, address)
    }

    /** Drops the network request. */
    fun release() {
        callback?.let { runCatching { connectivityManager.unregisterNetworkCallback(it) } }
        callback = null
        current = null
    }

    private fun ipv4Of(network: Network): String? =
        connectivityManager.getLinkProperties(network)
            ?.linkAddresses
            ?.map { it.address }
            ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress && !it.isLinkLocalAddress }
            ?.hostAddress

    companion object {
        private const val WIFI_TIMEOUT_MS = 5_000L
    }
}

/** True while the phone is on any Wi-Fi network; for the Link screen's "before you turn it on" rows. */
fun Context.linkWifiConnected(): Flow<Boolean> = callbackFlow {
    val connectivityManager = getSystemService<ConnectivityManager>()!!
    val networks = mutableSetOf<Network>()
    val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            networks += network
            trySend(networks.isNotEmpty())
        }

        override fun onLost(network: Network) {
            networks -= network
            trySend(networks.isNotEmpty())
        }
    }
    trySend(false)
    val request = NetworkRequest.Builder()
        .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
        .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .build()
    connectivityManager.registerNetworkCallback(request, networkCallback)
    awaitClose { runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) } }
}.distinctUntilChanged()

/** Port checks done before the server starts, so a taken port can propose another one. */
object LinkPorts {

    /** How far past the configured port [nextFree] looks. */
    private const val SEARCH_SPAN = 50
    private const val MAX_PORT = 65535

    fun isFree(address: String, port: Int): Boolean = try {
        ServerSocket().use {
            it.reuseAddress = true
            it.bind(InetSocketAddress(address, port))
        }
        true
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }

    /** The first free port after [port], or null if none of the next few is free. */
    fun nextFree(address: String, port: Int): Int? =
        ((port + 1)..minOf(port + SEARCH_SPAN, MAX_PORT)).firstOrNull { isFree(address, it) }
}

/**
 * A Wi-Fi lock plus a partial wake lock, held only while at least one browser is connected, so the
 * phone keeps answering with the screen off without draining the battery when nobody uses Link.
 */
internal class LinkLocks(context: Context) {

    @Suppress("DEPRECATION")
    private val wifiLock: WifiManager.WifiLock? = context.applicationContext.getSystemService<WifiManager>()
        // FULL_HIGH_PERF is the mode that keeps the radio awake with the screen off; LOW_LATENCY
        // only applies while the app is in the foreground with the screen on.
        ?.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, TAG)
        ?.apply { setReferenceCounted(false) }

    private val wakeLock: PowerManager.WakeLock? = context.getSystemService<PowerManager>()
        ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, TAG)
        ?.apply { setReferenceCounted(false) }

    @SuppressLint("WakelockTimeout")
    fun hold(held: Boolean) {
        if (!held) {
            release()
            return
        }
        wifiLock?.let { if (!it.isHeld) it.acquire() }
        // Released as soon as the last browser disconnects or Link stops.
        wakeLock?.let { if (!it.isHeld) it.acquire() }
    }

    fun release() {
        wifiLock?.let { if (it.isHeld) runCatching { it.release() } }
        wakeLock?.let { if (it.isHeld) runCatching { it.release() } }
    }

    private companion object {
        const val TAG = "Miko:Link"
    }
}
// MIKO <--
