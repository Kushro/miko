package tachiyomi.presentation.core.components

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA

// MIKO --> selectable cards: the single-choice option of Material 3 Expressive that replaces the
// round radio button (ChoiceStyle.CARDS). See docs/features/settings/en.md ("Selectable cards").

/**
 * Metrics and motion of a [SelectableCard], as plain values so they can be unit-tested.
 * Durations are the `fast` (100 ms) and `standard` (200 ms) tokens of DESIGN-target.md § Motion.
 */
object SelectableCardTokens {
    val MinHeight = 48.dp
    val UnselectedCorner = 12.dp

    /** The selected card morphs to rounder corners: shape, fill, border and check all change. */
    val SelectedCorner = 20.dp
    val UnselectedBorder = 1.dp
    val SelectedBorder = 2.dp
    val BadgeSize = 20.dp
    val BadgeIconSize = 14.dp
    val Spacing = 8.dp
    val ContentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)

    /** Narrower inset of the grid tiles (`iconOnTop`), which can be 128 dp wide. */
    val TileContentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)

    const val FAST_MS = 100
    const val STANDARD_MS = 200

    /** Standard curve for state changes (DESIGN-target § Motion). */
    val StandardEasing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Emphasized decelerate, for the check badge appearing. */
    val EnterEasing: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /** Exit curve, for the check badge leaving. */
    val ExitEasing: Easing = CubicBezierEasing(0.3f, 0f, 1f, 1f)

    fun corner(selected: Boolean): Dp = if (selected) SelectedCorner else UnselectedCorner

    fun border(selected: Boolean): Dp = if (selected) SelectedBorder else UnselectedBorder

    /** Fill, border and shape duration; 0 ("cut") with system animations removed. */
    fun stateDurationMs(reducedMotion: Boolean): Int = if (reducedMotion) 0 else STANDARD_MS

    /** Check badge duration; 0 ("cut") with system animations removed. */
    fun badgeDurationMs(reducedMotion: Boolean): Int = if (reducedMotion) 0 else FAST_MS
}

/** "Remove animations" (animator duration scale 0): every card change is a cut. */
@Composable
fun rememberSelectableCardReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

private fun <T> stateSpec(durationMs: Int, easing: Easing): AnimationSpec<T> =
    if (durationMs == 0) snap() else tween(durationMillis = durationMs, easing = easing)

/**
 * A column of [SelectableCard]s announced as one radio group (`selectableGroup`), 8 dp apart.
 * Lazy lists apply `Modifier.selectableGroup()` to the list instead.
 */
@Composable
fun SelectableCardGroup(
    modifier: Modifier = Modifier,
    spacing: Dp = SelectableCardTokens.Spacing,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/**
 * One option of a single-choice list: icon, title, optional subtitle and an optional [preview]
 * of what the option looks like, drawn inside the card. Unselected it is an outlined card
 * (`surfaceContainerLow`, 1 dp `outlineVariant`); selected it fills with `secondaryContainer`,
 * gets a 2 dp `primary` border, rounder corners and a check badge, so colour is never the only
 * cue. The whole card is one TalkBack stop with `Role.RadioButton` and its selected state; the
 * preview is hidden from TalkBack (the title and subtitle describe it). At least 48 dp tall; the
 * texts wrap instead of truncating at large font scales.
 *
 * @param disabledReason shown under the subtitle while [enabled] is false.
 * @param iconOnTop draws the icon above the title, for narrow cards in a grid.
 */
@Composable
fun SelectableCard(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
    disabledReason: String? = null,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    iconOnTop: Boolean = false,
    preview: (@Composable () -> Unit)? = null,
) {
    SelectableCardContainer(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        contentPadding = if (iconOnTop) {
            SelectableCardTokens.TileContentPadding
        } else {
            SelectableCardTokens.ContentPadding
        },
    ) {
        val hasLeading = leading != null || icon != null
        if (iconOnTop) {
            // Grid tiles (reading mode, rotation): the icon above, so the name gets the width.
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (hasLeading) SelectableCardLeading(leading = leading, icon = icon)
                SelectableCardTexts(title, subtitle, selected, enabled, disabledReason)
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (hasLeading) SelectableCardLeading(leading = leading, icon = icon)
                Column(modifier = Modifier.weight(1f)) {
                    SelectableCardTexts(title, subtitle, selected, enabled, disabledReason)
                }
            }
        }
        if (preview != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    // The title and subtitle are what TalkBack reads; the sketch adds no stop.
                    .clearAndSetSemantics {},
            ) {
                preview()
            }
        }
    }
}

