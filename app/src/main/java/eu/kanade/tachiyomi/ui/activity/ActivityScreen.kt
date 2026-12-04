package eu.kanade.tachiyomi.ui.activity

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ManageHistory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.activity.ActivityDetailSheet
import eu.kanade.presentation.activity.ActivityScreenContent
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.journal.revertMessage
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.activity.RunningJobs
import exh.recs.RecommendsScreen
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * MIKO — Activity (R1.3): every journaled library action of the last 14 days, with its own
 * "Undo". Entry points: More › Activity ([ActivityMoreRow]) and the library overflow menu
 * ([activityOverflowAction]). See docs/features/library/en.md.
 */
class ActivityScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { ActivityScreenModel() }
        val state by screenModel.state.collectAsState()
        val snackbarHostState = remember { SnackbarHostState() }

        ActivityScreenContent(
            isLoading = state.isLoading,
            loadFailed = state.loadFailed,
            groups = state.groups,
            undoing = state.undoing,
            snackbarHostState = snackbarHostState,
            navigateUp = navigator::pop,
            onRetry = screenModel::retry,
            onUndo = { screenModel.undo(it.record.id) },
            onOpenEntry = screenModel::openDetail,
            running = state.running,
            onJobAction = screenModel::onJobAction,
        )

        if (state.confirmCancelDownloads) {
            AlertDialog(
                onDismissRequest = screenModel::dismissCancelDownloads,
                title = { Text(stringResource(MKMR.strings.activity_job_cancel_downloads_title)) },
                text = { Text(stringResource(MKMR.strings.activity_job_cancel_downloads_body)) },
                confirmButton = {
                    TextButton(onClick = screenModel::confirmCancelDownloads) {
                        Text(stringResource(MKMR.strings.activity_job_cancel_downloads_confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = screenModel::dismissCancelDownloads) {
                        Text(stringResource(MKMR.strings.activity_job_keep_downloading))
                    }
                },
            )
        }

        state.detail?.let { detail ->
            ActivityDetailSheet(
                detail = detail,
                isUndoing = detail.entry.record.id in state.undoing,
                onDismissRequest = screenModel::dismissDetail,
                onUndo = { screenModel.undo(detail.entry.record.id) },
            )
        }

        LaunchedEffect(screenModel) {
            screenModel.events.collect { event ->
                val message = when (event) {
                    is ActivityScreenModel.Event.Undone -> context.revertMessage(event.result)
                    ActivityScreenModel.Event.UndoFailed -> context.stringResource(MKMR.strings.activity_undo_failed)
                    is ActivityScreenModel.Event.OpenRecommendations -> {
                        navigator.push(RecommendsScreen(RecommendsScreen.Args.MergedSourceMangas(event.results)))
                        return@collect
                    }
                }
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(message)
            }
        }
    }
}

/**
 * The More screen row, placed right after "Download queue". F-04: while a long job runs, the row
 * says how many ("1 job in progress"), the same state the dot on More marks.
 */
@Composable
fun ActivityMoreRow() {
    val navigator = LocalNavigator.current
    val runningJobs = remember { Injekt.get<RunningJobs>() }
    val running by runningJobs.jobs.collectAsState()
    TextPreferenceWidget(
        title = stringResource(MKMR.strings.activity_title),
        subtitle = running.size.takeIf { it > 0 }?.let {
            pluralStringResource(MKMR.plurals.activity_more_running_n, it, it)
        },
        icon = Icons.Outlined.ManageHistory,
        onPreferenceClick = { navigator?.push(ActivityScreen()) },
    )
}

/** The library overflow menu item; null outside a Voyager navigator (previews). */
@Composable
fun activityOverflowAction(): AppBar.OverflowAction? {
    val navigator = LocalNavigator.current ?: return null
    return AppBar.OverflowAction(
        title = stringResource(MKMR.strings.activity_title),
        onClick = { navigator.push(ActivityScreen()) },
    )
}
