package eu.kanade.tachiyomi.data.activity

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import eu.kanade.presentation.activity.JobAction
import eu.kanade.presentation.activity.JobDetail
import eu.kanade.presentation.activity.RunningJob
import eu.kanade.presentation.activity.RunningJobKind
import eu.kanade.presentation.activity.actions
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.util.system.cancelNotification
import eu.kanade.tachiyomi.util.system.notify
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO -->
/**
 * F-04 (batch E, proposal §2.2.5 d): the notification of a long job that has none of its own, with
 * "Pause"/"Resume" and "Cancel" on it; tapping it opens Activity. Only the recommendation search
 * needs it: the library update and the downloads keep their own notifications, which already pause
 * or cancel, and the enhancement of downloaded chapters follows its download.
 */
class RunningJobsNotifier(private val context: Context) {

    /** Shows, updates or removes the notification for [job] (null: the job ended). */
    fun update(job: RunningJob?) {
        if (job == null) {
            context.cancelNotification(ID_RECOMMENDATIONS)
            return
        }
        context.notify(ID_RECOMMENDATIONS, Notifications.CHANNEL_LIBRARY_PROGRESS) {
            setSmallIcon(R.drawable.ic_komikku)
            val title = if (job.ready) {
                MKMR.strings.activity_job_recommendations_ready
            } else {
                MKMR.strings.activity_job_recommendations
            }
            setContentTitle(context.stringResource(title))
            contentText(job)?.let { setContentText(it) }
            setContentIntent(openActivityIntent(context))
            setOnlyAlertOnce(true)
            if (job.ready) {
                setOngoing(false)
                setAutoCancel(true)
                setProgress(0, 0, false)
            } else {
                setOngoing(true)
                val progress = job.progress
                if (progress == null) {
                    setProgress(0, 0, true)
                } else {
                    setProgress(progress.total, progress.done.coerceIn(0, progress.total), false)
                }
                job.actions().forEach { action ->
                    val (icon, label) = when (action) {
                        JobAction.PAUSE -> R.drawable.ic_pause_24dp to MR.strings.action_pause
                        JobAction.RESUME -> R.drawable.ic_play_arrow_24dp to MR.strings.action_resume
                        JobAction.CANCEL -> R.drawable.ic_close_24dp to MR.strings.action_cancel
                        JobAction.VIEW -> return@forEach
                    }
                    addAction(icon, context.stringResource(label), actionIntent(context, job.kind, action))
                }
            }
            setPriority(NotificationCompat.PRIORITY_LOW)
        }
    }

    private fun contentText(job: RunningJob): String? {
        if (job.ready) return context.stringResource(MKMR.strings.activity_job_recommendations_ready_body)
        val progress = job.progress ?: return context.stringResource(MKMR.strings.activity_job_preparing)
        val count = context.pluralStringResource(
            MKMR.plurals.activity_job_titles_progress,
            progress.total,
            progress.done.coerceIn(0, progress.total),
            progress.total,
        )
        val detail = (job.detail as? JobDetail.Item)?.name
        val line = detail?.let { context.stringResource(MKMR.strings.activity_support_line, count, it) } ?: count
        if (!job.paused) return line
        val paused = context.stringResource(MKMR.strings.activity_job_paused)
        return context.stringResource(MKMR.strings.activity_support_line, paused, line)
    }

    companion object {
        /** A free id next to the library's own progress notifications. */
        const val ID_RECOMMENDATIONS = -151

        /** [MainActivity] opens Activity for this action. */
        const val ACTION_OPEN_ACTIVITY = "app.miko.OPEN_ACTIVITY"

        private fun openActivityIntent(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                action = ACTION_OPEN_ACTIVITY
            }
            return PendingIntent.getActivity(
                context,
                ID_RECOMMENDATIONS,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun actionIntent(context: Context, kind: RunningJobKind, action: JobAction): PendingIntent {
            val intent = Intent(context, RunningJobsReceiver::class.java).apply {
                this.action = RunningJobsReceiver.ACTION
                putExtra(RunningJobsReceiver.EXTRA_KIND, kind.name)
                putExtra(RunningJobsReceiver.EXTRA_ACTION, action.name)
            }
            return PendingIntent.getBroadcast(
                context,
                kind.ordinal * 10 + action.ordinal,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}

/** Runs "Pause"/"Resume"/"Cancel" from the job notification. Not exported. */
class RunningJobsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val kindName = intent.getStringExtra(EXTRA_KIND)
        val actionName = intent.getStringExtra(EXTRA_ACTION)
        val kind = RunningJobKind.entries.firstOrNull { it.name == kindName } ?: return
        val action = JobAction.entries.firstOrNull { it.name == actionName } ?: return
        val jobs = Injekt.get<RunningJobs>()
        when (action) {
            JobAction.PAUSE -> jobs.pause(kind)
            JobAction.RESUME -> jobs.resume(kind)
            JobAction.CANCEL -> jobs.cancel(kind)
            JobAction.VIEW -> Unit
        }
    }

    companion object {
        const val ACTION = "app.miko.RUNNING_JOB_ACTION"
        const val EXTRA_KIND = "kind"
        const val EXTRA_ACTION = "action"
    }
}
// MIKO <--
