// MIKO --> Link: More › Link (prototype "En el teléfono": off, on, pairing, devices).
package eu.kanade.presentation.more.link

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.more.settings.widget.PreferenceGroupHeader
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.tachiyomi.link.service.LinkStartError
import eu.kanade.tachiyomi.link.service.LinkState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import tachiyomi.i18n.miko.MKMR
import tachiyomi.link.LinkPairedDevice
import tachiyomi.link.LinkPairingCode
import tachiyomi.link.api.LinkScope
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.mikoColors

/** Everything the Link screen draws. */
@Immutable
data class LinkUiState(
    val link: LinkState = LinkState.Off(),
    val devices: List<LinkPairedDevice> = emptyList(),
    val connected: Set<String> = emptySet(),
    val code: LinkPairingCode? = null,
    /** The user asked for a code on this visit (so a closed pairing reads "paired" or "expired"). */
    val codeRequested: Boolean = false,
    val wifiConnected: Boolean = false,
    /** Pairing is locked out after too many wrong codes until this epoch ms; null when not locked. */
    val pairingLockedUntil: Long? = null,
    val autoStopMinutes: Int = 15,
)

@Composable
fun LinkScreenContent(
    state: LinkUiState,
    batteryRestricted: Boolean,
    notificationsDenied: Boolean,
    navigateUp: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onCopyAddress: (String) -> Unit,
    onShowCode: () -> Unit,
    onToggleScope: (LinkPairedDevice) -> Unit,
    onRevoke: (LinkPairedDevice) -> Unit,
    onOpenSettings: () -> Unit,
    onUsePort: (Int) -> Unit,
    onDismissError: () -> Unit,
    onFixBattery: () -> Unit,
    onAllowNotifications: () -> Unit,
) {
    val now by rememberNow()
    val link = state.link
    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(MKMR.strings.link_title),
                navigateUp = navigateUp,
                actions = {
                    AppBarActions(
                        persistentListOf(
                            AppBar.Action(
                                title = stringResource(MKMR.strings.link_settings_title),
                                icon = Icons.Outlined.Settings,
                                onClick = onOpenSettings,
                            ),
                        ),
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        ScrollbarLazyColumn(contentPadding = contentPadding) {
            item(key = "toggle") {
                SwitchPreferenceWidget(
                    title = stringResource(MKMR.strings.link_turn_on),
                    subtitle = statusSummary(link, state.autoStopMinutes, now),
                    checked = link is LinkState.Running || link is LinkState.Starting,
                    onCheckedChanged = onToggle,
                )
            }

            if (link is LinkState.Failed) {
                item(key = "error") {
                    StartErrorCard(link.error, onUsePort = onUsePort, onDismiss = onDismissError)
                }
            }

            if (link is LinkState.Running) {
                item(key = "address") {
                    AddressCard(
                        url = link.url,
                        connected = state.connected.size,
                        onCopy = { onCopyAddress(link.url) },
                    )
                }
                if (notificationsDenied) {
                    item(key = "notifications") {
                        LinkWarningCard(
                            icon = Icons.Outlined.NotificationsOff,
                            text = stringResource(MKMR.strings.link_warning_notifications),
                            action = stringResource(MKMR.strings.link_warning_notifications_action),
                            onAction = onAllowNotifications,
                        )
                    }
                }
                if (batteryRestricted) {
                    item(key = "battery") {
                        LinkWarningCard(
                            icon = Icons.Outlined.BatteryAlert,
                            text = stringResource(MKMR.strings.link_warning_battery),
                            action = stringResource(MKMR.strings.link_warning_battery_action),
                            onAction = onFixBattery,
                        )
                    }
                }

                item(key = "pair-header") { PreferenceGroupHeader(stringResource(MKMR.strings.link_pair_header)) }
                item(key = "pair") {
                    PairingSection(
                        url = link.url,
                        code = state.code,
                        codeRequested = state.codeRequested,
                        lockedUntil = state.pairingLockedUntil,
                        now = now,
                        onShowCode = onShowCode,
                    )
                }
            } else {
                item(key = "off") { OffHero() }
                item(key = "before-header") {
                    PreferenceGroupHeader(stringResource(MKMR.strings.link_before_header))
                }
                item(key = "before-wifi") {
                    TextPreferenceWidget(
                        title = if (state.wifiConnected) {
                            stringResource(MKMR.strings.link_wifi_connected)
                        } else {
                            stringResource(MKMR.strings.link_wifi_missing)
                        },
                        subtitle = stringResource(MKMR.strings.link_wifi_only),
                        icon = if (state.wifiConnected) Icons.Outlined.Wifi else Icons.Outlined.WifiOff,
                    )
                }
                item(key = "before-battery") {
                    TextPreferenceWidget(
                        title = stringResource(MKMR.strings.link_battery_title),
                        subtitle = stringResource(MKMR.strings.link_battery_summary),
                        icon = Icons.Outlined.BatteryAlert,
                    )
                }
                item(key = "before-security") {
                    TextPreferenceWidget(
                        title = stringResource(MKMR.strings.link_unencrypted_title),
                        subtitle = stringResource(MKMR.strings.link_unencrypted_summary),
                        icon = Icons.Outlined.LockOpen,
                    )
                }
            }

            item(key = "devices-header") {
                PreferenceGroupHeader(stringResource(MKMR.strings.link_devices_header))
            }
            if (state.devices.isEmpty()) {
                item(key = "devices-empty") {
                    Text(
                        text = stringResource(MKMR.strings.link_devices_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            } else {
                items(state.devices, key = { "device-${it.id}" }) { device ->
                    DeviceRow(
                        device = device,
                        connectedNow = link is LinkState.Running && device.id in state.connected,
                        now = now,
                        onToggleScope = { onToggleScope(device) },
                        onRevoke = { onRevoke(device) },
                    )
                }
            }

            item(key = "settings-divider") { HorizontalDivider(modifier = Modifier.padding(top = 8.dp)) }
            item(key = "settings") {
                TextPreferenceWidget(
                    title = stringResource(MKMR.strings.link_settings_title),
                    subtitle = stringResource(MKMR.strings.link_settings_summary),
                    icon = Icons.Outlined.Settings,
                    onPreferenceClick = onOpenSettings,
                )
            }
        }
    }
}

/** The switch's summary: off, starting, or "active for N min · stops after M min unused". */
@Composable
private fun statusSummary(link: LinkState, autoStopMinutes: Int, now: Long): String = when (link) {
    is LinkState.Off, is LinkState.Failed -> stringResource(MKMR.strings.link_status_off)
    LinkState.Starting -> stringResource(MKMR.strings.link_status_starting)
    is LinkState.Running -> {
        val minutes = ((now - link.since) / 60_000L).toInt().coerceAtLeast(0)
        val active = if (minutes == 0) {
            stringResource(MKMR.strings.link_status_active_now)
        } else {
            pluralStringResource(MKMR.plurals.link_status_active_for, minutes, minutes)
        }
        if (autoStopMinutes > 0) {
            stringResource(MKMR.strings.link_status_with_auto_stop, active, autoStopMinutes)
        } else {
            active
        }
    }
}

@Composable
private fun OffHero() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Devices,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(MKMR.strings.link_off_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(MKMR.strings.link_off_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AddressCard(url: String, connected: Int, onCopy: () -> Unit) {
    val colors = MaterialTheme.mikoColors
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
        colors = CardDefaults.cardColors(
            containerColor = colors.successContainer,
            contentColor = colors.onSuccessContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(MKMR.strings.link_address_hint),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = url,
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.padding(vertical = 4.dp),
                )
                Text(
                    text = if (connected == 0) {
                        stringResource(MKMR.strings.link_no_browser_connected)
                    } else {
                        pluralStringResource(MKMR.plurals.link_browsers_connected, connected, connected)
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            IconButton(onClick = onCopy) {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = stringResource(MKMR.strings.link_copy_address),
                )
            }
        }
    }
}

@Composable
private fun PairingSection(
    url: String,
    code: LinkPairingCode?,
    codeRequested: Boolean,
    lockedUntil: Long?,
    now: Long,
    onShowCode: () -> Unit,
) {
    val remainingMs = code?.let { it.expiresAt - now } ?: 0L
    val lockedMs = lockedUntil?.let { it - now }?.takeIf { it > 0L }
    val lockedText = lockedMs?.let {
        stringResource(MKMR.strings.link_pairing_locked, formatCountdown(it))
    }
    if (code == null || remainingMs <= 0L) {
        if (lockedText != null) {
            // Too many wrong codes: no new code until the lockout ends.
            TextPreferenceWidget(
                title = lockedText,
                subtitle = stringResource(MKMR.strings.link_pairing_locked_summary),
                icon = Icons.Outlined.Lock,
            )
            return
        }
        // Never asked, used by a browser (pairing closes on success) or expired.
        TextPreferenceWidget(
            title = stringResource(
                if (codeRequested) MKMR.strings.link_show_new_code else MKMR.strings.link_show_code,
            ),
            subtitle = when {
                !codeRequested -> stringResource(MKMR.strings.link_show_code_summary)
                code != null -> stringResource(MKMR.strings.link_code_expired)
                else -> stringResource(MKMR.strings.link_code_closed)
            },
            icon = Icons.Outlined.QrCode2,
            onPreferenceClick = onShowCode,
        )
        return
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // While locked out the code is dimmed: the server refuses every attempt until it ends.
            val codeAlpha = if (lockedText != null) DISABLED_ALPHA else 1f
            LinkQrCode(
                content = url,
                contentDescription = stringResource(MKMR.strings.link_qr_description, url),
                modifier = Modifier.alpha(codeAlpha),
            )
            Spacer(Modifier.height(12.dp))
            val spaced = code.code.chunked(3).joinToString(" ")
            Text(
                text = spaced,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.sp,
                ),
                modifier = Modifier.alpha(codeAlpha),
            )
            Spacer(Modifier.height(8.dp))
            if (lockedText != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.mikoColors.warning,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = lockedText,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.mikoColors.warning,
                    )
                }
            } else {
                Text(
                    text = stringResource(MKMR.strings.link_code_instructions, formatCountdown(remainingMs)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun DeviceRow(
    device: LinkPairedDevice,
    connectedNow: Boolean,
    now: Long,
    onToggleScope: () -> Unit,
    onRevoke: () -> Unit,
) {
    val full = device.scope == LinkScope.FULL
    val scopeLabel = stringResource(if (full) MKMR.strings.link_scope_full else MKMR.strings.link_scope_read_only)
    val seen = if (connectedNow) {
        stringResource(MKMR.strings.link_device_connected_now)
    } else {
        DateUtils.getRelativeTimeSpanString(device.lastSeen, now, DateUtils.MINUTE_IN_MILLIS).toString()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Computer,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 2.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = device.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(MKMR.strings.link_device_summary, scopeLabel, seen),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                AssistChip(
                    onClick = onToggleScope,
                    label = { Text(scopeLabel) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (full) Icons.Outlined.Edit else Icons.Outlined.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(AssistChipDefaults.IconSize),
                        )
                    },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.SwapHoriz,
                            contentDescription = stringResource(
                                MKMR.strings.link_scope_change,
                                device.name,
                                scopeLabel,
                            ),
                            modifier = Modifier.size(AssistChipDefaults.IconSize),
                        )
                    },
                )
            }
        }
        TextButton(onClick = onRevoke, modifier = Modifier.align(Alignment.CenterVertically)) {
            Text(stringResource(MKMR.strings.link_revoke))
        }
    }
}

@Composable
private fun StartErrorCard(error: LinkStartError, onUsePort: (Int) -> Unit, onDismiss: () -> Unit) {
    val text = when (error) {
        LinkStartError.NoWifi -> stringResource(MKMR.strings.link_error_no_wifi)
        LinkStartError.NotAllowed -> stringResource(MKMR.strings.link_error_not_allowed)
        is LinkStartError.PortInUse -> if (error.suggestedPort != null) {
            stringResource(MKMR.strings.link_error_port_in_use_suggest, error.port, error.suggestedPort)
        } else {
            stringResource(MKMR.strings.link_error_port_in_use, error.port)
        }
        is LinkStartError.Other -> stringResource(MKMR.strings.link_error_other, error.message)
    }
    val suggested = (error as? LinkStartError.PortInUse)?.suggestedPort
    LinkWarningCard(
        icon = Icons.Outlined.Warning,
        text = text,
        action = if (suggested != null) {
            stringResource(MKMR.strings.link_error_use_port, suggested)
        } else {
            stringResource(MKMR.strings.link_error_dismiss)
        },
        onAction = { if (suggested != null) onUsePort(suggested) else onDismiss() },
    )
}

@Composable
internal fun LinkWarningCard(icon: ImageVector, text: String, action: String, onAction: () -> Unit) {
    val colors = MaterialTheme.mikoColors
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
        colors = CardDefaults.cardColors(
            containerColor = colors.warningContainer,
            contentColor = colors.onWarningContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null)
            Text(text = text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        }
        TextButton(
            onClick = onAction,
            modifier = Modifier
                .align(Alignment.End)
                .padding(end = 4.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = colors.onWarningContainer),
        ) {
            Text(action)
        }
    }
}

/** "m:ss" of [ms], rounded up so the last second still reads 0:01. */
private fun formatCountdown(ms: Long): String {
    val seconds = ((ms + 999L) / 1000L).toInt().coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

/** The current time, ticking every second (code countdown, "active for", "last seen"). */
@Composable
private fun rememberNow(): State<Long> {
    val now = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            now.longValue = System.currentTimeMillis()
        }
    }
    return now
}
// MIKO <--
