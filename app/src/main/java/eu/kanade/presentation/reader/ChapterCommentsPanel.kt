package eu.kanade.presentation.reader

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.rememberSheetSide
import eu.kanade.tachiyomi.ui.reader.ReaderCommentsSession
import eu.kanade.tachiyomi.util.system.animatorDurationScale
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.SheetSide
import tachiyomi.presentation.core.components.SheetSideWidth
import tachiyomi.presentation.core.components.sideSheetWidthDp
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.max
import kotlin.math.min

// MIKO --> side sheets (package D): chapter comments docked beside the page.
//
// Overlay, not resize: the panel is drawn by the reader's Compose overlay above the viewer, which
// keeps its full size. Shrinking the View-based viewer would re-measure every page (zoom and fit
// reset in the pager, a re-anchored strip in webtoon, the tap zones, the page-capture bounds and
// the double-page decision follow the viewer size), on every open and close. The overlay leaves
// all of that alone, and a touch outside the panel reaches the viewer because the Compose overlay
// only consumes touches that land on something that handles them.

/** The narrowest docked panel: below this, comments are hard to read. */
const val DOCKED_COMMENTS_MIN_WIDTH_DP = 320

/**
 * Width of the docked comments panel on a window [windowWidthDp] wide: the wide side sheet's
 * width, but at most half the window (the panel covers the page, so the page keeps at least half)
 * unless that is under [DOCKED_COMMENTS_MIN_WIDTH_DP]. Never wider than a side sheet, so
 * [tachiyomi.presentation.core.components.SHEET_SIDE_PAGE_PEEK_DP] of the page always shows.
 */
fun dockedCommentsWidthDp(windowWidthDp: Int): Int = min(
    sideSheetWidthDp(windowWidthDp, SheetSideWidth.Wide),
    max(windowWidthDp / 2, DOCKED_COMMENTS_MIN_WIDTH_DP),
)

/**
 * The edge comments dock on in this window: the edge sheets open from, when "Comments pinned
 * beside the page" is [enabled] and sheets open on a side; [SheetSide.BOTTOM] otherwise, which
 * means the regular modal sheet.
 */
@Composable
fun rememberDockedCommentsSide(enabled: Boolean): SheetSide {
    val side = rememberSheetSide()
    return if (enabled && side.isSide) side else SheetSide.BOTTOM
}

/**
 * The docked comments panel, for the reader's overlay (under the reader bars, so every bar button
 * stays reachable, the comments one included). Non-modal: no scrim, no dialog window; the page
 * keeps its touches and keys. The close button, back and the top bar's comments button close it.
 *
 * It follows [session]'s `docked` flag, survives page and chapter changes, and shows the comments
 * of the chapter being read ([chapterId]), so a new chapter refreshes it. When docking stops
 * applying while it is open ([side] is bottom: the window got narrow, or the setting was turned
 * off from "Unpin"), the comments move to the modal sheet ([onFallbackToSheet]), unless another
 * reader sheet is open ([dialogOpen]), in which case the panel just closes.
 *
 * @param target what the comments of the chapter being read need; null hides the panel.
 */
