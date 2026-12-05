package eu.kanade.presentation.more.settings.screen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.HideImage
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsPage
import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsSubpageScreen
import eu.kanade.presentation.reader.UPSCALE_PROGRESS_TAB_HISTORY
import eu.kanade.presentation.reader.UpscaleProgressScreen
import eu.kanade.presentation.reader.causeText
import eu.kanade.presentation.reader.downloadPhaseText
import eu.kanade.presentation.reader.settings.ChoiceOption
import eu.kanade.presentation.reader.settings.ConnectedChoiceRow
import eu.kanade.presentation.reader.settings.EnhanceOnDownloadSetting
import eu.kanade.presentation.reader.settings.LocalUpscalerSettings
import eu.kanade.presentation.reader.settings.OverlaySettings
import eu.kanade.presentation.reader.settings.ServerTestState
import eu.kanade.presentation.reader.settings.SettingsInfoText
import eu.kanade.presentation.reader.settings.UpscaleServerForm
import eu.kanade.presentation.reader.settings.UpscaleServerSection
import eu.kanade.presentation.reader.settings.serverTestText
import eu.kanade.presentation.util.LocalBackPress
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.formatFileSize
import eu.kanade.presentation.util.ioCoroutineScope
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.ImageEnhancementCache
import eu.kanade.tachiyomi.util.waifu2x.RemoteStrategyChoice
import eu.kanade.tachiyomi.util.waifu2x.RemoteUpscaler
import eu.kanade.tachiyomi.util.waifu2x.ServerTestResult
import eu.kanade.tachiyomi.util.waifu2x.UpscaleDeviceCapabilities
import eu.kanade.tachiyomi.util.waifu2x.UpscaleDeviceRules
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadEnhanceActivity
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadUpscaleProgress
import eu.kanade.tachiyomi.util.waifu2x.progress.ServerState
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleChapterSummary
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleProgressStore
import eu.kanade.tachiyomi.util.waifu2x.progress.activeSummary
import eu.kanade.tachiyomi.util.waifu2x.progress.visibleHistoryRows
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.upscale.model.UpscaleHistoryConfig
import tachiyomi.domain.upscale.model.UpscaleHistoryStats
import tachiyomi.domain.upscale.repository.UpscaleHistoryRepository
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.RadioItem
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.mikoColors
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.presentation.core.util.plus
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.ZoneId

/**
 * "Image enhancement" (MIKO R2.6, proposal 2.4.5): the one home of the enhancement settings.
 * Sections keep a stable order and whatever a mode adds appears *below* the mode control, so
 * picking a mode never moves the control that was tapped.
 */
