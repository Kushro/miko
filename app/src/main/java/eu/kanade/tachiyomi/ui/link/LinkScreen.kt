// MIKO --> Link: More › Link (docs/features/link/en.md).
package eu.kanade.tachiyomi.ui.link

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.more.link.LinkScreenContent
import eu.kanade.presentation.more.link.LinkSettingsScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.link.service.LinkState
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.authenticate
import eu.kanade.tachiyomi.util.system.copyToClipboard
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.launch
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.link.LinkPairedDevice
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The Link screen: on/off, the address, the pairing code with its QR and the paired devices.
 * With the app lock on, turning Link on and showing a code ask to unlock first; browsers already
 * paired keep working while the app is locked.
 */
class LinkScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val screenModel = rememberScreenModel { LinkScreenModel() }
        val state by screenModel.state.collectAsState()
        val system = rememberLinkSystemState()
        var revoking by remember { mutableStateOf<LinkPairedDevice?>(null) }

        // A code only works while it is on screen: leaving (even to Link settings) closes pairing.
        DisposableEffect(Unit) {
            onDispose { screenModel.closePairing() }
        }

        val notificationPermission = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) {
            system.refresh(context)
            // Still a user action: the result returns to the visible activity.
            screenModel.turnOn(context)
        }

        /** Runs [block] after the app lock, when it is on; a cancelled prompt does nothing. */
        fun unlockThen(block: () -> Unit) {
            if (!screenModel.needsUnlock()) {
                block()
                return
            }
            val activity = context as? FragmentActivity ?: return
            scope.launch {
                val ok = activity.authenticate(
                    title = context.stringResource(MKMR.strings.link_title),
                    subtitle = context.stringResource(MKMR.strings.link_unlock_subtitle),
                )
                if (ok) {
                    screenModel.onUnlocked()
                    block()
                }
            }
        }

        LinkScreenContent(
            state = state,
            batteryRestricted = system.batteryRestricted,
            notificationsDenied = system.notificationsDenied,
            navigateUp = navigator::pop,
            onToggle = { on ->
                if (!on) {
                    screenModel.turnOff()
                } else {
                    unlockThen {
                        if (system.notificationsDenied && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            screenModel.turnOn(context)
                        }
                    }
                }
            },
            onCopyAddress = { url -> context.copyToClipboard(url, url) },
            onShowCode = {
                if (state.link is LinkState.Running) unlockThen(screenModel::showCode)
            },
            onToggleScope = screenModel::toggleScope,
            onRevoke = { revoking = it },
            onOpenSettings = { navigator.push(LinkSettingsScreen) },
            onUsePort = screenModel::usePort,
            onDismissError = screenModel::dismissError,
            onFixBattery = { context.requestIgnoreBatteryOptimizations() },
            onAllowNotifications = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.openNotificationSettings()
                }
            },
        )

        revoking?.let { device ->
            AlertDialog(
                onDismissRequest = { revoking = null },
                title = { Text(stringResource(MKMR.strings.link_revoke_title, device.name)) },
                text = { Text(stringResource(MKMR.strings.link_revoke_body)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            screenModel.revoke(device)
                            revoking = null
                        },
                    ) {
                        Text(stringResource(MKMR.strings.link_revoke))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { revoking = null }) {
                        Text(stringResource(MR.strings.action_cancel))
                    }
                },
            )
        }
    }
}

/** Notification permission and battery optimisation, re-read on every resume. */
internal class LinkSystemState {
    var notificationsDenied by mutableStateOf(false)
        private set
    var batteryRestricted by mutableStateOf(false)
        private set

    fun refresh(context: Context) {
        notificationsDenied = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        batteryRestricted = context.getSystemService<PowerManager>()
            ?.isIgnoringBatteryOptimizations(context.packageName) == false
    }
}

@Composable
internal fun rememberLinkSystemState(): LinkSystemState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycle = (LocalActivity.current as? LifecycleOwner)?.lifecycle ?: lifecycleOwner.lifecycle
    val state = remember { LinkSystemState().apply { refresh(context) } }
    DisposableEffect(lifecycle) {
        val observer = object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                state.refresh(context)
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return state
}

internal fun Context.requestIgnoreBatteryOptimizations() {
    try {
        @SuppressLint("BatteryLife")
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = "package:$packageName".toUri()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        toast(MR.strings.battery_optimization_setting_activity_not_found)
    }
}

private fun Context.openNotificationSettings() {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No per-app notification settings on this device; the warning card stays.
    }
}
// MIKO <--
