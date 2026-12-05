// MIKO --> Link: the persistent "Link active" notification and the "Link stopped" one.
package eu.kanade.tachiyomi.link.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.link.LinkService
import eu.kanade.tachiyomi.util.system.cancelNotification
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.notify
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.miko.MKMR
import tachiyomi.link.api.StopReason

internal class LinkNotifier(private val context: Context) {

    private val openApp: PendingIntent? by lazy {
        context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
    }

    private val stopAction: PendingIntent by lazy {
        PendingIntent.getService(
            context,
            0,
            LinkService.stopIntent(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    /** Shown at once when the service starts, before the address is known. */
    fun starting(): Notification = base()
        .setContentTitle(context.stringResource(MKMR.strings.link_notification_starting))
        .build()

    /** "Link active · IP:port", connected browsers, the auto-stop delay and the Stop action. */
    fun running(state: LinkState.Running, connected: Int, autoStopMinutes: Int): Notification {
        val browsers = if (connected == 0) {
            context.stringResource(MKMR.strings.link_no_browser_connected)
        } else {
            context.pluralStringResource(MKMR.plurals.link_browsers_connected, connected, connected)
        }
        val text = if (autoStopMinutes > 0) {
            context.stringResource(MKMR.strings.link_notification_text_auto_stop, browsers, autoStopMinutes)
        } else {
            browsers
        }
        return base()
            .setContentTitle(
                context.stringResource(MKMR.strings.link_notification_title, "${state.address}:${state.port}"),
            )
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .build()
    }

    /** Tells why Link stopped on its own (idle, Wi-Fi lost, error); a user stop needs no notice. */
    fun showStopped(reason: StopReason) {
        val text = when (reason) {
            StopReason.IDLE -> MKMR.strings.link_stopped_idle
            StopReason.WIFI_LOST -> MKMR.strings.link_stopped_wifi_lost
            StopReason.ERROR -> MKMR.strings.link_stopped_error
            StopReason.USER, StopReason.TIME_LIMIT -> return
        }
        context.notify(
            Notifications.ID_LINK_STOPPED,
            context.notificationBuilder(Notifications.CHANNEL_LINK) {
                setSmallIcon(R.drawable.ic_komikku)
                setContentTitle(context.stringResource(MKMR.strings.link_stopped_title))
                setContentText(context.stringResource(text))
                setAutoCancel(true)
                openApp?.let(::setContentIntent)
            }.build(),
        )
    }

    fun dismissStopped() {
        context.cancelNotification(Notifications.ID_LINK_STOPPED)
    }

    private fun base(): NotificationCompat.Builder = context.notificationBuilder(Notifications.CHANNEL_LINK) {
        setSmallIcon(R.drawable.ic_komikku)
        setOngoing(true)
        setOnlyAlertOnce(true)
        setShowWhen(false)
        setCategory(NotificationCompat.CATEGORY_SERVICE)
        setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        openApp?.let(::setContentIntent)
        addAction(
            R.drawable.ic_close_24dp,
            context.stringResource(MKMR.strings.link_action_stop),
            stopAction,
        )
    }
}
// MIKO <--
