package eu.kanade.presentation.manga.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource
import java.util.Locale
import kotlin.math.roundToInt

/**
 * MIKO — the user's own 1..5 star rating for an entry, plus the rating reported by the source when
 * it is known: either from a Kotatsu parser (`KotatsuSource.getRemoteRating`) or from the
 * `RemoteRatingProvider` of a registered source enhancement (`SourceEnhancementRegistry`), which is
 * what covers installed extensions.
 *
 * Tapping a star sets that value; tapping the star that is already selected, or long-pressing any
 * star, clears the rating.
 *
 * R4.8 (C3-46): each star is a 48 dp segment (they were 32 dp and touching, so a slightly off tap
 * changed the value), and TalkBack sees the five as one adjustable control, "My rating, 3 of 5",
 * moved with swipes up and down, with "Clear rating" as an action. The source rating moved to its
 * own line so the row still fits at large font sizes.
 */
@Composable
fun MangaRatingRow(
    localRating: Int?,
    remoteRating: Float?,
    onRatingChange: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(MKMR.strings.my_rating)
    val clearLabel = stringResource(MKMR.strings.rating_clear)
    val state = if (localRating == null) {
        stringResource(MKMR.strings.rating_none)
    } else {
        stringResource(MKMR.strings.rating_state, localRating)
    }
    val filled = ratingStars(localRating)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 4.dp, end = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    // L18: the stars below carry this label; read once, not as a second node
                    .clearAndSetSemantics {},
            )
            Row(
                // L18 (phone retest bug 3): the control was in the tree but not focusable, so
                // TalkBack and uiautomator skipped past it; focusable() sits before the clearing
                // block so its focus semantics survive it.
                modifier = Modifier.focusable().clearAndSetSemantics {
                    contentDescription = label
                    stateDescription = state
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = filled.count { it }.toFloat(),
                        range = 0f..MAX_RATING.toFloat(),
                        steps = MAX_RATING - 1,
                    )
                    setProgress { target ->
                        val value = ratingFromProgress(target)
                        if (value != localRating) onRatingChange(value)
                        true
                    }
                    if (localRating != null) {
                        customActions = listOf(
                            CustomAccessibilityAction(clearLabel) {
                                onRatingChange(null)
                                true
                            },
                        )
                    }
                },
            ) {
                for (star in 1..MAX_RATING) {
                    val selected = filled[star - 1]
                    Box(
                        modifier = Modifier
                            .size(STAR_SEGMENT)
                            .clip(CircleShape)
                            .combinedClickable(
                                onClick = { onRatingChange(ratingAfterTap(localRating, star)) },
                                onLongClick = { onRatingChange(null) },
                                onLongClickLabel = clearLabel,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (selected) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(STAR_ICON),
                        )
                    }
                }
            }
        }

        if (remoteRating != null) {
            Text(
                text = stringResource(
                    MKMR.strings.rating_remote,
                    String.format(Locale.getDefault(), "%.1f/5", remoteRating * MAX_RATING),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Tapping the star that is already the rating clears it; any other star sets that value. */
internal fun ratingAfterTap(current: Int?, star: Int): Int? = if (current == star) null else star

/**
 * Which of the five stars are filled for a stored rating: the first [rating] of them. No rating
 * (null) or 0 fills none; a value outside 1..5 (an old backup, a bad import) is clamped.
 */
internal fun ratingStars(rating: Int?): List<Boolean> {
    val filled = (rating ?: 0).coerceIn(0, MAX_RATING)
    return List(MAX_RATING) { index -> index < filled }
}

/** TalkBack's slider value back to a rating: rounded, kept in 0..5, and 0 means no rating. */
internal fun ratingFromProgress(value: Float): Int? {
    if (value.isNaN()) return null
    val rounded = value.roundToInt().coerceIn(0, MAX_RATING)
    return rounded.takeIf { it > 0 }
}

private const val MAX_RATING = 5

/** R4.8: a 48 dp segment per star with a 28 dp icon, so neighbouring stars never share a target. */
private val STAR_SEGMENT = 48.dp
private val STAR_ICON = 28.dp
