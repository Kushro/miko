// MIKO --> Link: the foreground service that keeps the LinkServer alive (type connectedDevice).
package eu.kanade.tachiyomi.link

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import eu.kanade.domain.link.LinkPreferences
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.link.service.LinkController
import eu.kanade.tachiyomi.link.service.LinkNotifier
import eu.kanade.tachiyomi.link.service.LinkState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.link.api.StopReason
import uy.kohesive.injekt.injectLazy

/**
 * Runs while Link is on. Android 14+ requires one prerequisite for `connectedDevice`;
 * `CHANGE_NETWORK_STATE` (declared in the manifest, a normal permission, and really used for
 * `requestNetwork`) satisfies it. It is only ever started from a tap on the Link screen
 * ([LinkController.requestStart]), which Android 12+ allows; the notification's Stop goes through
 * [stopIntent].
 */
class LinkService : Service() {

    private val controller: LinkController by injectLazy()
    private val preferences: LinkPreferences by injectLazy()
    private val notifier by lazy { LinkNotifier(this) }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observer: Job? = null
    private var inForeground = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                controller.requestStop(StopReason.USER)
                if (!inForeground) stopSelf()
            }
            else -> {
                if (!enterForeground()) {
                    controller.onForegroundRefused()
                    stopSelf()
                    return START_NOT_STICKY
                }
                notifier.dismissStopped()
                controller.onServiceStarting()
                observe()
                scope.launch(Dispatchers.IO) { controller.start() }
            }
        }
        return START_NOT_STICKY
    }

    private fun enterForeground(): Boolean {
        if (inForeground) return true
        return try {
            ServiceCompat.startForeground(
                this,
                Notifications.ID_LINK_RUNNING,
                notifier.starting(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                } else {
                    0
                },
            )
            inForeground = true
            true
        } catch (e: Exception) {
            // ForegroundServiceStartNotAllowedException or a missing prerequisite (SecurityException).
            logcat(LogPriority.ERROR, e) { "Link: startForeground refused" }
            false
        }
    }

    private fun observe() {
        if (observer?.isActive == true) return
        observer = scope.launch {
            combine(
                controller.state.dropWhile { it is LinkState.Off },
                controller.connectedDevices,
                preferences.autoStopMinutes().changes(),
            ) { state, connected, autoStop -> Triple(state, connected.size, autoStop) }
                .collect { (state, connected, autoStop) ->
                    when (state) {
                        is LinkState.Running -> notifier.running(state, connected, autoStop).let {
                            ServiceCompat.startForeground(
                                this@LinkService,
                                Notifications.ID_LINK_RUNNING,
                                it,
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                                } else {
                                    0
                                },
                            )
                        }
                        LinkState.Starting -> Unit
                        is LinkState.Off -> {
                            state.reason?.let(notifier::showStopped)
                            finish()
                        }
                        is LinkState.Failed -> finish()
                    }
                }
        }
    }

    private fun finish() {
        observer?.cancel()
        observer = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        inForeground = false
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        // Killed or stopped by the system while Link still ran: stop the server too.
        val state = controller.state.value
        if (state is LinkState.Running || state is LinkState.Starting) controller.requestStop(StopReason.ERROR)
        super.onDestroy()
    }

    companion object {
        private const val ACTION_START = "app.miko.link.START"
        private const val ACTION_STOP = "app.miko.link.STOP"

        fun startIntent(context: Context): Intent =
            Intent(context, LinkService::class.java).setAction(ACTION_START)

        fun stopIntent(context: Context): Intent =
            Intent(context, LinkService::class.java).setAction(ACTION_STOP)
    }
}
// MIKO <--
