package eu.kanade.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallMerge
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileDownloadOff
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.Recommend
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SwapCalls
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import eu.kanade.domain.selection.SelectionActionId
import eu.kanade.domain.selection.SelectionContext
import eu.kanade.domain.selection.SelectionSurface
import eu.kanade.domain.selection.primaryActionCount
import eu.kanade.domain.selection.selectionActionIds
import eu.kanade.presentation.manga.DownloadAction
import eu.kanade.tachiyomi.R
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.i18n.stringResource

/*
 * MIKO — R1.5: the [SelectionActionBar] of the library, chapter list, Updates and History, with
 * the action table of proposal 2.3.4. Each takes the same callbacks as the inherited bar it
 * replaces (`LibraryBottomActionMenu`, `MangaBottomActionMenu`), so a call site swaps one name
 * inside a `// MIKO` island. A null callback means "does not apply to this selection": primaries
 * stay visible but disabled, entries under "More" are left out.
 *
 * Merge note: an action upstream adds to `MangaBottomActionMenu.kt` or `LibraryBottomActionMenu`
 * does not appear here by itself; see docs/features/library ("Merge checklist").
 */

/** Library: Move · Categories · Read · Download, then everything else under "More". */
@Composable
fun LibrarySelectionActionBar(
    visible: Boolean,
    selectedCount: Int,
    onMoveClicked: () -> Unit,
    onChangeCategoryClicked: () -> Unit,
    onMarkAsReadClicked: () -> Unit,
    onMarkAsUnreadClicked: () -> Unit,
    onDownloadClicked: ((DownloadAction) -> Unit)?,
    onDeleteClicked: () -> Unit,
    onRemoveAndDeleteDownloadsClicked: (() -> Unit)?,
    onMigrateClicked: () -> Unit,
    onMergeClicked: () -> Unit,
    onSelectionUpdateClicked: () -> Unit,
    onClickCleanTitles: (() -> Unit)?,
    onClickCollectRecommendations: (() -> Unit)?,
    onClickAddToMangaDex: (() -> Unit)?,
    onClickResetInfo: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val context = SelectionContext(
        canDownload = onDownloadClicked != null,
        canDeleteDownloads = onRemoveAndDeleteDownloadsClicked != null,
        canCleanTitles = onClickCleanTitles != null,
        canCollectRecommendations = onClickCollectRecommendations != null,
        canAddToMangaDex = onClickAddToMangaDex != null,
        canResetInfo = onClickResetInfo != null,
    )
    val actions = selectionActionIds(SelectionSurface.LIBRARY, context).mapNotNull { id ->
        when (id) {
            SelectionActionId.MOVE ->
                action(
                    id,
                    stringResource(MKMR.strings.selection_move),
                    Icons.AutoMirrored.Outlined.DriveFileMove,
                    onMoveClicked,
                )
            SelectionActionId.SET_CATEGORIES -> action(
                id,
                stringResource(MKMR.strings.selection_set_categories),
                Icons.AutoMirrored.Outlined.Label,
                onChangeCategoryClicked,
            )
            SelectionActionId.MARK_READ ->
                action(
                    id,
                    stringResource(MKMR.strings.selection_mark_read),
                    Icons.Outlined.DoneAll,
                    onMarkAsReadClicked,
                )
            SelectionActionId.DOWNLOAD -> onDownloadClicked?.let { download ->
                SelectionAction(
                    id = id,
                    label = stringResource(MKMR.strings.selection_download),
                    icon = Icons.Outlined.Download,
                    onClick = {},
                    menu = { expanded, onDismissRequest ->
                        DownloadDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = onDismissRequest,
                            onDownloadClicked = download,
                        )
                    },
                )
            }
            SelectionActionId.MARK_UNREAD ->
                action(
                    id,
                    stringResource(MKMR.strings.selection_mark_unread),
                    Icons.Outlined.RemoveDone,
                    onMarkAsUnreadClicked,
                )
            SelectionActionId.UPDATE ->
                action(id, stringResource(KMR.strings.action_update), Icons.Outlined.Refresh, onSelectionUpdateClicked)
            SelectionActionId.MIGRATE ->
                action(id, stringResource(MR.strings.migrate), Icons.Outlined.SwapCalls, onMigrateClicked)
            SelectionActionId.MERGE ->
                action(id, stringResource(SYMR.strings.merge), Icons.AutoMirrored.Outlined.CallMerge, onMergeClicked)
            SelectionActionId.DELETE_FROM_LIBRARY ->
                action(
                    id,
                    stringResource(MKMR.strings.selection_remove_from_library),
                    Icons.Outlined.Delete,
                    onDeleteClicked,
                )
            SelectionActionId.REMOVE_AND_DELETE_DOWNLOADS -> onRemoveAndDeleteDownloadsClicked?.let {
                action(
                    id,
                    stringResource(MKMR.strings.selection_remove_and_delete_downloads),
                    Icons.Outlined.DeleteSweep,
                    it,
                )
            }
            SelectionActionId.CLEAN_TITLES -> onClickCleanTitles?.let {
                action(id, stringResource(SYMR.strings.action_clean_titles), Icons.Outlined.CleaningServices, it)
            }
            SelectionActionId.COLLECT_RECOMMENDATIONS -> onClickCollectRecommendations?.let {
                action(id, stringResource(SYMR.strings.rec_search_short), Icons.Outlined.Recommend, it)
            }
            SelectionActionId.ADD_TO_MANGADEX -> onClickAddToMangaDex?.let {
                action(
                    id,
                    stringResource(SYMR.strings.mangadex_add_to_follows),
                    Icons.AutoMirrored.Outlined.PlaylistAdd,
                    it,
                )
            }
            SelectionActionId.RESET_INFO -> onClickResetInfo?.let {
                action(id, stringResource(SYMR.strings.reset_info), Icons.Outlined.RestartAlt, it)
            }
            else -> null
        }
    }
    SelectionActionBar(
        modifier = modifier,
        visible = visible,
        selectedCount = selectedCount,
        actions = actions,
        preferredVisible = primaryActionCount(SelectionSurface.LIBRARY),
    )
}

