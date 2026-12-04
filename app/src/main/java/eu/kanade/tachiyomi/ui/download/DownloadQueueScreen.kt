package eu.kanade.tachiyomi.ui.download

import android.view.LayoutInflater
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.components.LabeledExtendedFloatingActionButton
import eu.kanade.presentation.components.NestedMenuItem
import eu.kanade.presentation.theme.colorscheme.AndroidViewColorScheme
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.databinding.DownloadListBinding
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.collectLatest
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchUI
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.Pill
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyState
import tachiyomi.presentation.core.screens.EmptyStateAction
import kotlin.math.roundToInt

object DownloadQueueScreen : Screen() {
    @Suppress("unused")
    private fun readResolve(): Any = DownloadQueueScreen

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val screenModel = rememberScreenModel {
            DownloadQueueScreenModel(
                // KMK -->
                navigator = navigator,
                // KMK <--
            )
        }
        val downloadList by screenModel.state.collectAsState()
        val downloadCount by remember {
            derivedStateOf { downloadList.sumOf { it.subItems.size } }
        }

        // MIKO --> R4.4: the queue state drives the rows' text and the paused banner; cancels can be undone
        val isQueueRunning by screenModel.isDownloaderRunning.collectAsState()
        // F-29: the folded "Completed today" section
        val completedToday by screenModel.completedTodayState.collectAsState()
        val snackbarHostState = remember { SnackbarHostState() }
        val context = LocalContext.current
        LaunchedEffect(Unit) {
            screenModel.cancelled.collectLatest { batch ->
                val result = snackbarHostState.showSnackbar(
                    message = context.pluralStringResource(
                        MKMR.plurals.download_cancelled,
                        batch.cancelled.size,
                        batch.cancelled.size,
                    ),
                    actionLabel = context.stringResource(MR.strings.action_undo),
                    withDismissAction = true,
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) screenModel.undoCancel(batch)
            }
        }
        // MIKO <--

