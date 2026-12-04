package eu.kanade.tachiyomi.ui.category.biometric

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.category.BiometricTimesScreen
import eu.kanade.presentation.category.components.CategoryDeleteDialog
import eu.kanade.presentation.components.MikoTimePickerDialog
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.flow.collectLatest
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

class BiometricTimesScreen : Screen() {
    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { BiometricTimesScreenModel() }

        val state by screenModel.state.collectAsState()

        if (state is BiometricTimesScreenState.Loading) {
            LoadingScreen()
            return
        }

        val successState = state as BiometricTimesScreenState.Success

        BiometricTimesScreen(
            state = successState,
            onClickCreate = { screenModel.showDialog(BiometricTimesDialog.Create) },
            onClickDelete = { screenModel.showDialog(BiometricTimesDialog.Delete(it)) },
            navigateUp = navigator::pop,
        )

        // MIKO --> R4.2 (C3-25): the Compose time picker, start then end, instead of the View one
        var pendingStart by remember { mutableStateOf<Duration?>(null) }
        // MIKO <--

        when (val dialog = successState.dialog) {
            null -> {}
            BiometricTimesDialog.Create -> {
                // MIKO -->
                val start = pendingStart
                MikoTimePickerDialog(
                    title = stringResource(
                        if (start == null) SYMR.strings.biometric_lock_start_time else SYMR.strings.biometric_lock_end_time,
                    ),
                    initialMinutes = start?.inWholeMinutes?.toInt() ?: 0,
                    onDismissRequest = {
                        pendingStart = null
                        screenModel.dismissDialog()
                    },
                    onConfirm = { minutes ->
                        if (start == null) {
                            pendingStart = minutes.minutes
                        } else {
                            pendingStart = null
                            screenModel.dismissDialog()
                            screenModel.createTimeRange(TimeRange(start, minutes.minutes))
                        }
                    },
                )
                // MIKO <--
            }
            is BiometricTimesDialog.Delete -> {
                CategoryDeleteDialog(
                    onDismissRequest = screenModel::dismissDialog,
                    onDelete = { screenModel.deleteTimeRanges(dialog.timeRange) },
                    title = stringResource(SYMR.strings.delete_time_range),
                    text = stringResource(SYMR.strings.delete_time_range_confirmation, dialog.timeRange.formattedString),
                )
            }
        }

        LaunchedEffect(Unit) {
            screenModel.events.collectLatest { event ->
                if (event is BiometricTimesEvent.LocalizedMessage) {
                    context.toast(event.stringRes)
                }
            }
        }
    }
}
