package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Error
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.waifu2x.HostProblem
import eu.kanade.tachiyomi.util.waifu2x.PortProblem
import eu.kanade.tachiyomi.util.waifu2x.RemoteUpscaler
import eu.kanade.tachiyomi.util.waifu2x.ServerAddress
import eu.kanade.tachiyomi.util.waifu2x.ServerAddressCheck
import eu.kanade.tachiyomi.util.waifu2x.ServerTestResult
import eu.kanade.tachiyomi.util.waifu2x.ServerTestRules
import eu.kanade.tachiyomi.util.waifu2x.progress.FailCause
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleProgressStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> R2.6: the server fields of the Image enhancement screen and of the first-run sheet.
// Nothing is saved while typing: "Save and test" writes the two existing preferences
// (pref_remote_upscaler_host / _port) only when both are valid, then tests the server.

/** Where the result row stands. Each state has its own sentence (proposal 2.4.5). */
sealed interface ServerTestState {
    data object NotConfigured : ServerTestState
    data object Untested : ServerTestState
    data class Testing(val hostPort: String) : ServerTestState
    data class Done(val hostPort: String, val port: Int, val result: ServerTestResult) : ServerTestState
}

class UpscaleServerForm(
    private val preferences: ReaderPreferences,
    private val scope: CoroutineScope,
    private val store: UpscaleProgressStore = Injekt.get(),
) {

    data class State(
        val host: String,
        val port: String,
        /** Field errors appear after the first save attempt, then follow the typing. */
        val showErrors: Boolean = false,
        /** A pasted URL was split into address and port. */
        val split: Boolean = false,
        val test: ServerTestState,
    ) {
        val check: ServerAddressCheck get() = ServerAddress.check(host, port)
    }

    private val _state = MutableStateFlow(
        State(
            host = preferences.remoteUpscalerHost().get(),
            port = preferences.remoteUpscalerPort().get().toString(),
            test = if (preferences.remoteUpscalerHost().get().isBlank()) {
                ServerTestState.NotConfigured
            } else {
                ServerTestState.Untested
            },
        ),
    )
    val state: StateFlow<State> = _state.asStateFlow()

    private var testJob: Job? = null

    fun onHostChange(text: String) = _state.update { current ->
        // Typing "192.168.1.20:" must not move anything into the port field halfway through: only
        // a complete paste is split here, the rest when the field loses focus or on save.
        val update = ServerAddress.applyHostEdit(current.host, text, current.port, commit = false)
        current.copy(host = update.host, port = update.port, split = update.split)
    }

    /** The address field lost focus: split what typing left in it (`host:port`, a URL). */
    fun onHostCommit() = _state.update { current ->
        val update = ServerAddress.applyHostEdit(current.host, current.host, current.port, commit = true)
        current.copy(host = update.host, port = update.port, split = update.split || current.split)
    }

    fun onPortChange(text: String) = _state.update { it.copy(port = text.filter(Char::isDigit).take(5)) }

    /** Writes the preferences when the fields are valid and tests the server. False when invalid. */
    fun saveAndTest(): Boolean {
        onHostCommit()
        val current = _state.value
        val check = ServerAddress.check(current.host, current.port)
        _state.update { it.copy(host = check.host, showErrors = true) }
        if (!check.isValid) return false
        preferences.remoteUpscalerHost().set(check.host)
        preferences.remoteUpscalerPort().set(check.port!!)
        test()
        return true
    }

    /** Tests the saved server. */
    fun test() {
        val host = preferences.remoteUpscalerHost().get()
        val port = preferences.remoteUpscalerPort().get()
        testJob?.cancel()
        if (host.isBlank()) {
            _state.update { it.copy(test = ServerTestState.NotConfigured) }
            return
        }
        val hostPort = "$host:$port"
        _state.update { it.copy(test = ServerTestState.Testing(hostPort)) }
        testJob = scope.launch {
            val result = RemoteUpscaler.testServer(host, port)
            ServerTestRules.toServerState(result, hostPort)?.let(store::onServerState)
            _state.update { it.copy(test = ServerTestState.Done(hostPort, port, result)) }
        }
    }
}

@Composable
internal fun UpscaleServerSection(
    form: UpscaleServerForm,
    modifier: Modifier = Modifier,
    addressFocus: FocusRequester = remember { FocusRequester() },
    // Batch F: where a status card above already says "Connected", the line under the button
    // would repeat it; problems still show here, next to the fields they concern.
    showSuccess: Boolean = true,
) {
    val state by form.state.collectAsState()
    val check = state.check
    val hostError = check.hostProblem?.takeIf { state.showErrors }
    val portError = check.portProblem?.takeIf { state.showErrors }
    var addressFocused by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Stacked, not side by side: at 1.3x font a port error under a third-width field wrapped
        // to five lines.
        OutlinedTextField(
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(addressFocus)
                .onFocusChanged { focus ->
                    if (addressFocused && !focus.isFocused) form.onHostCommit()
                    addressFocused = focus.isFocused
                },
            value = state.host,
            onValueChange = form::onHostChange,
            label = { Text(stringResource(MKMR.strings.upscale_setup_address)) },
            placeholder = { Text("192.168.1.20") },
            singleLine = true,
            isError = hostError != null,
            trailingIcon = if (hostError != null) {
                { Icon(Icons.Outlined.Error, contentDescription = null) }
            } else {
                null
            },
            supportingText = if (hostError != null || state.split) {
                {
                    Text(
                        if (hostError != null) {
                            hostProblemText(hostError)
                        } else {
                            stringResource(MKMR.strings.upscale_setup_address_split)
                        },
                    )
                }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
        )
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = state.port,
            onValueChange = form::onPortChange,
            label = { Text(stringResource(MKMR.strings.upscale_setup_port)) },
            placeholder = { Text(ServerAddress.DEFAULT_PORT.toString()) },
            singleLine = true,
            isError = portError != null,
            trailingIcon = if (portError != null) {
                { Icon(Icons.Outlined.Error, contentDescription = null) }
            } else {
                null
            },
            supportingText = if (portError != null) {
                { Text(portProblemText(portError)) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { form.saveAndTest() }),
        )
        Button(
            onClick = { form.saveAndTest() },
            enabled = state.test !is ServerTestState.Testing,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(MKMR.strings.upscale_setup_save_test))
        }
        val connected = (state.test as? ServerTestState.Done)?.result is ServerTestResult.Connected
        if (showSuccess || !connected) ServerTestResultRow(state.test)
    }
}

