package eu.kanade.presentation.activity

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Downloading
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.browse.components.categoryNamesShort
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.journal.ReceiptCopy
import eu.kanade.presentation.journal.receiptCopyText
import eu.kanade.presentation.util.formatChapterNumber
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.journal.ActionJournalConfig
import tachiyomi.domain.journal.model.ActionEffect
import tachiyomi.domain.journal.model.ActionKind
import tachiyomi.domain.journal.model.ActionOrigin
import tachiyomi.domain.journal.model.JournalCodec
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.components.readableContentWidth
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date
import java.util.Locale

/**
 * MIKO — the Activity screen (R1.3): the action journal grouped by day, one 72 dp row per entry
 * with its own "Undo". Each row reads as one unit to TalkBack ("10 moved to Action, today 22:24,
 * Can be undone"), with "Undo" as a custom action and the state always said in text.
 */
@Composable
fun ActivityScreenContent(
    isLoading: Boolean,
    loadFailed: Boolean,
    groups: List<ActivityDayGroup>,
    undoing: ImmutableSet<Long>,
    snackbarHostState: SnackbarHostState,
    navigateUp: () -> Unit,
    onRetry: () -> Unit,
    onUndo: (ActivityEntry) -> Unit,
    onOpenEntry: (ActivityEntry) -> Unit,
    // MIKO F-04: the "In progress" section
    running: ImmutableList<RunningJob> = persistentListOf(),
    onJobAction: (RunningJob, JobAction) -> Unit = { _, _ -> },
) {
    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(MKMR.strings.activity_title),
                navigateUp = navigateUp,
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        when {
            isLoading -> LoadingScreen(Modifier.padding(contentPadding))
            loadFailed -> EmptyScreen(
                message = stringResource(MKMR.strings.activity_load_error),
                modifier = Modifier.padding(contentPadding),
                actions = persistentListOf(
                    EmptyScreenAction(MR.strings.action_retry, Icons.Outlined.Refresh, onRetry),
                ),
            )
            groups.isEmpty() && running.isEmpty() -> ActivityEmpty(Modifier.padding(contentPadding))
            else -> ActivityList(
                groups = groups,
                running = running,
                undoing = undoing,
                contentPadding = contentPadding,
                onUndo = onUndo,
                onOpenEntry = onOpenEntry,
                onJobAction = onJobAction,
            )
        }
    }
}

