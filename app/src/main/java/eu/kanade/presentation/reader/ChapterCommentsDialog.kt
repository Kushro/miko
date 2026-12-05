package eu.kanade.presentation.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.source.enhancement.CommentsSort
import eu.kanade.domain.source.enhancement.SourceCommentsProvider
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.manga.comments.SourceCommentsContent
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.manga.comments.SourceCommentsLoader
import eu.kanade.tachiyomi.ui.reader.ReaderCommentsSession
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.LocalSheetSide
import tachiyomi.presentation.core.components.SheetSideHeight
import tachiyomi.presentation.core.components.SheetSideWidth
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/** MIKO — everything the comments of the chapter being read need. */
data class ChapterCommentsTarget(
    val chapterId: Long,
    val manga: SManga,
    val chapter: SChapter,
    val provider: SourceCommentsProvider,
)

/**
 * MIKO — the reader's comment sheet: the same list the dedicated screen shows, scoped to the chapter
 * being read.
 *
 * Side sheets: on a side it is a wide sheet from the top edge to the bottom one (the 300–640 dp
 * height only applies at the bottom), and it offers to pin the comments beside the page
 * ([onPinBesidePage], see [DockedChapterCommentsHost]). The loader and the list position live in
 * [session] (`ReaderViewModel`), so closing and reopening, a rotation or a placement change come
 * back to the same comment; a new chapter starts clean.
 */
@Composable
fun ChapterCommentsDialog(
    onDismissRequest: () -> Unit,
    session: ReaderCommentsSession,
    target: ChapterCommentsTarget,
    onOpenImage: (String) -> Unit,
    onPinBesidePage: () -> Unit,
) {
    AdaptiveSheet(
        onDismissRequest = onDismissRequest,
        sideWidth = SheetSideWidth.Wide,
        sideHeight = SheetSideHeight.Fill,
    ) {
        // The reader's overlay theme maps bodyLarge to bodySmall; the comment body uses bodyLarge
        // on a wide sheet (CommentsTextScale), so the standard one comes back first.
        ReaderSheetTypography {
            val onSide = LocalSheetSide.current.isSide
            Column(
                modifier = if (onSide) {
                    Modifier.fillMaxHeight()
                } else {
                    Modifier.heightIn(min = SHEET_MIN_HEIGHT, max = SHEET_MAX_HEIGHT)
                },
            ) {
                ChapterCommentsHeader(
                    chapterName = target.chapter.name,
                    hasActions = onSide,
                ) {
                    IconButton(onClick = onPinBesidePage) {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = stringResource(MKMR.strings.comments_dock_beside_page),
                        )
                    }
                }
                ChapterCommentsBody(
                    session = session,
                    target = target,
                    onOpenImage = onOpenImage,
                )
            }
        }
    }
}

/**
 * Title and chapter name. Without actions ([hasActions] false) it is exactly the bottom sheet's
 * header; with them, [actions] (48 dp buttons) sit at its end.
 */
@Composable
internal fun ChapterCommentsHeader(
    chapterName: String,
    hasActions: Boolean,
    actions: @Composable RowScope.() -> Unit,
) {
    if (!hasActions) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = MaterialTheme.padding.medium,
                    end = MaterialTheme.padding.medium,
                    top = MaterialTheme.padding.medium,
                ),
        ) {
            ChapterCommentsTitles(chapterName)
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = MaterialTheme.padding.medium,
                    end = MaterialTheme.padding.extraSmall,
                    top = MaterialTheme.padding.small,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                ChapterCommentsTitles(chapterName)
            }
            actions()
        }
    }
}

@Composable
private fun ChapterCommentsTitles(chapterName: String) {
    Text(
        text = stringResource(MKMR.strings.comments_chapter),
        style = MaterialTheme.typography.titleMedium,
    )
    Text(
        text = chapterName,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The list of [target]'s comments, fed by [session]; shared by the sheet and the docked panel. */
@Composable
internal fun ChapterCommentsBody(
    session: ReaderCommentsSession,
    target: ChapterCommentsTarget,
    onOpenImage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Idempotent: the same loader for the same chapter, a fresh one for another chapter.
    val loader = session.loaderFor(
        chapterId = target.chapterId,
        provider = target.provider,
        manga = target.manga,
        chapter = target.chapter,
    )
    LaunchedEffect(loader) { session.start(loader) }
    val state by loader.state.collectAsState()
    val listState = rememberCommentsListState(session, loader, state.sort)

    SourceCommentsContent(
        state = state,
        contentPadding = PaddingValues(bottom = MaterialTheme.padding.medium),
        onSortChange = loader::setSort,
        onLoadMore = loader::loadMore,
        onToggleReplies = loader::toggleReplies,
        onRetry = loader::retry,
        onOpenImage = onOpenImage,
        modifier = modifier,
        listState = listState,
    )
}

/**
 * A list state that starts where [session] left the list of [loader] in [sort], and keeps that
 * position up to date while it scrolls. Another sort starts at the top, as it did before.
 */
@Composable
private fun rememberCommentsListState(
    session: ReaderCommentsSession,
    loader: SourceCommentsLoader,
    sort: CommentsSort,
): LazyListState {
    val listState = remember(loader, sort) {
        val position = session.listPosition(loader, sort)
        LazyListState(
            firstVisibleItemIndex = position.index,
            firstVisibleItemScrollOffset = position.offset,
        )
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) -> session.saveListPosition(loader, sort, index, offset) }
    }
    return listState
}

private val SHEET_MIN_HEIGHT = 300.dp
private val SHEET_MAX_HEIGHT = 640.dp