@Composable
fun DockedChapterCommentsHost(
    session: ReaderCommentsSession,
    side: SheetSide,
    dialogOpen: Boolean,
    chapterId: Long?,
    commentsAvailable: Boolean,
    target: () -> ChapterCommentsTarget?,
    onOpenImage: (String) -> Unit,
    onUnpin: () -> Unit,
    onFallbackToSheet: () -> Unit,
) {
    val open by session.docked.collectAsState()
    // A recreated activity measures its window after the first composition; nothing is decided
    // (and nothing falls back) until the size is known.
    val windowKnown = LocalWindowInfo.current.containerSize.width > 0
    val currentDialogOpen by rememberUpdatedState(dialogOpen)
    if (open && windowKnown && !side.isSide) {
        LaunchedEffect(Unit) {
            session.hideDocked()
            if (!currentDialogOpen) onFallbackToSheet()
        }
    }

    val resolved = if (open && commentsAvailable) {
        remember(chapterId) { target() }
    } else {
        null
    }
    // The exit slide still needs a side and something to draw once either went away.
    val last = remember { LastShown() }
    if (side.isSide) last.side = side
    if (resolved != null) last.target = resolved

    val visible = open && windowKnown && side.isSide && resolved != null
    BackHandler(enabled = visible) { session.hideDocked() }

    val context = LocalContext.current
    val reducedMotion = remember(context) { context.animatorDurationScale == 0f }
    val panelSide = last.side
    val fromLeft = panelSide == SheetSide.LEFT
    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(
                if (fromLeft) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight,
            ),
            enter = if (reducedMotion) {
                EnterTransition.None
            } else {
                slideInHorizontally(
                    animationSpec = tween(PANEL_MOTION_MS, easing = PanelEnterEasing),
                    initialOffsetX = { if (fromLeft) -it else it },
                )
            },
            exit = if (reducedMotion) {
                ExitTransition.None
            } else {
                slideOutHorizontally(
                    animationSpec = tween(PANEL_MOTION_MS, easing = PanelExitEasing),
                    targetOffsetX = { if (fromLeft) -it else it },
                )
            },
        ) {
            val shown = last.target ?: return@AnimatedVisibility
            DockedChapterCommentsPanel(
                side = panelSide,
                session = session,
                target = shown,
                onOpenImage = onOpenImage,
                onClose = session::hideDocked,
                onUnpin = onUnpin,
            )
        }
    }
}

/** Plain holder (not state): written during composition only to keep the exit slide drawable. */
private class LastShown {
    var side: SheetSide = SheetSide.RIGHT
    var target: ChapterCommentsTarget? = null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DockedChapterCommentsPanel(
    side: SheetSide,
    session: ReaderCommentsSession,
    target: ChapterCommentsTarget,
    onOpenImage: (String) -> Unit,
    onClose: () -> Unit,
    onUnpin: () -> Unit,
) {
    val windowWidthPx = LocalWindowInfo.current.containerSize.width
    val windowWidthDp = with(LocalDensity.current) { windowWidthPx.toDp() }.value.toInt()
    val fromLeft = side == SheetSide.LEFT
    // Physical edges (the setting is about the hand), so the shape and insets never flip in RTL:
    // rounded on the inner side only, flush with the edge it docks to.
    val shape = if (fromLeft) {
        AbsoluteRoundedCornerShape(topRight = PANEL_CORNER, bottomRight = PANEL_CORNER)
    } else {
        AbsoluteRoundedCornerShape(topLeft = PANEL_CORNER, bottomLeft = PANEL_CORNER)
    }
    // "Ignoring visibility": the bars come and go with the reader menu; the panel's content must
    // not jump each time they do.
    val insets = WindowInsets.systemBarsIgnoringVisibility
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Vertical + if (fromLeft) WindowInsetsSides.Left else WindowInsetsSides.Right)
    val paneTitle = stringResource(MKMR.strings.comments_docked_pane_title)

    Surface(
        modifier = Modifier
            .fillMaxHeight()
            .width(dockedCommentsWidthDp(windowWidthDp).dp)
            .semantics { this.paneTitle = paneTitle },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = PANEL_SHADOW,
    ) {
        // The reader's overlay theme maps bodyLarge to bodySmall; comments need the real one.
        ReaderSheetTypography {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(insets),
            ) {
                ChapterCommentsHeader(
                    chapterName = target.chapter.name,
                    hasActions = true,
                ) {
                    IconButton(onClick = onUnpin) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = stringResource(MKMR.strings.comments_undock),
                        )
                    }
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(MKMR.strings.comments_docked_close),
                        )
                    }
                }
                ChapterCommentsBody(
                    session = session,
                    target = target,
                    onOpenImage = onOpenImage,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private val PANEL_CORNER = 28.dp
private val PANEL_SHADOW = 3.dp

/** The `sheet` motion token, with the decelerate / accelerate curves of the side sheets. */
private const val PANEL_MOTION_MS = 350
private val PanelEnterEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val PanelExitEasing = CubicBezierEasing(0.3f, 0f, 1f, 1f)
// MIKO <--