        val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
        var fabExpanded by remember { mutableStateOf(true) }
        val nestedScrollConnection = remember {
            // All this lines just for fab state :/
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    fabExpanded = available.y >= 0
                    return scrollBehavior.nestedScrollConnection.onPreScroll(available, source)
                }

                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    return scrollBehavior.nestedScrollConnection.onPostScroll(consumed, available, source)
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    return scrollBehavior.nestedScrollConnection.onPreFling(available)
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    return scrollBehavior.nestedScrollConnection.onPostFling(consumed, available)
                }
            }
        }

        Scaffold(
            // MIKO -->
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            // MIKO <--
            topBar = {
                AppBar(
                    titleContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(MR.strings.label_download_queue),
                                maxLines = 1,
                                modifier = Modifier.weight(1f, false),
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (downloadCount > 0) {
                                val pillAlpha = if (isSystemInDarkTheme()) 0.12f else 0.08f
                                Pill(
                                    text = "$downloadCount",
                                    modifier = Modifier.padding(start = 4.dp),
                                    color = MaterialTheme.colorScheme.onBackground
                                        .copy(alpha = pillAlpha),
                                    fontSize = 14.sp,
                                )
                            }
                        }
                    },
                    navigateUp = navigator::pop,
                    actions = {
                        // MIKO --> hoisted so the library action can live outside the "queue not empty" branch
                        var sortExpanded by remember { mutableStateOf(false) }
                        // MIKO <--
                        if (downloadList.isNotEmpty()) {
                            val onDismissRequest = { sortExpanded = false }
                            DropdownMenu(
                                expanded = sortExpanded,
                                onDismissRequest = onDismissRequest,
                            ) {
                                NestedMenuItem(
                                    text = { Text(text = stringResource(MR.strings.action_order_by_upload_date)) },
                                    children = { closeMenu ->
                                        DropdownMenuItem(
                                            text = { Text(text = stringResource(MR.strings.action_newest)) },
                                            onClick = {
                                                screenModel.reorderQueue(
                                                    { it.download.chapter.dateUpload },
                                                    true,
                                                )
                                                closeMenu()
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text(text = stringResource(MR.strings.action_oldest)) },
                                            onClick = {
                                                screenModel.reorderQueue(
                                                    { it.download.chapter.dateUpload },
                                                    false,
                                                )
                                                closeMenu()
                                            },
                                        )
                                    },
                                )
                                NestedMenuItem(
                                    text = { Text(text = stringResource(MR.strings.action_order_by_chapter_number)) },
                                    children = { closeMenu ->
                                        DropdownMenuItem(
                                            text = { Text(text = stringResource(MR.strings.action_asc)) },
                                            onClick = {
                                                screenModel.reorderQueue(
                                                    { it.download.chapter.chapterNumber },
                                                    false,
                                                )
                                                closeMenu()
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text(text = stringResource(MR.strings.action_desc)) },
                                            onClick = {
                                                screenModel.reorderQueue(
                                                    { it.download.chapter.chapterNumber },
                                                    true,
                                                )
                                                closeMenu()
                                            },
                                        )
                                    },
                                )
                            }
                        }

                        // MIKO -->
                        val sortTitle = stringResource(MR.strings.action_sort)
                        val cancelAllTitle = stringResource(MR.strings.action_cancel_all)
                        val libraryUnreadTitle = stringResource(MKMR.strings.action_download_library_unread)
                        AppBarActions(
                            buildList<AppBar.AppBarAction> {
                                if (downloadList.isNotEmpty()) {
                                    add(
                                        AppBar.Action(
                                            title = sortTitle,
                                            icon = Icons.AutoMirrored.Outlined.Sort,
                                            onClick = { sortExpanded = true },
                                        ),
                                    )
                                }
                                add(
                                    AppBar.OverflowAction(
                                        title = libraryUnreadTitle,
                                        onClick = { screenModel.showLibraryUnreadDialog() },
                                    ),
                                )
                                if (downloadList.isNotEmpty()) {
                                    add(
                                        AppBar.OverflowAction(
                                            title = cancelAllTitle,
                                            onClick = { screenModel.clearQueue() },
                                        ),
                                    )
                                }
                            }.toImmutableList(),
                        )
                        // MIKO <--
                    },
                    scrollBehavior = scrollBehavior,
                )
            },
            floatingActionButton = {
                val isRunning by screenModel.isDownloaderRunning.collectAsState()
                // MIKO -->
                LabeledExtendedFloatingActionButton(
                    text = stringResource(if (isRunning) MR.strings.action_pause else MR.strings.action_resume),
                    icon = if (isRunning) Icons.Outlined.Pause else Icons.Filled.PlayArrow,
                    // MIKO <--
                    onClick = {
                        if (isRunning) {
                            screenModel.pauseDownloads()
                        } else {
                            screenModel.startDownloads()
                        }
                    },
                    expanded = fabExpanded,
                    modifier = Modifier.animateFloatingActionButton(
                        visible = downloadList.isNotEmpty(),
                        alignment = Alignment.BottomEnd,
                    ),
                )
            },
        ) { contentPadding ->
            if (downloadList.isEmpty()) {
                // MIKO --> R4.4: the shared empty state (R4.2), with the one useful next step
                // F-29: what finished today stays reachable once the queue is empty
                Column(modifier = Modifier.padding(contentPadding)) {
                    if (completedToday.isNotEmpty()) {
                        DownloadCompletedTodaySection(
                            entries = completedToday,
                            onClickEntry = { screenModel.showManga(it.mangaId) },
                        )
                    }
                    EmptyState(
                        message = stringResource(MR.strings.information_no_downloads),
                        modifier = Modifier.weight(1f),
                        primaryAction = EmptyStateAction(
                            label = stringResource(MKMR.strings.action_download_library_unread),
                            icon = Icons.Outlined.Download,
                            onClick = screenModel::showLibraryUnreadDialog,
                        ),
                    )
                }
                // MIKO <--
                return@Scaffold
            }

            val density = LocalDensity.current
            val layoutDirection = LocalLayoutDirection.current
            val left = with(density) { contentPadding.calculateLeftPadding(layoutDirection).toPx().roundToInt() }
            val top = with(density) { contentPadding.calculateTopPadding().toPx().roundToInt() }
            val right = with(density) { contentPadding.calculateRightPadding(layoutDirection).toPx().roundToInt() }
            val bottom = with(density) {
                // MIKO --> R4.4 (DL-15): the last row clears the FAB
                (contentPadding.calculateBottomPadding() + DownloadQueueFabClearance).toPx().roundToInt()
                // MIKO <--
            }

            // KMK -->
            val colorScheme = AndroidViewColorScheme(MaterialTheme.colorScheme)
            // KMK <--

            // MIKO --> R4.4: "Downloads paused · Resume" above the list while the queue is stopped
            Column(modifier = Modifier.nestedScroll(nestedScrollConnection)) {
                if (!isQueueRunning) {
                    DownloadsPausedBanner(
                        onResume = screenModel::startDownloads,
                        modifier = Modifier.padding(top = contentPadding.calculateTopPadding()),
                    )
                }
                // F-29: finished chapters stay in a folded section above the queue
                if (completedToday.isNotEmpty()) {
                    DownloadCompletedTodaySection(
                        entries = completedToday,
                        onClickEntry = { screenModel.showManga(it.mangaId) },
                        modifier = Modifier.padding(
                            top = if (isQueueRunning) contentPadding.calculateTopPadding() else 0.dp,
                        ),
                    )
                }
                // MIKO <--
                AndroidView(
                    modifier = Modifier.fillMaxWidth(),
                    factory = { context ->
                        screenModel.controllerBinding = DownloadListBinding.inflate(LayoutInflater.from(context))
                        screenModel.adapter = DownloadAdapter(
                            screenModel.listener,
                            // KMK -->
                            colorScheme,
                            // KMK <--
                        )
                        screenModel.controllerBinding.root.adapter = screenModel.adapter
                        screenModel.adapter?.isHandleDragEnabled = true
                        screenModel.controllerBinding.root.layoutManager = LinearLayoutManager(context)

                        ViewCompat.setNestedScrollingEnabled(screenModel.controllerBinding.root, true)

                        scope.launchUI {
                            screenModel.getDownloadStatusFlow()
                                .collect(screenModel::onStatusChange)
                        }
                        scope.launchUI {
                            screenModel.getDownloadProgressFlow()
                                .collect(screenModel::onUpdateDownloadedPages)
                        }

                        screenModel.controllerBinding.root
                    },
                    update = {
                        screenModel.controllerBinding.root
                            .updatePadding(
                                left = left,
                                // MIKO --> the banner (or the completed section) already sits below the app bar
                                top = if (isQueueRunning && completedToday.isEmpty()) top else 0,
                                // MIKO <--
                                right = right,
                                bottom = bottom,
                            )

                        screenModel.adapter?.updateDataSet(downloadList)
                        // MIKO -->
                        screenModel.adapter?.setQueueRunning(isQueueRunning)
                        // MIKO <--
                    },
                )
            }
        }

        // MIKO -->
        when (val dialog = screenModel.dialog.collectAsState().value) {
            is DownloadQueueScreenModel.Dialog.ConfirmLibraryUnread -> {
                AlertDialog(
                    onDismissRequest = screenModel::dismissDialog,
                    title = { Text(text = stringResource(MKMR.strings.action_download_library_unread)) },
                    text = {
                        Text(
                            text = stringResource(
                                MKMR.strings.download_library_unread_confirm,
                                dialog.seriesCount,
                            ),
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = screenModel::downloadLibraryUnread) {
                            Text(text = stringResource(MR.strings.action_ok))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = screenModel::dismissDialog) {
                            Text(text = stringResource(MR.strings.action_cancel))
                        }
                    },
                )
            }
            null -> {}
        }
        // MIKO <--
    }
}

// MIKO --> R4.4: the FAB's height plus its margin, so the last row's icons are never under it
private val DownloadQueueFabClearance = 88.dp

/** C2-33 (DL-05): the paused state is said once, in words, with the way out next to it. */
@Composable
private fun DownloadsPausedBanner(onResume: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Pause,
                contentDescription = null,
                modifier = Modifier.padding(end = 12.dp),
            )
            Text(
                text = stringResource(MKMR.strings.download_queue_paused_banner),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .weight(1f)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
            TextButton(onClick = onResume) {
                Text(text = stringResource(MR.strings.action_resume))
            }
        }
    }
}
// MIKO <--