/**
 * Chapters (details screen) and Updates: Read · Download · Bookmark, then Unread, Mark previous as
 * read (one chapter), Bookmark kind (chapters) and Delete download under "More".
 */
@Composable
fun ChapterSelectionActionBar(
    visible: Boolean,
    selectedCount: Int,
    surface: SelectionSurface,
    modifier: Modifier = Modifier,
    onBookmarkClicked: (() -> Unit)? = null,
    onRemoveBookmarkClicked: (() -> Unit)? = null,
    onMarkAsReadClicked: (() -> Unit)? = null,
    onMarkAsUnreadClicked: (() -> Unit)? = null,
    onMarkPreviousAsReadClicked: (() -> Unit)? = null,
    onDownloadClicked: (() -> Unit)? = null,
    onDeleteClicked: (() -> Unit)? = null,
    onChangeBookmarkTypeClicked: (() -> Unit)? = null,
) {
    val context = SelectionContext(
        singleItem = onMarkPreviousAsReadClicked != null,
        hasDownloaded = onDeleteClicked != null,
    )
    val actions = selectionActionIds(surface, context).mapNotNull { id ->
        when (id) {
            SelectionActionId.MARK_READ ->
                optional(
                    id,
                    stringResource(MKMR.strings.selection_mark_read),
                    Icons.Outlined.DoneAll,
                    onMarkAsReadClicked,
                )
            SelectionActionId.DOWNLOAD ->
                optional(
                    id,
                    stringResource(MKMR.strings.selection_download),
                    Icons.Outlined.Download,
                    onDownloadClicked,
                )
            // One slot that bookmarks, or unbookmarks when everything selected already is.
            SelectionActionId.BOOKMARK -> if (onBookmarkClicked == null && onRemoveBookmarkClicked != null) {
                action(
                    id,
                    stringResource(MKMR.strings.selection_remove_bookmark),
                    Icons.Outlined.BookmarkRemove,
                    onRemoveBookmarkClicked,
                )
            } else {
                optional(
                    id,
                    stringResource(MKMR.strings.selection_bookmark),
                    Icons.Outlined.BookmarkAdd,
                    onBookmarkClicked,
                )
            }
            SelectionActionId.MARK_UNREAD -> onMarkAsUnreadClicked?.let {
                action(id, stringResource(MKMR.strings.selection_mark_unread), Icons.Outlined.RemoveDone, it)
            }
            SelectionActionId.MARK_PREVIOUS_READ -> onMarkPreviousAsReadClicked?.let {
                action(
                    id,
                    stringResource(MR.strings.action_mark_previous_as_read),
                    ImageVector.vectorResource(R.drawable.ic_done_prev_24dp),
                    it,
                )
            }
            SelectionActionId.BOOKMARK_TYPE -> onChangeBookmarkTypeClicked?.let {
                action(id, stringResource(MKMR.strings.chapter_bookmark_type_change), Icons.Outlined.Bookmarks, it)
            }
            SelectionActionId.DELETE_DOWNLOAD -> onDeleteClicked?.let {
                action(id, stringResource(MKMR.strings.selection_delete_download), Icons.Outlined.FileDownloadOff, it)
            }
            else -> null
        }
    }
    SelectionActionBar(
        modifier = modifier,
        visible = visible,
        selectedCount = selectedCount,
        actions = actions,
        preferredVisible = primaryActionCount(surface),
    )
}

/** History: Remove from history, and "Add to library" under "More". */
@Composable
fun HistorySelectionActionBar(
    visible: Boolean,
    selectedCount: Int,
    onRemoveFromHistoryClicked: () -> Unit,
    onAddToLibraryClicked: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val actions = selectionActionIds(SelectionSurface.HISTORY).mapNotNull { id ->
        when (id) {
            SelectionActionId.REMOVE_FROM_HISTORY -> action(
                id,
                stringResource(MKMR.strings.selection_remove_from_history),
                Icons.Outlined.DeleteSweep,
                onRemoveFromHistoryClicked,
            )
            SelectionActionId.ADD_TO_LIBRARY -> onAddToLibraryClicked?.let {
                action(id, stringResource(MKMR.strings.selection_add_to_library), Icons.Outlined.LibraryAdd, it)
            }
            else -> null
        }
    }
    SelectionActionBar(
        modifier = modifier,
        visible = visible,
        selectedCount = selectedCount,
        actions = actions,
        preferredVisible = primaryActionCount(SelectionSurface.HISTORY),
    )
}

private fun action(id: SelectionActionId, label: String, icon: ImageVector, onClick: () -> Unit) =
    SelectionAction(id = id, label = label, icon = icon, onClick = onClick)

/** A primary that stays in place: disabled when it does not apply to the selection. */
private fun optional(id: SelectionActionId, label: String, icon: ImageVector, onClick: (() -> Unit)?) =
    SelectionAction(id = id, label = label, icon = icon, onClick = onClick ?: {}, enabled = onClick != null)