@Composable
private fun SelectableCardLeading(leading: (@Composable () -> Unit)?, icon: ImageVector?) {
    when {
        leading != null -> leading()
        icon != null -> Icon(imageVector = icon, contentDescription = null)
    }
}

@Composable
private fun SelectableCardTexts(
    title: String,
    subtitle: String?,
    selected: Boolean,
    enabled: Boolean,
    disabledReason: String?,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = if (selected) FontWeight.Medium else null,
    )
    if (!subtitle.isNullOrBlank()) {
        SelectableCardSupportingText(text = subtitle, selected = selected)
    }
    if (!enabled && !disabledReason.isNullOrBlank()) {
        SelectableCardSupportingText(text = disabledReason, selected = selected)
    }
}

@Composable
private fun SelectableCardSupportingText(text: String, selected: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
}

/**
 * The card itself with a free [content] column, for options that draw their own label (a
 * composable option, a flag and a name). Same look, motion and semantics as [SelectableCard].
 *
 * @param stateDescription replaces the spoken "selected / not selected" when the option needs a
 * more specific state.
 */
@Composable
fun SelectableCardContainer(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    stateDescription: String? = null,
    contentPadding: PaddingValues = SelectableCardTokens.ContentPadding,
    content: @Composable ColumnScope.() -> Unit,
) {
    val reducedMotion = rememberSelectableCardReducedMotion()
    val stateMs = SelectableCardTokens.stateDurationMs(reducedMotion)
    val colors = MaterialTheme.colorScheme

    val container by animateColorAsState(
        targetValue = if (selected) colors.secondaryContainer else colors.surfaceContainerLow,
        animationSpec = stateSpec(stateMs, SelectableCardTokens.StandardEasing),
        label = "selectableCardContainer",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.outlineVariant,
        animationSpec = stateSpec(stateMs, SelectableCardTokens.StandardEasing),
        label = "selectableCardBorder",
    )
    val borderWidth by animateDpAsState(
        targetValue = SelectableCardTokens.border(selected),
        animationSpec = stateSpec(stateMs, SelectableCardTokens.StandardEasing),
        label = "selectableCardBorderWidth",
    )
    val corner by animateDpAsState(
        targetValue = SelectableCardTokens.corner(selected),
        animationSpec = stateSpec(stateMs, SelectableCardTokens.StandardEasing),
        label = "selectableCardCorner",
    )
    val shape = RoundedCornerShape(corner)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = SelectableCardTokens.MinHeight)
            .clip(shape)
            .background(container)
            .border(borderWidth, borderColor, shape)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .then(
                if (stateDescription != null) {
                    Modifier.semantics { this.stateDescription = stateDescription }
                } else {
                    Modifier
                },
            )
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .padding(contentPadding),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(SelectableCardTokens.Spacing),
    ) {
        CompositionLocalProvider(
            LocalContentColor provides if (selected) colors.onSecondaryContainer else colors.onSurface,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = SelectableCardTokens.MinHeight - 24.dp),
                verticalArrangement = Arrangement.Center,
                content = content,
            )
        }
        SelectableCardCheck(selected = selected, reducedMotion = reducedMotion)
    }
}

/** The check badge: grows and fades in on selection (100 ms), cut with animations removed. */
@Composable
private fun SelectableCardCheck(selected: Boolean, reducedMotion: Boolean) {
    val badgeMs = SelectableCardTokens.badgeDurationMs(reducedMotion)
    val progress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = stateSpec(
            badgeMs,
            if (selected) SelectableCardTokens.EnterEasing else SelectableCardTokens.ExitEasing,
        ),
        label = "selectableCardCheck",
    )
    Box(
        modifier = Modifier
            .size(SelectableCardTokens.BadgeSize)
            .graphicsLayer {
                alpha = progress
                scaleX = 0.6f + 0.4f * progress
                scaleY = 0.6f + 0.4f * progress
            }
            .background(
                color = if (progress > 0f) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(SelectableCardTokens.BadgeIconSize),
        )
    }
}
// MIKO <--