@Composable
private fun hostProblemText(problem: HostProblem): String = stringResource(
    when (problem) {
        HostProblem.EMPTY -> MKMR.strings.upscale_setup_address_empty
        HostProblem.SPACES -> MKMR.strings.upscale_setup_address_spaces
        HostProblem.INVALID -> MKMR.strings.upscale_setup_address_invalid
    },
)

@Composable
private fun portProblemText(problem: PortProblem): String = when (problem) {
    PortProblem.EMPTY, PortProblem.OUT_OF_RANGE -> stringResource(MKMR.strings.upscale_setup_port_invalid)
}

/** The human sentence for a test state; the result row and the first-run sheet both use it. */
@Composable
internal fun serverTestText(test: ServerTestState): String? = when (test) {
    ServerTestState.NotConfigured -> stringResource(MKMR.strings.upscale_setup_result_not_configured)
    ServerTestState.Untested -> null
    is ServerTestState.Testing -> stringResource(MKMR.strings.upscale_setup_result_testing, test.hostPort)
    is ServerTestState.Done -> when (val result = test.result) {
        is ServerTestResult.Connected -> if (result.model != null) {
            stringResource(MKMR.strings.upscale_setup_result_connected, result.model, result.latencyMs.toInt())
        } else {
            stringResource(MKMR.strings.upscale_setup_result_connected_no_model, result.latencyMs.toInt())
        }
        is ServerTestResult.NotReady -> stringResource(MKMR.strings.upscaling_hub_server_not_ready)
        is ServerTestResult.Failed -> when (result.cause) {
            FailCause.NOT_CONFIGURED -> stringResource(MKMR.strings.upscale_setup_result_not_configured)
            // A firewall that drops the port gives TIMEOUT instead of a refusal: both name the
            // address and port and suggest the usual port.
            FailCause.CONNECTION_REFUSED, FailCause.TIMEOUT -> buildString {
                append(
                    stringResource(
                        if (result.cause == FailCause.TIMEOUT) {
                            MKMR.strings.upscale_setup_result_timeout
                        } else {
                            MKMR.strings.upscale_setup_result_refused
                        },
                        test.hostPort,
                    ),
                )
                if (ServerTestRules.suggestsDefaultPort(result, test.port)) {
                    append(' ')
                    append(stringResource(MKMR.strings.upscale_setup_result_default_port, ServerAddress.DEFAULT_PORT))
                }
            }
            FailCause.WRONG_SERVICE -> stringResource(MKMR.strings.upscale_setup_result_wrong_service)
            FailCause.SERVER_ERROR, FailCause.DECODE ->
                result.httpCode
                    ?.let { stringResource(MKMR.strings.upscale_setup_result_server_error, it) }
                    ?: stringResource(MKMR.strings.upscale_setup_result_server_error_no_code)
        }
    }
}

/** Icon and text, in a fixed row under the fields, announced when it changes. */
@Composable
private fun ServerTestResultRow(test: ServerTestState) {
    val text = serverTestText(test) ?: return
    var showDetails by rememberSaveable { mutableStateOf(false) }
    val failed = (test as? ServerTestState.Done)?.result as? ServerTestResult.Failed
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (test is ServerTestState.Testing) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                val (icon, tint) = resultIcon(test)
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
        }
        // The technical message never replaces the sentence; it is only there on request.
        val details = failed?.let {
            listOfNotNull(it.cause.name, it.httpCode?.toString(), it.detail).joinToString(" · ")
        }
        if (details != null) {
            TextButton(onClick = { showDetails = !showDetails }) {
                Text(stringResource(MKMR.strings.upscale_setup_details))
            }
            if (showDetails) {
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun resultIcon(test: ServerTestState): Pair<ImageVector, Color> {
    val result = (test as? ServerTestState.Done)?.result
    return when (result) {
        is ServerTestResult.Connected -> Icons.Outlined.CheckCircle to UpscalingSuccessColor
        is ServerTestResult.NotReady -> Icons.Outlined.WarningAmber to MaterialTheme.colorScheme.error
        is ServerTestResult.Failed -> if (result.cause == FailCause.NOT_CONFIGURED) {
            Icons.Outlined.Info to MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            Icons.Outlined.Error to MaterialTheme.colorScheme.error
        }
        null -> Icons.Outlined.Info to MaterialTheme.colorScheme.onSurfaceVariant
    }
}
// MIKO <--
