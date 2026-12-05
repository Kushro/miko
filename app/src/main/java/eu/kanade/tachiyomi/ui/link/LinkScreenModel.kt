// MIKO --> Link: state of More › Link (docs/features/link/en.md).
package eu.kanade.tachiyomi.ui.link

import android.app.Application
import android.content.Context
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.link.LinkPreferences
import eu.kanade.presentation.more.link.LinkUiState
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.link.service.LinkController
import eu.kanade.tachiyomi.link.service.LinkState
import eu.kanade.tachiyomi.link.service.linkWifiConnected
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.link.LinkPairedDevice
import tachiyomi.link.api.LinkScope
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class LinkScreenModel(
    private val app: Application = Injekt.get(),
    private val controller: LinkController = Injekt.get(),
    private val preferences: LinkPreferences = Injekt.get(),
    private val securityPreferences: SecurityPreferences = Injekt.get(),
) : StateScreenModel<LinkUiState>(LinkUiState()) {

    /** The app lock was passed once on this visit; it is not asked again until the screen is left. */
    private var unlocked = false

    init {
        screenModelScope.launch {
            controller.state.collect { link ->
                mutableState.update {
                    it.copy(
                        link = link,
                        // A new run starts with pairing closed.
                        codeRequested = it.codeRequested && link is LinkState.Running,
                    )
                }
            }
        }
        screenModelScope.launch {
            controller.connectedDevices.collect { connected -> mutableState.update { it.copy(connected = connected) } }
        }
        screenModelScope.launch {
            controller.pairingCode.collect { code -> mutableState.update { it.copy(code = code) } }
        }
        screenModelScope.launch {
            controller.pairingLockedUntil.collect { until ->
                mutableState.update { it.copy(pairingLockedUntil = until) }
            }
        }
        screenModelScope.launch {
            flow { emitAll(controller.devices) }
                .catch { logcat(LogPriority.ERROR, it) { "Link: paired devices unavailable" } }
                .collect { devices ->
                    mutableState.update { state -> state.copy(devices = devices.sortedByDescending { it.lastSeen }) }
                }
        }
        screenModelScope.launch {
            app.linkWifiConnected().collect { wifi -> mutableState.update { it.copy(wifiConnected = wifi) } }
        }
        screenModelScope.launch {
            preferences.autoStopMinutes().changes().collect { minutes ->
                mutableState.update { it.copy(autoStopMinutes = minutes) }
            }
        }
    }

    /** True when the app lock is on and was not passed yet on this visit. */
    fun needsUnlock(): Boolean = securityPreferences.useAuthenticator().get() && !unlocked

    fun onUnlocked() {
        unlocked = true
    }

    /** Must run inside a user action (Android 12+ foreground-service rule). */
    fun turnOn(context: Context) {
        controller.requestStart(context)
    }

    fun turnOff() {
        mutableState.update { it.copy(codeRequested = false) }
        controller.requestStop()
    }

    /** Opens pairing with a fresh code (after the unlock). */
    fun showCode() {
        val code = controller.openPairing()
        mutableState.update { it.copy(codeRequested = code != null, code = code ?: it.code) }
    }

    /** Leaving the screen closes pairing: a code only works while it is on screen. */
    fun closePairing() {
        controller.closePairing()
        mutableState.update { it.copy(codeRequested = false) }
    }

    fun toggleScope(device: LinkPairedDevice) {
        val scope = if (device.scope == LinkScope.FULL) LinkScope.READ_ONLY else LinkScope.FULL
        screenModelScope.launchIO { controller.setScope(device.id, scope) }
    }

    fun revoke(device: LinkPairedDevice) {
        screenModelScope.launchIO { controller.revoke(device.id) }
    }

    fun usePort(port: Int) {
        preferences.port().set(port)
        controller.dismissError()
    }

    fun dismissError() {
        controller.dismissError()
    }

    override fun onDispose() {
        controller.closePairing()
        super.onDispose()
    }
}
// MIKO <--