@Composable
private fun ActivityEmpty(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Batch K (mockup V03): the `history` glyph above the title
        Icon(
            imageVector = Icons.Outlined.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(32.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(MKMR.strings.activity_empty_title),
            // Batch L (mockup V03): the headline is about 22 sp
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(MKMR.strings.activity_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ActivityList(
    groups: List<ActivityDayGroup>,
    running: ImmutableList<RunningJob>,
    undoing: ImmutableSet<Long>,
    contentPadding: PaddingValues,
    onUndo: (ActivityEntry) -> Unit,
    onOpenEntry: (ActivityEntry) -> Unit,
    onJobAction: (RunningJob, JobAction) -> Unit,
) {
    LazyColumn(
        // L18: rows stop at a readable width on a landscape tablet instead of 1280 dp
        modifier = Modifier.readableContentWidth(),
        contentPadding = contentPadding,
    ) {
        // MIKO --> F-04 (mockup 02): "In progress" above the journal, only while a job runs
        if (running.isNotEmpty()) {
            item(key = "running", contentType = "section") {
                ActivitySectionHeader(stringResource(MKMR.strings.activity_section_running))
            }
            items(items = running, key = { "job-${it.kind.name}" }, contentType = { "job" }) { job ->
                RunningJobRow(job = job, onAction = { onJobAction(job, it) })
            }
            item(key = "running-divider", contentType = "divider") {
                HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
            }
            if (groups.isEmpty()) {
                item(key = "empty", contentType = "empty") {
                    ActivityEmpty(Modifier.padding(vertical = 48.dp))
                }
            }
        }
        // MIKO <--
        groups.forEach { group ->
            item(key = "day-${group.day}", contentType = "section") {
                // MIKO: mockup 02, the day is the section heading ("Hoy", "Ayer")
                ActivitySectionHeader(dayLabel(group.day))
            }
            items(items = group.entries, key = { it.record.id }, contentType = { "entry" }) { entry ->
                ActivityRow(
                    entry = entry,
                    day = group.day,
                    isUndoing = entry.record.id in undoing,
                    onOpen = { onOpenEntry(entry) },
                    onUndo = { onUndo(entry) },
                )
            }
        }
        // MIKO --> F-18 (mockup 02): what the journal keeps
        if (groups.isNotEmpty()) {
            item(key = "retention", contentType = "footer") {
                Text(
                    text = stringResource(
                        MKMR.strings.activity_retention,
                        ActionJournalConfig.MAX_ENTRIES.toInt(),
                        ActionJournalConfig.MAX_AGE_DAYS,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(
                        horizontal = MaterialTheme.padding.medium,
                        vertical = MaterialTheme.padding.medium,
                    ),
                )
            }
        }
        // MIKO <--
    }
}

@Composable
private fun ActivitySectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(
                start = MaterialTheme.padding.medium,
                end = MaterialTheme.padding.medium,
                top = 16.dp,
                bottom = 8.dp,
            )
            .semantics { heading() },
    )
}

/**
 * MIKO F-04 — one long job (mockup 02): icon, title, "1 of 2 titles · K - Return of Kings", a
 * linear bar and the labelled buttons ("Pause", "Cancel"). TalkBack reads the row as one unit with
 * the buttons as custom actions, like the journal rows.
 */
@Composable
private fun RunningJobRow(job: RunningJob, onAction: (JobAction) -> Unit) {
    val context = LocalContext.current
    val title = context.jobTitleText(job)
    val support = context.jobSupportText(job)
    val actions = job.actions()
    val actionLabels = actions.map { context.jobActionText(it) }
    val progress = job.progress
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = listOfNotNull(title, support).joinToString(", ")
                if (progress != null) {
                    progressBarRangeInfo = ProgressBarRangeInfo(progress.fraction, 0f..1f)
                }
                customActions = actions.mapIndexed { index, action ->
                    CustomAccessibilityAction(actionLabels[index]) {
                        onAction(action)
                        true
                    }
                }
            }
            .padding(
                start = MaterialTheme.padding.medium,
                end = MaterialTheme.padding.medium,
                top = 8.dp,
            ),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = job.kind.icon(),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (support != null) {
                Text(
                    text = support,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!job.ready) {
                Spacer(Modifier.height(12.dp))
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress.fraction },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
            if (actions.isNotEmpty()) {
                // The buttons' text lines up with the title above.
                Row(modifier = Modifier.offset(x = (-12).dp)) {
                    actions.forEachIndexed { index, action ->
                        TextButton(
                            onClick = { onAction(action) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(actionLabels[index])
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

private fun RunningJobKind.icon(): ImageVector = when (this) {
    RunningJobKind.RECOMMENDATIONS -> Icons.Outlined.TravelExplore
    RunningJobKind.LIBRARY_UPDATE -> Icons.Outlined.Sync
    RunningJobKind.DOWNLOADS -> Icons.Outlined.Downloading
    RunningJobKind.ENHANCEMENT -> Icons.Outlined.AutoAwesome
}

private fun Context.jobTitleText(job: RunningJob): String = stringResource(
    when (job.kind) {
        RunningJobKind.RECOMMENDATIONS -> if (job.ready) {
            MKMR.strings.activity_job_recommendations_ready
        } else {
            MKMR.strings.activity_job_recommendations
        }
        RunningJobKind.LIBRARY_UPDATE -> MKMR.strings.activity_job_library_update
        RunningJobKind.DOWNLOADS -> if (job.paused) {
            MKMR.strings.activity_job_downloads_paused
        } else {
            MKMR.strings.activity_job_downloads
        }
        RunningJobKind.ENHANCEMENT -> MKMR.strings.activity_job_enhancement
    },
)

/** "1 of 2 titles · K - Return of Kings"; "Paused" leads while a search is held. */
private fun Context.jobSupportText(job: RunningJob): String? {
    if (job.ready) return stringResource(MKMR.strings.activity_job_recommendations_ready_body)
    val progress = job.progress
    val count = when {
        progress == null -> stringResource(MKMR.strings.activity_job_preparing)
        else -> pluralStringResource(
            when (job.kind) {
                RunningJobKind.RECOMMENDATIONS,
                RunningJobKind.LIBRARY_UPDATE,
                -> MKMR.plurals.activity_job_titles_progress
                RunningJobKind.DOWNLOADS -> MKMR.plurals.activity_job_chapters_progress
                RunningJobKind.ENHANCEMENT -> MKMR.plurals.activity_job_pages_progress
            },
            progress.total,
            progress.done.coerceIn(0, progress.total),
            progress.total,
        )
    }
    val detail = when (val d = job.detail) {
        is JobDetail.Item -> d.name
        is JobDetail.Chapter -> stringResource(MKMR.strings.activity_support_line, d.mangaTitle, d.chapterName)
        null -> null
    }
    // Downloads say "paused" in their title; a held search says it here.
    val paused = if (job.paused && job.kind != RunningJobKind.DOWNLOADS) {
        stringResource(MKMR.strings.activity_job_paused)
    } else {
        null
    }
    return listOfNotNull(paused, count, detail)
        .reduce { acc, part -> stringResource(MKMR.strings.activity_support_line, acc, part) }
}

private fun Context.jobActionText(action: JobAction): String = stringResource(
    when (action) {
        JobAction.PAUSE -> MR.strings.action_pause
        JobAction.RESUME -> MR.strings.action_resume
        JobAction.CANCEL -> MR.strings.action_cancel
        JobAction.VIEW -> MKMR.strings.activity_job_view
    },
)

@Composable
private fun ActivityRow(
    entry: ActivityEntry,
    day: ActivityDay,
    isUndoing: Boolean,
    onOpen: () -> Unit,
    onUndo: () -> Unit,
) {
    val context = LocalContext.current
    val title = remember(entry.title) { context.activityTitleText(entry.title) }
    val time = remember(entry.record.createdAt) { context.timeText(entry.record.createdAt) }
    val statusText = remember(entry.status) { context.statusText(entry.status) }
    // MIKO: mockup 02 — "Desde Asura Scans · 21:58 · No se puede deshacer" on one line, and
    // "Deshecho" as a label where the button was; other states keep their own line.
    val inlineStatus = entry.status is ActivityStatus.NotUndoable
    val support = remember(entry.record.origin, entry.title, entry.subject, time, statusText) {
        // Batch G (mockup 02): the title, source category or catalogue, else the screen
        val origin = context.subjectText(entry.subject) ?: context.originText(entry.record.origin, entry.title)
        val line = context.stringResource(MKMR.strings.activity_support_line, origin, time)
        if (inlineStatus && statusText != null) {
            context.stringResource(MKMR.strings.activity_support_line, line, statusText)
        } else {
            line
        }
    }
    val dayText = dayLabel(day)
    val canUndo = entry.status is ActivityStatus.Undoable
    val undoLabel = context.stringResource(MR.strings.action_undo)
    val openLabel = context.stringResource(MKMR.strings.activity_open_detail)
    val description = context.stringResource(
        MKMR.strings.activity_a11y_row,
        title,
        if (day is ActivityDay.On) dayText else dayText.lowercase(Locale.getDefault()),
        time,
        statusText ?: context.stringResource(MKMR.strings.activity_state_undoable),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick(label = openLabel) {
                    onOpen()
                    true
                }
                if (canUndo && !isUndoing) {
                    customActions = listOf(
                        CustomAccessibilityAction(undoLabel) {
                            onUndo()
                            true
                        },
                    )
                }
            }
            .clickable(onClick = onOpen)
            .padding(
                start = MaterialTheme.padding.medium,
                end = MaterialTheme.padding.small,
                top = 8.dp,
                bottom = 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val contentAlpha = if (entry.status == ActivityStatus.Undone) DIMMED_ALPHA else 1f
        Icon(
            imageVector = entry.record.kind.icon(),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.alpha(contentAlpha),
        )
        Spacer(Modifier.width(16.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .alpha(contentAlpha),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = support,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (statusText != null && !inlineStatus && entry.status != ActivityStatus.Undone) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (canUndo) {
            TextButton(
                onClick = onUndo,
                enabled = !isUndoing,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(undoLabel)
            }
        } else if (entry.status == ActivityStatus.Undone && statusText != null) {
            // Batch K (mockup 02): a neutral pill, a state rather than an action
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/** Every title of an entry with its before and after ("Reading → Action"). */
@Composable
fun ActivityDetailSheet(
    detail: ActivityDetail,
    isUndoing: Boolean,
    onDismissRequest: () -> Unit,
    onUndo: () -> Unit,
) {
    val context = LocalContext.current
    val entry = detail.entry
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(modifier = Modifier.padding(vertical = 16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = MaterialTheme.padding.medium, end = MaterialTheme.padding.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = context.activityTitleText(entry.title),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = context.stringResource(
                            MKMR.strings.activity_support_line,
                            context.subjectText(entry.subject)
                                ?: context.originText(entry.record.origin, entry.title),
                            context.timeText(entry.record.createdAt),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    context.statusText(entry.status)?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val lost = (entry.status as? ActivityStatus.Undoable)?.lost.orEmpty()
                    if (lost.isNotEmpty()) {
                        Text(
                            text = context.stringResource(MKMR.strings.activity_detail_lost, context.lostText(lost)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (entry.status is ActivityStatus.Undoable) {
                    TextButton(
                        onClick = onUndo,
                        enabled = !isUndoing,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(context.stringResource(MR.strings.action_undo))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            val lines = detail.lines
            when {
                lines != null -> LazyColumn {
                    items(items = lines, key = { it.itemId }) { line -> ActivityDetailRow(line) }
                }
                detail.loadFailed -> Text(
                    text = context.stringResource(MKMR.strings.activity_load_error),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(MaterialTheme.padding.medium),
                )
                else -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(MaterialTheme.padding.medium),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

@Composable
private fun ActivityDetailRow(line: ActivityDetailLine) {
    val context = LocalContext.current
    val beforeAfter = context.stringResource(
        MKMR.strings.activity_before_after,
        context.sideText(line.before),
        context.sideText(line.after),
    )
    // MIKO: a chapter item reads "Ch. 12: unread → read".
    val chapter = line.chapter
    val change = if (chapter != null) {
        val chapterText = if (chapter.number >= 0) {
            context.stringResource(MKMR.strings.activity_chapter_number, formatChapterNumber(chapter.number))
        } else {
            chapter.name
        }
        context.stringResource(MKMR.strings.activity_chapter_change, chapterText, beforeAfter)
    } else {
        beforeAfter
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = MaterialTheme.padding.medium, vertical = 8.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = line.title,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = change,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (line.leftAlone) {
            Text(
                text = context.stringResource(MKMR.strings.activity_detail_left_alone),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** What [ActivityDetailSheet] shows: the entry and, once loaded, its titles. */
@Immutable
data class ActivityDetail(
    val entry: ActivityEntry,
    /** Null while loading or when loading failed ([loadFailed]). */
    val lines: List<ActivityDetailLine>?,
    val loadFailed: Boolean,
)

private const val DIMMED_ALPHA = 0.6f

@Composable
private fun dayLabel(day: ActivityDay): String {
    val context = LocalContext.current
    return when (day) {
        ActivityDay.Today -> context.stringResource(MKMR.strings.activity_today)
        ActivityDay.Yesterday -> context.stringResource(MKMR.strings.activity_yesterday)
        is ActivityDay.On -> day.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    }
}

private fun ActionKind.icon(): ImageVector = when (this) {
    ActionKind.ADD_TO_LIBRARY -> Icons.Outlined.LibraryAdd
    // MIKO: the glyphs of mockup 02
    ActionKind.REMOVE_FROM_LIBRARY -> Icons.Outlined.BookmarkRemove
    ActionKind.SET_CATEGORIES -> Icons.AutoMirrored.Outlined.Label
    ActionKind.MOVE_CATEGORIES -> Icons.AutoMirrored.Outlined.DriveFileMove
    ActionKind.MIGRATE -> Icons.Outlined.SwapHoriz
    ActionKind.REVERT -> Icons.AutoMirrored.Outlined.Undo
    ActionKind.SET_READ -> Icons.Outlined.DoneAll
    ActionKind.SET_BOOKMARK -> Icons.Outlined.BookmarkAdd
    else -> Icons.Outlined.History
}

internal fun Context.activityTitleText(title: ActivityTitle): String = when (title) {
    // Batch G (mockup 02): rows say "10 títulos movidos a Acción", the snackbar keeps its short copy
    is ActivityTitle.Receipt -> activityReceiptText(title.copy) ?: receiptCopyText(title.copy)
    is ActivityTitle.Undid -> pluralStringResource(MKMR.plurals.activity_undid_n, title.count, title.count)
    is ActivityTitle.Changed -> pluralStringResource(MKMR.plurals.activity_changed_n, title.count, title.count)
    is ActivityTitle.Migrated ->
        pluralStringResource(MKMR.plurals.activity_migrated_n, title.count, title.count, title.to)
}

/** Batch G: the row wording of mockup 02 for titles; null keeps the snackbar's copy. */
private fun Context.activityReceiptText(copy: ReceiptCopy): String? = when (copy) {
    is ReceiptCopy.Added -> if (copy.label != null) {
        // MIKO: annex Request 1, a several-category add lists them ("… to Xianxia and Chinese")
        val names = categoryNamesShort(JournalCodec.decodeCategoryList(copy.label))
        pluralStringResource(MKMR.plurals.activity_titles_added_to, copy.count, copy.count, names)
    } else {
        pluralStringResource(MKMR.plurals.activity_titles_added_to_library, copy.count, copy.count)
    }
    is ReceiptCopy.Moved -> pluralStringResource(
        MKMR.plurals.activity_titles_moved_to,
        copy.count,
        copy.count,
        copy.label ?: stringResource(MKMR.strings.category_default_name),
    )
    is ReceiptCopy.Removed -> pluralStringResource(MKMR.plurals.activity_titles_removed, copy.count, copy.count)
    else -> null
}

/** Batch G: what the supporting line names before the time; null when the entry has nothing in common. */
private fun Context.subjectText(subject: ActivitySubject): String? = when (subject) {
    is ActivitySubject.Title -> subject.name
    is ActivitySubject.FromCategory -> stringResource(
        MKMR.strings.activity_origin_migration_from,
        subject.name ?: stringResource(MKMR.strings.category_default_name),
    )
    is ActivitySubject.FromSource -> stringResource(
        MKMR.strings.activity_support_catalog_of,
        Injekt.get<SourceManager>().getOrStub(subject.sourceId).name,
    )
    ActivitySubject.None -> null
}

private fun Context.timeText(millis: Long): String = DateFormat.getTimeFormat(this).format(Date(millis))

/** "From Library"; a migration names the source it left ("From Asura Scans") when it is known. */
private fun Context.originText(origin: ActionOrigin, title: ActivityTitle): String {
    val from = (title as? ActivityTitle.Migrated)?.from
    if (origin == ActionOrigin.MIGRATION && from != null) {
        return stringResource(MKMR.strings.activity_origin_migration_from, from)
    }
    return originText(origin)
}

private fun Context.originText(origin: ActionOrigin): String = stringResource(
    when (origin) {
        ActionOrigin.CATALOG -> MKMR.strings.activity_origin_catalog
        ActionOrigin.SOURCE_FEED -> MKMR.strings.activity_origin_feed
        ActionOrigin.GLOBAL_SEARCH -> MKMR.strings.activity_origin_global_search
        ActionOrigin.LIBRARY -> MKMR.strings.activity_origin_library
        ActionOrigin.DETAILS -> MKMR.strings.activity_origin_details
        ActionOrigin.UPDATES -> MKMR.strings.activity_origin_updates
        ActionOrigin.HISTORY -> MKMR.strings.activity_origin_history
        ActionOrigin.ACTIVITY -> MKMR.strings.activity_origin_activity
        ActionOrigin.MIGRATION -> MKMR.strings.activity_origin_migration
    },
)

/** Null for an entry that can still be undone: the "Undo" button says it. */
private fun Context.statusText(status: ActivityStatus): String? = when (status) {
    is ActivityStatus.Undoable -> null
    ActivityStatus.Undone -> stringResource(MKMR.strings.activity_state_undone)
    is ActivityStatus.PartlyUndone -> {
        val label = stringResource(MKMR.strings.activity_state_partly_undone)
        val reason = when {
            status.changedSince > 0 -> pluralStringResource(
                MKMR.plurals.activity_reason_changed_since,
                status.changedSince,
                status.changedSince,
            )
            status.lost.isNotEmpty() -> lostText(status.lost)
            else -> null
        }
        reason?.let { stringResource(MKMR.strings.activity_state_with_reason, label, it) } ?: label
    }
    is ActivityStatus.NotUndoable -> {
        val label = stringResource(MKMR.strings.activity_state_not_undoable)
        val reason = when (status.reason) {
            ActionEffect.RESTORE -> stringResource(MKMR.strings.activity_reason_restore)
            ActionEffect.SYNC -> stringResource(MKMR.strings.activity_reason_sync)
            else -> null
        }
        reason?.let { stringResource(MKMR.strings.activity_state_with_reason, label, it) } ?: label
    }
}

private fun Context.lostText(lost: Set<String>): String = lost.sorted().mapNotNull { effect ->
    when (effect) {
        ActionEffect.DOWNLOADS -> stringResource(MKMR.strings.activity_reason_downloads)
        ActionEffect.COVERS -> stringResource(MKMR.strings.activity_reason_covers)
        ActionEffect.TRACKER -> stringResource(MKMR.strings.activity_reason_tracker)
        else -> null
    }
}.joinToString(", ")

private fun Context.sideText(side: LibrarySide): String = when (side) {
    LibrarySide.NotInLibrary -> stringResource(MKMR.strings.activity_side_not_in_library)
    LibrarySide.Unknown -> stringResource(MKMR.strings.activity_side_unknown)
    is LibrarySide.InLibrary -> side.categories.joinToString(", ")
        .ifEmpty { stringResource(MKMR.strings.activity_side_no_category) }
    is LibrarySide.ChapterRead -> stringResource(
        if (side.read) MKMR.strings.activity_side_read else MKMR.strings.activity_side_unread,
    )
    is LibrarySide.ChapterBookmark -> stringResource(
        if (side.bookmarked) MKMR.strings.activity_side_bookmarked else MKMR.strings.activity_side_not_bookmarked,
    )
    is LibrarySide.Source -> side.name ?: stringResource(MKMR.strings.activity_side_unknown)
}
