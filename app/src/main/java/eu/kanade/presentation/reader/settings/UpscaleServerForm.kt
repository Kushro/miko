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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import tachiyomi.presentation.core.theme.mikoColors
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
            .withoutStaleResult(changed = update.host != current.host || update.port != current.port)
    }

    /** The address field lost focus: split what typing left in it (`host:port`, a URL). */
    fun onHostCommit() = _state.update { current ->
        val update = ServerAddress.applyHostEdit(current.host, current.host, current.port, commit = true)
        current.copy(host = update.host, port = update.port, split = update.split || current.split)
    }

    fun onPortChange(text: String) = _state.update { current ->
        val port = text.filter(Char::isDigit).take(5)
        current.copy(port = port).withoutStaleResult(changed = port != current.port)
    }

    /**
     * Batch I/J: a finished test ("Nadie responde en …" or "Conectado · 192.168.1.43:8282") says
     * nothing about an address being edited, so its row goes away until the next test.
     */
    private fun State.withoutStaleResult(changed: Boolean): State =
        if (changed && test is ServerTestState.Done) copy(test = ServerTestState.Untested) else this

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
        // Batch G (mockups 11/12): "Dirección" and "Puerto" side by side; the helper, or the
        // problem of either field, is one line under both (at 1.3x font a port error under the
        // narrow field used to wrap to five lines, so neither field carries its own).
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                modifier = Modifier
                    .weight(ADDRESS_WEIGHT)
                    .focusRequester(addressFocus)
                    .onFocusChanged { focus ->
                        if (addressFocused && !focus.isFocused) form.onHostCommit()
                        addressFocused = focus.isFocused
                    },
                value = state.host,
                onValueChange = form::onHostChange,
                // Batch K (mockup 11): 16 sp values even where a host remaps bodyLarge (reader)
                textStyle = FieldTextStyle,
                label = { Text(stringResource(MKMR.strings.upscale_setup_address)) },
                placeholder = { Text("192.168.1.20") },
                singleLine = true,
                isError = hostError != null,
                trailingIcon = if (hostError != null) {
                    { Icon(Icons.Outlined.Error, contentDescription = null) }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
            )
            OutlinedTextField(
                modifier = Modifier.weight(1f),
                value = state.port,
                onValueChange = form::onPortChange,
                textStyle = FieldTextStyle,
                label = { Text(stringResource(MKMR.strings.upscale_setup_port)) },
                placeholder = { Text(ServerAddress.DEFAULT_PORT.toString()) },
                singleLine = true,
                isError = portError != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { form.saveAndTest() }),
            )
        }
        val fieldProblem = when {
            hostError != null -> hostProblemText(hostError)
            portError != null -> portProblemText(portError)
            else -> null
        }
        Text(
            text = fieldProblem
                ?: if (state.split) {
                    stringResource(MKMR.strings.upscale_setup_address_split)
                } else {
                    stringResource(MKMR.strings.upscale_setup_address_helper)
                },
            style = MaterialTheme.typography.bodySmall,
            color = if (fieldProblem != null) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        // Batch G (mockup 12): after a failed test the button says "Volver a probar"
        // Batch H: only while the fields still hold the address that failed; editing them makes
        // it "Guardar y probar" again
        val lastDone = state.test as? ServerTestState.Done
        val lastFailed = lastDone != null &&
            (lastDone.result is ServerTestResult.Failed || lastDone.result is ServerTestResult.NotReady) &&
            lastDone.hostPort == "${state.host.trim()}:${state.port.trim()}"
        Button(
            onClick = { form.saveAndTest() },
            enabled = state.test !is ServerTestState.Testing,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(
                stringResource(
                    if (lastFailed) MKMR.strings.upscale_setup_test_again else MKMR.strings.upscale_setup_save_test,
                ),
            )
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

/**
 * Icon and text, in a fixed row under the fields, announced when it changes. Batch G (mockups
 * 11/12): a success sits in the success container with the address under it, a failure in the
 * error container; the status card above says only "Conectado" or "Sin conexión".
 */
@Composable
private fun ServerTestResultRow(test: ServerTestState) {
    val text = serverTestText(test) ?: return
    var showDetails by rememberSaveable { mutableStateOf(false) }
    val result = (test as? ServerTestState.Done)?.result
    val failed = result as? ServerTestResult.Failed
    val problem = result is ServerTestResult.NotReady ||
        (failed != null && failed.cause != FailCause.NOT_CONFIGURED)
    val (container, content) = when {
        result is ServerTestResult.Connected ->
            MaterialTheme.mikoColors.successContainer to MaterialTheme.mikoColors.onSuccessContainer
        problem -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurface
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = container,
        contentColor = content,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (test is ServerTestState.Testing) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    val (icon, tint) = resultIcon(test)
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = if (result is ServerTestResult.Connected || problem) content else tint,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    // Batch K (mockup 12): a problem reads as a bold title (its first sentence)
                    // over a smaller body with what to check
                    val (title, body) = if (problem) splitResultSentence(text) else text to null
                    Text(
                        text = title,
                        style = if (problem) {
                            MaterialTheme.typography.titleSmall
                        } else {
                            MaterialTheme.typography.bodyMedium
                        },
                    )
                    if (body != null) Text(text = body, style = MaterialTheme.typography.bodyMedium)
                    val done = test as? ServerTestState.Done
                    if (result is ServerTestResult.Connected && done != null) {
                        Text(text = done.hostPort, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            // The technical message never replaces the sentence; it is only there on request.
            val details = failed?.let {
                listOfNotNull(it.cause.name, it.httpCode?.toString(), it.detail).joinToString(" · ")
            }
            if (details != null) {
                TextButton(onClick = { showDetails = !showDetails }) {
                    Text(stringResource(MKMR.strings.upscale_setup_details), color = content)
                }
                if (showDetails) {
                    Text(text = details, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private const val ADDRESS_WEIGHT = 2.4f

/** Batch K: the M3 `bodyLarge` metrics of a text field's value, fixed. */
private val FieldTextStyle = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.5.sp)

/**
 * Batch K: "Nadie responde en 192.168.1.20:8283. Comprueba el puerto…" → the first sentence and
 * the rest, or the whole text and null when it is one sentence. Dots inside an address are not
 * followed by a space, so they never split it.
 */
internal fun splitResultSentence(text: String): Pair<String, String?> {
    val end = text.indexOf(". ")
    if (end < 0) return text to null
    val rest = text.substring(end + 2).trim()
    return text.substring(0, end + 1) to rest.ifEmpty { null }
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
