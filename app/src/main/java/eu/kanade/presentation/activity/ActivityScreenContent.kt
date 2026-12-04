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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.journal.receiptCopyText
import eu.kanade.presentation.util.formatChapterNumber
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.journal.model.ActionEffect
import tachiyomi.domain.journal.model.ActionKind
import tachiyomi.domain.journal.model.ActionOrigin
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.ListGroupHeader
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.components.readableContentWidth
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen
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
            groups.isEmpty() -> ActivityEmpty(Modifier.padding(contentPadding))
            else -> ActivityList(
                groups = groups,
                undoing = undoing,
                contentPadding = contentPadding,
                onUndo = onUndo,
                onOpenEntry = onOpenEntry,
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
        Text(
            text = stringResource(MKMR.strings.activity_empty_title),
            style = MaterialTheme.typography.titleMedium,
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
    undoing: ImmutableSet<Long>,
    contentPadding: PaddingValues,
    onUndo: (ActivityEntry) -> Unit,
    onOpenEntry: (ActivityEntry) -> Unit,
) {
    LazyColumn(
        // L18: rows stop at a readable width on a landscape tablet instead of 1280 dp
        modifier = Modifier.readableContentWidth(),
        contentPadding = contentPadding,
    ) {
        item(key = "recent", contentType = "section") {
            Text(
                text = stringResource(MKMR.strings.activity_section_recent),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(horizontal = MaterialTheme.padding.medium, vertical = 12.dp)
                    .semantics { heading() },
            )
        }
        groups.forEach { group ->
            item(key = "day-${group.day}", contentType = "day") {
                ListGroupHeader(
                    text = dayLabel(group.day),
                    modifier = Modifier.semantics { heading() },
                )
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
    }
}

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
    val support = remember(entry.record.origin, time) {
        val origin = context.originText(entry.record.origin)
        context.stringResource(MKMR.strings.activity_support_line, origin, time)
    }
    val statusText = remember(entry.status) { context.statusText(entry.status) }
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (statusText != null) {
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
                            context.originText(entry.record.origin),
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
    ActionKind.REMOVE_FROM_LIBRARY -> Icons.Outlined.Delete
    ActionKind.SET_CATEGORIES, ActionKind.MOVE_CATEGORIES -> Icons.AutoMirrored.Outlined.Label
    ActionKind.REVERT -> Icons.AutoMirrored.Outlined.Undo
    ActionKind.SET_READ -> Icons.Outlined.DoneAll
    ActionKind.SET_BOOKMARK -> Icons.Outlined.BookmarkAdd
    else -> Icons.Outlined.History
}

internal fun Context.activityTitleText(title: ActivityTitle): String = when (title) {
    is ActivityTitle.Receipt -> receiptCopyText(title.copy)
    is ActivityTitle.Undid -> pluralStringResource(MKMR.plurals.activity_undid_n, title.count, title.count)
    is ActivityTitle.Changed -> pluralStringResource(MKMR.plurals.activity_changed_n, title.count, title.count)
}

private fun Context.timeText(millis: Long): String = DateFormat.getTimeFormat(this).format(Date(millis))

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
}
