package eu.kanade.presentation.manga.comments

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.text.TextStyle

// MIKO --> side sheets (package D): comments read one type step larger on a wide column.

/** Type size of a comment list; see [commentsTextScale]. */
enum class CommentsTextScale {
    /** Phones and the bottom sheet: the sizes comments always had. */
    Standard,

    /** A column of [COMMENTS_LARGE_TEXT_MIN_WIDTH_DP] or more: body, author and meta one step up. */
    Large,
}

/** From this content width on (a wide side sheet on a tablet), comments use [CommentsTextScale.Large]. */
const val COMMENTS_LARGE_TEXT_MIN_WIDTH_DP = 480

/**
 * The type size of a comment list [contentWidthDp] wide. Decided by the width the text gets, not
 * by where the sheet opened, so a phone is never affected and the dedicated screen follows the
 * same rule on a tablet.
 */
fun commentsTextScale(contentWidthDp: Int): CommentsTextScale =
    if (contentWidthDp >= COMMENTS_LARGE_TEXT_MIN_WIDTH_DP) CommentsTextScale.Large else CommentsTextScale.Standard

/** The three text roles of a comment, resolved for one [CommentsTextScale]. */
@Immutable
data class CommentsTextStyles(
    /** The comment itself. */
    val body: TextStyle,
    /** The author's name. */
    val author: TextStyle,
    /** Date, "edited", likes and the small pills. */
    val meta: TextStyle,
)

/**
 * The styles of [scale] in [typography]: Standard is bodyMedium / labelLarge / labelSmall (14 sp
 * body), Large is bodyLarge / titleSmall / labelMedium (16 sp body).
 *
 * Inside the reader the caller must restore `bodyLarge` first (`ReaderSheetTypography`): the
 * reader's overlay theme maps it to `bodySmall`, which would make the "larger" body smaller.
 */
fun commentsTextStyles(scale: CommentsTextScale, typography: Typography): CommentsTextStyles = when (scale) {
    CommentsTextScale.Standard -> CommentsTextStyles(
        body = typography.bodyMedium,
        author = typography.labelLarge,
        meta = typography.labelSmall,
    )
    CommentsTextScale.Large -> CommentsTextStyles(
        body = typography.bodyLarge,
        author = typography.titleSmall,
        meta = typography.labelMedium,
    )
}

/** The scale of the enclosing comment list, provided by `SourceCommentsContent` from its width. */
val LocalCommentsTextScale = compositionLocalOf { CommentsTextScale.Standard }

/** [commentsTextStyles] for the enclosing comment list and the current theme. */
@Composable
@ReadOnlyComposable
fun commentsTextStyles(): CommentsTextStyles =
    commentsTextStyles(LocalCommentsTextScale.current, MaterialTheme.typography)
// MIKO <--