class UpscalingHubScreen(
    /** R3.4: the [UpscalingHubSection.key] a settings search result opens the screen at. */
    private val section: String? = null,
) : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val backPress = LocalBackPress.current
        val screenModel = rememberScreenModel { HubScreenModel(context) }
        val preferences = screenModel.preferences

        val enhancementMode by screenModel.enhancementMode.collectAsState()
        val serverForm by screenModel.serverForm.state.collectAsState()
        val capabilities by screenModel.capabilities.collectAsState()
        val serverDetails by screenModel.serverDetails.collectAsState()
        val testUpscaleResult by screenModel.testUpscaleResult.collectAsState()
        // MIKO --> R2.1: the same numbers the reader's indicator shows, from the progress store
        val progressStore = remember { Injekt.get<UpscaleProgressStore>() }
        val summaryFlow = remember(progressStore) { progressStore.activeSummary() }
        val progressSummary by summaryFlow.collectAsState(null)
        // MIKO --> R2.5: work done while downloading shows here too (C2-12)
        val downloadActivity by remember { DownloadUpscaleProgress.activity() }.collectAsState(emptyList())
        // MIKO <--
        // MIKO <--
        val cacheSize by screenModel.cacheSize.collectAsState()
        val cacheFiles by screenModel.cacheFiles.collectAsState()
        val maxCacheMb by screenModel.maxCacheMb.collectAsState()
        val showClearConfirm by screenModel.showClearConfirm.collectAsState()
        // MIKO --> R2.4: statistics come from the history rows, so they can't disagree with it (C2-15)
        val historyStats by remember {
            Injekt.get<UpscaleHistoryRepository>()
                .subscribeRecent(UpscaleHistoryConfig.MAX_ENTRIES)
                // Batch G: the same rows the History list shows, so "Chapters" agrees with it
                .map { rows ->
                    val visible = visibleHistoryRows(rows, System.currentTimeMillis(), ZoneId.systemDefault())
                    UpscaleHistoryStats.from(visible)
                }
        }.collectAsState(UpscaleHistoryStats.EMPTY)
        // MIKO <--

        // Choosing "On my server" with no address yet puts the caret in the address field.
        val addressFocus = remember { FocusRequester() }
        var focusAddress by remember { mutableStateOf(false) }
        LaunchedEffect(focusAddress, enhancementMode) {
            if (focusAddress && enhancementMode == EnhancementMode.REMOTE) {
                withFrameNanos { }
                runCatching { addressFocus.requestFocus() }
                focusAddress = false
            }
        }
        var showCacheLimit by remember { mutableStateOf(false) }
        // R3.4: a search result scrolls to its section once (not again on coming back) and
        // unfolds Diagnostics when that is where the control is.
        val target = remember { UpscalingHubSection.fromKey(section) }
        var diagnosticsOpen by rememberSaveable { mutableStateOf(target == UpscalingHubSection.DIAGNOSTICS) }
        val listState = rememberLazyListState()
        var scrolledToTarget by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(target) {
            if (target != null && !scrolledToTarget) {
                withFrameNanos { }
                listState.scrollToItem(UpscalingHubSections.scrollIndex(target, enhancementMode))
                scrolledToTarget = true
            }
        }

        if (showClearConfirm) {
            ClearCacheDialog(
                cacheSize = cacheSize,
                cacheFiles = cacheFiles,
                onConfirm = { screenModel.clearCache() },
                onDismiss = { screenModel.showClearConfirm.value = false },
            )
        }
        if (showCacheLimit) {
            CacheLimitDialog(
                current = maxCacheMb,
                onSelect = {
                    preferences.enhancementCacheMaxSizeMb().set(it)
                    showCacheLimit = false
                },
                onDismiss = { showCacheLimit = false },
            )
        }

        val active = enhancementMode != EnhancementMode.NONE
        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(MKMR.strings.upscaling_hub_title),
                    // Batch F (B5): opened alone from the reader, the arrow closes it like Back
                    navigateUp = { if (navigator.canPop) navigator.pop() else backPress?.invoke() },
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            LazyColumn(
                state = listState,
                contentPadding = contentPadding + PaddingValues(bottom = 16.dp),
            ) {
                // Item keys and order are UpscalingHubSections.visible(enhancementMode).
                // 1. Status. Always shown, so turning a mode on never pushes the mode control down.
                item(key = "status") {
                    StatusCard(
                        mode = enhancementMode,
                        server = serverForm.test,
                        hostPort = with(preferences) { "${remoteUpscalerHost().get()}:${remoteUpscalerPort().get()}" },
                        summary = progressSummary,
                        downloads = downloadActivity,
                        onViewProgress = { navigator.push(UpscaleProgressScreen()) },
                        onOpenHistory = { navigator.push(UpscaleProgressScreen(UPSCALE_PROGRESS_TAB_HISTORY)) },
                    )
                }
                // 2. Mode
                item(key = "mode") {
                    val localAvailable = capabilities?.let(UpscaleDeviceRules::localAvailable) ?: true
                    SectionHeader(stringResource(MKMR.strings.upscale_setup_mode))
                    ConnectedChoiceRow(
                        options = listOf(
                            ChoiceOption(EnhancementMode.NONE, stringResource(MKMR.strings.reader_enhancement_none)),
                            ChoiceOption(
                                EnhancementMode.LOCAL,
                                stringResource(MKMR.strings.reader_enhancement_live),
                                // Someone already using it keeps it selectable.
                                enabled = localAvailable || enhancementMode == EnhancementMode.LOCAL,
                            ),
                            ChoiceOption(
                                EnhancementMode.REMOTE,
                                stringResource(MKMR.strings.reader_enhancement_remote),
                            ),
                        ),
                        selected = enhancementMode,
                        onSelect = { mode ->
                            screenModel.setMode(mode)
                            if (mode == EnhancementMode.REMOTE && serverForm.host.isBlank()) focusAddress = true
                        },
                        modifier = Modifier.padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 4.dp),
                    )
                    // Batch K (mockup 11): with a server the Servidor section explains itself
                    if (enhancementMode != EnhancementMode.REMOTE) SettingsInfoText(modeConsequence(enhancementMode))
                    if (!localAvailable) SettingsInfoText(MKMR.strings.upscale_setup_mode_local_unavailable)
                }
                when (enhancementMode) {
                    EnhancementMode.REMOTE -> {
                        // 3. Server
                        item(key = "server") {
                            SectionHeader(stringResource(MKMR.strings.upscale_setup_server))
                            // Batch G (mockup 11): the result row is shown under the fields too
                            UpscaleServerSection(form = screenModel.serverForm, addressFocus = addressFocus)
                        }
                        // 4. How pages are sent
                        item(key = "sending") {
                            SendingSection(preferences)
                        }
                    }
                    EnhancementMode.LOCAL -> {
                        // 5. On this device
                        item(key = "local") {
                            SectionHeader(stringResource(MKMR.strings.reader_enhancement_live))
                            LocalUpscalerSettings(
                                preferences = preferences,
                                showPreload = false,
                                recommendedPerformance = capabilities?.let(UpscaleDeviceRules::recommendedPerformance),
                            )
                        }
                    }
                }
                if (active) {
                    // 6. While you read
                    item(key = "reading") {
                        SectionHeader(stringResource(MKMR.strings.upscale_setup_while_reading))
                        // Batch K (mockup 11): "Pages ahead" heads the group, the indicator after it.
                        // The preload has its one home in Settings › Reader; here it is only shown.
                        val preload by preferences.preloadSize().collectAsState()
                        // F-12: the mockup's value row, "Pages ahead" over its number.
                        ValueRow(
                            title = stringResource(MKMR.strings.upscale_setup_preload_title),
                            subtitle = preload.toString(),
                            onClick = { navigator.push(ReaderSettingsSubpageScreen(ReaderSettingsPage.LOADING)) },
                        )
                        SettingsInfoText(MKMR.strings.upscaling_follows_page_preload)
                        OverlaySettings(preferences)
                        CheckboxItem(
                            label = stringResource(MKMR.strings.pref_show_upscale_notch),
                            pref = preferences.showUpscaleNotch(),
                        )
                    }
                    // 7. When downloading
                    item(key = "download") {
                        SectionHeader(stringResource(MKMR.strings.upscale_setup_on_download))
                        EnhanceOnDownloadSetting(preferences)
                        val onDownload by preferences.enhanceOnDownload().collectAsState()
                        if (onDownload) SettingsInfoText(MKMR.strings.upscale_setup_on_download_consequence)
                    }
                }
                // 8. Storage
                item(key = "storage") {
                    StorageSection(
                        cacheSize = cacheSize,
                        cacheFiles = cacheFiles,
                        maxCacheMb = maxCacheMb,
                        onLimitClick = { showCacheLimit = true },
                        onClearClick = { screenModel.showClearConfirm.value = true },
                    )
                }
                // History summary, opening the R2.4 history
                item(key = "history") {
                    HistorySection(
                        stats = historyStats,
                        onOpenHistory = { navigator.push(UpscaleProgressScreen(UPSCALE_PROGRESS_TAB_HISTORY)) },
                    )
                }
                // 9. Diagnostics, folded by default
                item(key = "diagnostics") {
                    DiagnosticsSection(
                        open = diagnosticsOpen,
                        onToggle = { diagnosticsOpen = !diagnosticsOpen },
                        remote = enhancementMode == EnhancementMode.REMOTE,
                        serverDetails = serverDetails,
                        testUpscaleResult = testUpscaleResult,
                        stats = historyStats,
                        onTestUpscale = screenModel::testUpscale,
                    )
                    LaunchedEffect(diagnosticsOpen, enhancementMode, serverForm.test) {
                        if (diagnosticsOpen && enhancementMode == EnhancementMode.REMOTE) {
                            screenModel.refreshServerDetails()
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun SectionHeader(text: String) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(
                    start = SettingsItemsPaddings.Horizontal,
                    end = SettingsItemsPaddings.Horizontal,
                    top = 24.dp,
                    bottom = 4.dp,
                )
                .semantics { heading() },
        )
    }

    /** A row that shows a value and opens where it is edited. */
    @Composable
    private fun ValueRow(title: String, subtitle: String?, onClick: () -> Unit) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 12.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    // MIKO --> F-12 (mockup 11): an icon, a one-word headline, the detail line and a "History"
    // link. Always shown (DECIDED D-02), so choosing a mode never moves the mode control.
    @Composable
    private fun StatusCard(
        mode: Int,
        server: ServerTestState,
        hostPort: String,
        summary: UpscaleChapterSummary?,
        downloads: List<DownloadEnhanceActivity>,
        onViewProgress: () -> Unit,
        onOpenHistory: () -> Unit,
    ) {
        val working = summary != null || downloads.isNotEmpty()
        val status = statusHeadline(mode, server, hostPort, working)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Row(
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (server is ServerTestState.Testing && mode == EnhancementMode.REMOTE) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = status.icon,
                        contentDescription = null,
                        tint = status.tint,
                        modifier = Modifier.size(24.dp),
                    )
                }
                // One TalkBack stop for the headline and its detail; the link is its own stop.
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                ) {
                    Text(text = status.title, style = MaterialTheme.typography.titleMedium)
                    if (status.detail != null) {
                        Text(
                            text = status.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                TextButton(onClick = onOpenHistory, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(MKMR.strings.upscale_progress_tab_history))
                }
            }
            // Live work (the open chapter or a download) adds its lines and a way to the progress.
            if (mode != EnhancementMode.NONE && working) {
                Column(
                    modifier = Modifier.padding(start = 52.dp, end = 16.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ProgressLines(summary = summary, downloads = downloads)
                    TextButton(
                        onClick = onViewProgress,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(MKMR.strings.upscale_setup_view_progress))
                    }
                }
            }
        }
    }

    private class StatusHeadline(
        val icon: ImageVector,
        val tint: androidx.compose.ui.graphics.Color,
        val title: String,
        val detail: String?,
    )

    /** Headline and detail of the status card for the mode and, for a server, the last test. */
    @Composable
    private fun statusHeadline(mode: Int, server: ServerTestState, hostPort: String, working: Boolean): StatusHeadline {
        val neutral = MaterialTheme.colorScheme.onSurfaceVariant
        return when (mode) {
            EnhancementMode.NONE -> StatusHeadline(
                Icons.Outlined.HideImage,
                neutral,
                stringResource(MKMR.strings.upscale_status_off),
                stringResource(MKMR.strings.upscale_status_off_hint),
            )
            EnhancementMode.LOCAL -> StatusHeadline(
                Icons.Outlined.PhoneAndroid,
                MaterialTheme.colorScheme.primary,
                stringResource(MKMR.strings.reader_enhancement_live),
                if (working) null else stringResource(MKMR.strings.upscaling_hub_idle),
            )
            else -> when (server) {
                // Batch H (mockup 11): "Aún no hay servidor…" is said once, in the row under
                // the fields; the card only names the state
                ServerTestState.NotConfigured -> StatusHeadline(
                    Icons.Outlined.CloudOff,
                    neutral,
                    stringResource(MKMR.strings.upscale_status_no_server),
                    null,
                )
                ServerTestState.Untested -> StatusHeadline(
                    Icons.Outlined.Cloud,
                    neutral,
                    stringResource(MKMR.strings.reader_enhancement_remote),
                    hostPort,
                )
                is ServerTestState.Testing -> StatusHeadline(
                    Icons.Outlined.Cloud,
                    neutral,
                    stringResource(MKMR.strings.upscale_status_testing),
                    server.hostPort,
                )
                is ServerTestState.Done -> when (val result = server.result) {
                    is ServerTestResult.Connected -> StatusHeadline(
                        // Batch L (mockup 11): the filled cloud_done
                        Icons.Filled.CloudDone,
                        MaterialTheme.mikoColors.success,
                        stringResource(MKMR.strings.upscale_status_connected),
                        if (result.model != null) {
                            stringResource(
                                MKMR.strings.upscale_status_connected_detail,
                                result.model,
                                result.latencyMs.toInt(),
                            )
                        } else {
                            stringResource(
                                MKMR.strings.upscale_status_connected_detail_no_model,
                                result.latencyMs.toInt(),
                            )
                        },
                    )
                    is ServerTestResult.NotReady -> StatusHeadline(
                        Icons.Outlined.WarningAmber,
                        MaterialTheme.mikoColors.warning,
                        stringResource(MKMR.strings.upscale_status_not_ready),
                        serverTestText(server),
                    )
                    // Batch G (mockup 12): the cause is said once, in the error row under the
                    // fields; the card says when the server was last tried
                    is ServerTestResult.Failed -> StatusHeadline(
                        Icons.Outlined.CloudOff,
                        MaterialTheme.colorScheme.error,
                        stringResource(
                            if (result.cause.isServerUnreachable) {
                                MKMR.strings.upscale_status_offline
                            } else {
                                MKMR.strings.upscale_status_error
                            },
                        ),
                        stringResource(MKMR.strings.upscale_status_last_attempt_now),
                    )
                }
            }
        }
    }
    // MIKO <--

    @Composable
    private fun ProgressLines(summary: UpscaleChapterSummary?, downloads: List<DownloadEnhanceActivity>) {
        // MIKO --> R2.5: chapters enhanced while downloading, one line each
        downloads.forEach { activity ->
            Text(
                text = stringResource(
                    MKMR.strings.upscaling_hub_download_line,
                    activity.chapterName,
                    downloadPhaseText(activity.phase),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        // MIKO <--
        // MIKO --> R2.1: the chapter open in the reader, counted against all its pages
        if (summary == null) {
            if (downloads.isEmpty()) {
                Text(
                    text = stringResource(MKMR.strings.upscaling_hub_idle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return
        }
        val pending = summary.queued + summary.working
        // Batch K: a finished chapter no longer reads "Mejorando · 19 de 19"
        val finished = pending == 0 && summary.failed == 0 && summary.done + summary.skipped >= summary.total
        Text(
            text = if (finished) {
                stringResource(MKMR.strings.upscale_indicator_done_title) + " · " +
                    stringResource(MKMR.strings.upscale_indicator_done_detail, summary.done, summary.total)
            } else {
                stringResource(MKMR.strings.upscale_indicator_processing_title, summary.done, summary.total)
            },
            style = MaterialTheme.typography.bodyMedium,
        )
        if (pending > 0) {
            Text(
                text = stringResource(MKMR.strings.upscaling_hub_queued, pending.toString()),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (summary.skipped > 0) {
            Text(
                text = stringResource(MKMR.strings.upscale_indicator_skipped, summary.skipped),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (summary.failed > 0) {
            Text(
                text = stringResource(MKMR.strings.upscaling_hub_failed, summary.failed.toString()),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        summary.lastFailure?.let { failure ->
            Text(
                text = stringResource(MKMR.strings.upscaling_hub_last_error, causeText(failure.cause)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        // MIKO <--
    }

    /** The four strategies as two questions; both write `pref_remote_upscale_strategy`. */
    @Composable
    private fun SendingSection(preferences: ReaderPreferences) {
        val strategy by preferences.remoteUpscaleStrategy().collectAsState()
        val sendLink = RemoteStrategyChoice.sendsLink(strategy)
        val batch = RemoteStrategyChoice.batched(strategy)
        val rowModifier = Modifier.padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 4.dp)

        SectionHeader(stringResource(MKMR.strings.reader_remote_strategy))
        SubLabel(stringResource(MKMR.strings.upscale_setup_send_what))
        ConnectedChoiceRow(
            options = listOf(
                ChoiceOption(false, stringResource(MKMR.strings.upscale_setup_send_image)),
                ChoiceOption(true, stringResource(MKMR.strings.upscale_setup_send_link)),
            ),
            selected = sendLink,
            onSelect = { preferences.remoteUpscaleStrategy().set(RemoteStrategyChoice.strategy(it, batch)) },
            modifier = rowModifier,
        )
        SubLabel(stringResource(MKMR.strings.upscale_setup_send_how))
        ConnectedChoiceRow(
            options = listOf(
                ChoiceOption(false, stringResource(MKMR.strings.upscale_setup_send_single)),
                ChoiceOption(true, stringResource(MKMR.strings.upscale_setup_send_batch)),
            ),
            selected = batch,
            onSelect = { preferences.remoteUpscaleStrategy().set(RemoteStrategyChoice.strategy(sendLink, it)) },
            modifier = rowModifier,
        )
        // Batch K (mockup 11): one helper line under both questions instead of three
        SettingsInfoText(MKMR.strings.upscale_setup_send_link_hint)
    }

    @Composable
    private fun SubLabel(text: String) {
        // Batch K (mockup 11): a quiet label over each question
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = SettingsItemsPaddings.Horizontal,
                end = SettingsItemsPaddings.Horizontal,
                top = 8.dp,
            ),
        )
    }

    @Composable
    private fun StorageSection(
        cacheSize: Long,
        cacheFiles: Int,
        maxCacheMb: Int,
        onLimitClick: () -> Unit,
        onClearClick: () -> Unit,
    ) {
        SectionHeader(stringResource(MKMR.strings.upscale_setup_storage))
        Text(
            text = stringResource(
                MKMR.strings.upscale_setup_cache_usage,
                formatBytes(cacheSize),
                stringResource(MKMR.strings.upscaling_hub_cache_files, cacheFiles.toString()),
            ),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 4.dp),
        )
        ValueRow(
            title = stringResource(MKMR.strings.upscaling_hub_cache_limit),
            subtitle = formatBytes(maxCacheMb.toLong() * 1024L * 1024L),
            onClick = onLimitClick,
        )
        OutlinedButton(
            onClick = onClearClick,
            enabled = cacheFiles > 0,
            modifier = Modifier
                .padding(horizontal = SettingsItemsPaddings.Horizontal)
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(MKMR.strings.upscaling_hub_clear_cache))
        }
    }

    @Composable
    private fun ClearCacheDialog(cacheSize: Long, cacheFiles: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(MKMR.strings.upscale_setup_clear_title)) },
            text = {
                Text(
                    pluralStringResource(
                        MKMR.plurals.upscale_setup_clear_confirm,
                        cacheFiles,
                        cacheFiles,
                        formatBytes(cacheSize),
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirm) {
                    Text(stringResource(MKMR.strings.upscaling_hub_clear_cache))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            },
        )
    }

    /** A list instead of seven chips (proposal 2.4.5, section 8). */
    @Composable
    private fun CacheLimitDialog(current: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(MKMR.strings.upscaling_hub_cache_limit)) },
            text = {
                Column {
                    CACHE_LIMITS_MB.forEach { mb ->
                        RadioItem(
                            label = formatBytes(mb.toLong() * 1024L * 1024L),
                            selected = current == mb,
                            onClick = { onSelect(mb) },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            },
        )
    }

    // MIKO --> R2.4: the history's totals over its window (100 chapters / 30 days)
    @Composable
    private fun HistorySection(stats: UpscaleHistoryStats, onOpenHistory: () -> Unit) {
        SectionHeader(stringResource(MKMR.strings.upscale_progress_tab_history))
        Column(
            modifier = Modifier.padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(MKMR.strings.upscale_stats_window),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(MKMR.strings.upscale_stats_chapters, stats.sessions),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = stringResource(
                    MKMR.strings.upscale_stats_pages,
                    stats.pagesDone,
                    stats.pagesOnDevice,
                    stats.pagesOnServer,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (stats.pagesFailed > 0 || stats.pagesSkipped > 0) {
                Text(
                    text = stringResource(MKMR.strings.upscale_stats_failed, stats.pagesFailed, stats.pagesSkipped),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            OutlinedButton(onClick = onOpenHistory, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(MKMR.strings.upscale_stats_open_history))
            }
        }
    }
    // MIKO <--

    @Composable
    private fun DiagnosticsSection(
        open: Boolean,
        onToggle: () -> Unit,
        remote: Boolean,
        serverDetails: Map<String, Any?>?,
        testUpscaleResult: String?,
        stats: UpscaleHistoryStats,
        onTestUpscale: () -> Unit,
    ) {
        val stateText = stringResource(
            if (open) MKMR.strings.upscale_setup_expanded else MKMR.strings.upscale_setup_collapsed,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics { stateDescription = stateText }
                .padding(start = SettingsItemsPaddings.Horizontal, end = SettingsItemsPaddings.Horizontal, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(MKMR.strings.upscale_setup_diagnostics),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            Icon(
                imageVector = if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
            )
        }
        if (!open) return
        Column(
            modifier = Modifier.padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (remote) {
                serverDetails?.let { ServerDetails(it) }
                OutlinedButton(onClick = onTestUpscale, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(MKMR.strings.upscaling_hub_test_upscale))
                }
                if (testUpscaleResult != null) {
                    Text(
                        text = testUpscaleResult,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            stats.avgMsPerPage?.let { avg ->
                Text(
                    text = stringResource(MKMR.strings.upscaling_hub_stats_avg_time, avg.toString()),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            // Real traffic only; nothing is shown until the server path reports it.
            if (stats.bytesSent > 0L || stats.bytesReceived > 0L) {
                Text(
                    text = stringResource(
                        MKMR.strings.upscaling_hub_stats_bytes,
                        formatBytes(stats.bytesSent),
                        formatBytes(stats.bytesReceived),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    @Composable
    private fun ServerDetails(map: Map<String, Any?>) {
        val uptime = map["uptime_seconds"]
        val requests = map["requests_processed"]
        // One name for the model everywhere: the display name, else the id (C2-16).
        val model = map["model_display_name"] ?: map["model"]
        val scale = map["scale"]
        val noise = map["noise"]
        val gpu = map["gpu"]

        if (uptime != null) {
            Text(
                text = stringResource(MKMR.strings.upscaling_hub_uptime, formatUptime(uptime)),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (requests != null) {
            Text(
                text = stringResource(MKMR.strings.upscaling_hub_requests_processed, requests.toString()),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (model != null || scale != null || noise != null || gpu != null) {
            // MIKO --> R0.14: translated labels; the server's GPU value may already say "GPU:"
            val gpuValue = gpu?.toString()?.trim()?.removePrefix("GPU:")?.trim()
            val gpuText = if (gpuValue.equals("not detected", ignoreCase = true)) {
                stringResource(MKMR.strings.upscaling_hub_gpu_not_detected)
            } else {
                gpuValue
            }
            val parts = listOfNotNull(
                model?.let { stringResource(MKMR.strings.upscaling_hub_server_model, it.toString()) },
                scale?.let { stringResource(MKMR.strings.upscaling_hub_server_scale, it.toString()) },
                noise?.let { stringResource(MKMR.strings.upscaling_hub_server_noise, it.toString()) },
                gpuText?.let { stringResource(MKMR.strings.upscaling_hub_server_gpu, it) },
            )
            // MIKO <--
            Text(
                text = parts.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    private fun formatUptime(value: Any?): String {
        val secs = when (value) {
            is Number -> value.toLong()
            else -> return value.toString()
        }
        val h = secs / 3600
        val m = (secs % 3600) / 60
        val s = secs % 60
        return if (h > 0) {
            "${h}h ${m}m"
        } else if (m > 0) {
            "${m}m ${s}s"
        } else {
            "${s}s"
        }
    }

    class HubScreenModel(context: Context) : ScreenModel {

        // Never retain the Activity context a ScreenModel outlives.
        private val appContext = context.applicationContext

        val preferences by lazy { Injekt.get<ReaderPreferences>() }

        val enhancementMode = preferences.enhancementMode().stateIn(ioCoroutineScope)
        val serverForm = UpscaleServerForm(preferences, ioCoroutineScope)
        val serverDetails = MutableStateFlow<Map<String, Any?>?>(null)
        val capabilities = MutableStateFlow<UpscaleDeviceCapabilities?>(null)
        val testUpscaleResult = MutableStateFlow<String?>(null)
        val cacheSize = MutableStateFlow(0L)
        val cacheFiles = MutableStateFlow(0)
        val maxCacheMb = preferences.enhancementCacheMaxSizeMb().stateIn(ioCoroutineScope)
        val showClearConfirm = MutableStateFlow(false)

        init {
            ImageEnhancementCache.init(appContext)
            ioCoroutineScope.launch {
                capabilities.value = UpscaleDeviceCapabilities.read(appContext)
            }
            ioCoroutineScope.launch {
                cacheSize.value = ImageEnhancementCache.cacheSizeBytes()
                cacheFiles.value = ImageEnhancementCache.cacheFileCount()
            }
            // Test the saved server on entry and whenever "On my server" is chosen.
            ioCoroutineScope.launch {
                enhancementMode.collect { mode ->
                    if (mode == EnhancementMode.REMOTE) serverForm.test()
                }
            }
            // Apply cache-limit changes immediately (the trim itself runs on the next save).
            ioCoroutineScope.launch {
                maxCacheMb.collect { ImageEnhancementCache.maxCacheSizeMb = it }
            }
        }

        fun setMode(mode: Int) {
            if (mode == preferences.enhancementMode().get()) return
            // A first on-device activation starts at the device's recommended performance; read
            // before the mode is written, which marks enhancement as activated.
            if (mode == EnhancementMode.LOCAL) {
                UpscaleDeviceRules.applyFirstActivationDefaults(
                    preferences,
                    capabilities.value ?: UpscaleDeviceCapabilities.read(appContext),
                )
            }
            preferences.enhancementMode().set(mode)
        }

        fun refreshServerDetails() {
            ioCoroutineScope.launch {
                val host = preferences.remoteUpscalerHost().get()
                val port = preferences.remoteUpscalerPort().get()
                serverDetails.value = if (host.isBlank()) null else RemoteUpscaler.checkStatus(host, port)
            }
        }

        fun testUpscale() {
            ioCoroutineScope.launch {
                testUpscaleResult.value = "…"
                val host = preferences.remoteUpscalerHost().get()
                val port = preferences.remoteUpscalerPort().get()
                val start = System.currentTimeMillis()
                try {
                    val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
                    Canvas(bitmap).drawColor(Color.WHITE)
                    val result = RemoteUpscaler.process(bitmap, host, port)
                    val ms = System.currentTimeMillis() - start
                    testUpscaleResult.value = if (result != null) {
                        appContext.stringResource(
                            MKMR.strings.upscale_setup_test_upscale_ok,
                            ms.toInt(),
                            result.width,
                            result.height,
                        )
                    } else {
                        appContext.stringResource(MKMR.strings.remote_status_failed)
                    }
                } catch (e: Exception) {
                    testUpscaleResult.value =
                        appContext.stringResource(MKMR.strings.upscaling_detail_error, e.message.orEmpty())
                }
            }
        }

        fun clearCache() {
            ioCoroutineScope.launch {
                showClearConfirm.value = false
                ImageEnhancementCache.clear(appContext)
                cacheSize.value = ImageEnhancementCache.cacheSizeBytes()
                cacheFiles.value = ImageEnhancementCache.cacheFileCount()
            }
        }
    }

    companion object {
        private val CACHE_LIMITS_MB = listOf(512, 1024, 2048, 3 * 1024, 4 * 1024, 6 * 1024, 8 * 1024)
    }
}

private fun modeLabel(mode: Int) = when (mode) {
    EnhancementMode.LOCAL -> MKMR.strings.reader_enhancement_live
    EnhancementMode.REMOTE -> MKMR.strings.reader_enhancement_remote
    else -> MKMR.strings.reader_enhancement_none
}

/** The line under the mode control: what the chosen mode costs. */
internal fun modeConsequence(mode: Int) = when (mode) {
    EnhancementMode.LOCAL -> MKMR.strings.upscale_setup_mode_local_hint
    EnhancementMode.REMOTE -> MKMR.strings.upscale_setup_mode_remote_hint
    else -> MKMR.strings.upscale_setup_mode_off_hint
}

// Batch G: in the app's language, "32,2 MB" in Spanish
internal fun formatBytes(bytes: Long): String = formatFileSize(bytes)

/**
 * Subtitle of the "Image enhancement" row in the root of Settings: the mode and, for a server,
 * its address. Reads preferences only; testing the server is the screen's job.
 */
@Composable
internal fun upscaleSettingsSummary(): String {
    val preferences = remember { Injekt.get<ReaderPreferences>() }
    val mode by preferences.enhancementMode().collectAsState()
    val host by preferences.remoteUpscalerHost().collectAsState()
    val port by preferences.remoteUpscalerPort().collectAsState()
    // MIKO --> F-26: a server the reader last found unreachable says so instead of its address
    val store = remember { Injekt.get<UpscaleProgressStore>() }
    val server by remember(store) { store.snapshot.map { it.server } }.collectAsState(ServerState.Ok)
    // MIKO <--
    // Batch F (mockups 18/19): "En un servidor · conectado" when the server answers /status;
    // asked once per address while the summary is on screen, the address until it answers.
    val answers by produceState<Boolean?>(null, mode, host, port) {
        value = if (mode == EnhancementMode.REMOTE && host.isNotBlank()) {
            runCatching { RemoteUpscaler.checkStatus(host, port) != null }.getOrNull()
        } else {
            null
        }
    }
    val modeText = stringResource(modeLabel(mode))
    if (mode != EnhancementMode.REMOTE) return modeText
    val serverText = when {
        host.isBlank() -> stringResource(MKMR.strings.upscale_setup_state_no_server)
        answers == true -> stringResource(MKMR.strings.upscale_setup_state_connected)
        server is ServerState.Offline || answers == false -> stringResource(MKMR.strings.upscale_setup_state_offline)
        else -> "$host:$port"
    }
    return stringResource(MKMR.strings.upscale_setup_state_line, modeText, serverText)
}
