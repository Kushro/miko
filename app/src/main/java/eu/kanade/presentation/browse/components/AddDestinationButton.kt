package eu.kanade.presentation.browse.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import eu.kanade.domain.selection.AddButtonStyle
import eu.kanade.domain.selection.MAX_COLOR_DOTS
import eu.kanade.domain.selection.MAX_TELEPROMPTER_MARKS
import eu.kanade.domain.selection.TELEPROMPTER_STEP_MS
import eu.kanade.domain.selection.categoryColorIndex
import eu.kanade.domain.selection.extraCountLabel
import eu.kanade.domain.selection.isTeleprompterDone
import eu.kanade.domain.selection.stackedInitials
import eu.kanade.domain.selection.teleprompterIndex
import eu.kanade.domain.selection.teleprompterMark
import eu.kanade.tachiyomi.util.system.animatorDurationScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/*
 * MIKO — annex Request 1: the catalog's "Add" button in the six annex styles (1a-1f) plus the
 * "Classic" look for the settings preview. Shared by every style:
 * - tap adds the new titles of the selection to the destination ([AddButtonModel.names]); with
 *   no destination the label is "Add to…" and the tap opens the first-use sheet;
 * - holding 500 ms (shrink 5 %, then a spring with 28 dp corners and a halo, then a haptic tick)
 *   opens the destination sheet; TalkBack gets the custom action "Change destination" instead;
 * - the spoken label is never abbreviated ("Add 12 titles to Xianxia, Chinese and Murim");
 * - with "Remove animations" nothing moves (1b falls back to 1a, 1f stays stacked).
 */

/** What the button shows. [names] and [ids] are the destination in recency order; empty is "Add to…". */
@Immutable
data class AddButtonModel(
    val style: AddButtonStyle,
    val names: List<String>,
    val ids: List<Long>,
    /** Titles of the selection that are not in the library yet: what a tap adds. */
    val freshCount: Int,
    /** The destination sheet is open: 1e turns its chevron. */
    val sheetOpen: Boolean = false,
    /** Changes whenever the selection changes; 1b stops rotating on it (a tap on a cover). */
    val selectionKey: Int = 0,
) {
    val asks: Boolean get() = names.isEmpty()
}

/**
 * @param addEnabled whether a tap can add (some title is new and nothing is running).
 * @param changeEnabled whether the destination can be changed (the long-press, the chevron).
 * @param interactive false for the settings preview: no input and no semantics of its own.
 */
@Composable
fun AddDestinationButton(
    model: AddButtonModel,
    addEnabled: Boolean,
    changeEnabled: Boolean,
    showIcon: Boolean,
    onAdd: () -> Unit,
    onChangeDestination: () -> Unit,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
) {
    val reducedMotion = rememberReducedMotion()
    val context = LocalContext.current
    val visibleLabel = if (model.asks) {
        stringResource(MKMR.strings.add_button_ask)
    } else {
        stringResource(MKMR.strings.selection_add_to, model.names.first())
    }
    val spokenLabel = when {
        model.asks -> stringResource(MKMR.strings.add_button_a11y_ask)
        model.freshCount > 0 -> pluralStringResource(
            MKMR.plurals.add_button_a11y_add_n_to,
            model.freshCount,
            model.freshCount,
            context.categoryNamesFull(model.names),
        )
        else -> stringResource(MKMR.strings.selection_add_to, context.categoryNamesFull(model.names))
    }
    val changeLabel = stringResource(MKMR.strings.add_button_change_destination)

    val interactionSource = remember { MutableInteractionSource() }
    val longPressed = rememberLongPress(
        interactionSource = interactionSource,
        enabled = interactive && changeEnabled,
        onLongPress = onChangeDestination,
    )
    val onClick: () -> Unit = {
        if (longPressed[0]) {
            // The release of a long-press is not a tap.
            longPressed[0] = false
        } else if (interactive && addEnabled) {
            onAdd()
        }
    }
    val semantics = if (interactive) {
        Modifier.semantics {
            contentDescription = spokenLabel
            if (changeEnabled) {
                customActions = listOf(
                    CustomAccessibilityAction(changeLabel) {
                        onChangeDestination()
                        true
                    },
                )
            }
            if (!addEnabled) disabled()
        }
    } else {
        Modifier.clearAndSetSemantics {}
    }

    if (model.style == AddButtonStyle.SPLIT) {
        SplitAddButton(
            model = model,
            visibleLabel = visibleLabel,
            addEnabled = addEnabled,
            changeEnabled = changeEnabled,
            showIcon = showIcon,
            interactive = interactive,
            interactionSource = interactionSource,
            onClick = onClick,
            onChangeDestination = onChangeDestination,
            leadingSemantics = semantics,
            modifier = modifier,
        )
        return
    }

    val hold = rememberHoldFeedback(interactionSource, enabled = interactive && changeEnabled, reducedMotion)
    val pressed by interactionSource.collectIsPressedAsState()
    val haloColor = MaterialTheme.colorScheme.primary.copy(alpha = HALO_ALPHA)
    ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = modifier
            .alpha(if (addEnabled || !interactive) 1f else DISABLED_ALPHA)
            .graphicsLayer {
                scaleX = hold.scale
                scaleY = hold.scale
            }
            .drawBehind {
                if (hold.halo > 0f) {
                    val spread = HALO_SPREAD.toPx() * hold.halo
                    drawRoundRect(
                        color = haloColor,
                        topLeft = Offset(-spread, -spread),
                        size = Size(size.width + spread * 2, size.height + spread * 2),
                        cornerRadius = CornerRadius(hold.corner.toPx() + spread),
                    )
                }
            }
            .then(semantics),
        shape = RoundedCornerShape(hold.corner),
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        interactionSource = interactionSource,
    ) {
        if (showIcon) {
            Icon(imageVector = Icons.Outlined.LibraryAdd, contentDescription = null)
            Spacer(modifier = Modifier.width(12.dp))
        }
        Row(
            modifier = Modifier.clearAndSetSemantics {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AddButtonLabel(
                model = model,
                visibleLabel = visibleLabel,
                reducedMotion = reducedMotion,
                pressed = pressed,
            )
        }
    }
}

/** The label of one style; the icon and container are the caller's. */
@Composable
private fun RowScope.AddButtonLabel(
    model: AddButtonModel,
    visibleLabel: String,
    reducedMotion: Boolean,
    pressed: Boolean,
) {
    if (model.asks) {
        Text(text = visibleLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    val first = model.names.first()
    when (model.style) {
        AddButtonStyle.CLASSIC -> SplitLabel(label = visibleLabel, part = first)
        AddButtonStyle.FIRST_NAME_COUNT, AddButtonStyle.SPLIT -> FirstNameAndCount(model, visibleLabel)
        AddButtonStyle.TELEPROMPTER -> if (reducedMotion || model.names.size < 2) {
            FirstNameAndCount(model, visibleLabel)
        } else {
            Teleprompter(model, pressed)
        }
        AddButtonStyle.COUNT -> if (model.names.size < 2) {
            SplitLabel(label = visibleLabel, part = first)
        } else {
            val count = model.names.size
            Text(
                text = pluralStringResource(MKMR.plurals.selection_add_to_categories, count, count),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AddButtonStyle.COLOR_DOTS -> {
            SplitLabel(label = visibleLabel, part = first, modifier = Modifier.weight(1f, fill = false))
            if (model.names.size > 1) {
                Spacer(modifier = Modifier.width(8.dp))
                ColorDots(model.ids)
            }
        }
        AddButtonStyle.INITIALS -> if (model.names.size < 2) {
            SplitLabel(label = visibleLabel, part = first)
        } else {
            Text(text = visibleLabel.substringBefore(first).trimEnd(), maxLines = 1, softWrap = false)
            Spacer(modifier = Modifier.width(8.dp))
            StackedInitials(model.names, reducedMotion)
        }
    }
}

/** 1a (and the label of 1e): "Add to Xianxia" and a "+2" pill. */
@Composable
private fun RowScope.FirstNameAndCount(model: AddButtonModel, visibleLabel: String) {
    SplitLabel(label = visibleLabel, part = model.names.first(), modifier = Modifier.weight(1f, fill = false))
    val extra = extraCountLabel(model.names.size) ?: return
    Spacer(modifier = Modifier.width(8.dp))
    CountPill(extra)
}

/**
 * "Add to «name»" where only the name is cut with an ellipsis, never the verb (F1-02). [label]
 * is the formatted string and [part] the category name inside it.
 */
@Composable
private fun SplitLabel(label: String, part: String, modifier: Modifier = Modifier) {
    val start = label.indexOf(part)
    if (part.isEmpty() || start < 0) {
        Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
        return
    }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        val before = label.substring(0, start)
        val after = label.substring(start + part.length)
        if (before.isNotEmpty()) Text(text = before, maxLines = 1, softWrap = false)
        Text(
            text = part,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (after.isNotEmpty()) Text(text = after, maxLines = 1, softWrap = false)
    }
}

/** The "+2" pill: 24 dp tall, the button's colours inverted, tabular figures. */
@Composable
private fun CountPill(text: String) {
    val content = MaterialTheme.colorScheme.onPrimary
    Box(
        modifier = Modifier
            .heightIn(min = 24.dp)
            .widthIn(min = 28.dp)
            .background(content, RoundedCornerShape(12.dp))
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium.merge(TextStyle(fontFeatureSettings = TABULAR_FIGURES)),
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * 1b: "Add to" and the destination names taking turns every 1.5 s (vertical slide, the width
 * follows), with one position mark per name. Stops after two loops, on a press of the button and
 * when the selection changes (a tap on a cover); then it rests on the first name. Runs only while
 * the screen is resumed. The spoken label is the static full list, so TalkBack never re-reads it.
 */
@Composable
private fun RowScope.Teleprompter(model: AddButtonModel, pressed: Boolean) {
    val count = model.names.size
    var tick by remember(model.names) { mutableIntStateOf(0) }
    var stopped by remember(model.names) { mutableStateOf(false) }
    val startKey = remember(model.names) { model.selectionKey }
    LaunchedEffect(pressed, model.selectionKey) {
        if (pressed || model.selectionKey != startKey) stopped = true
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(model.names, stopped, lifecycleOwner) {
        if (stopped) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (!isTeleprompterDone(tick, count)) {
                delay(TELEPROMPTER_STEP_MS)
                tick += 1
            }
        }
    }
    val index = if (stopped) 0 else teleprompterIndex(tick, count)
    val prefix = stringResource(MKMR.strings.selection_add_to, model.names[index])
        .substringBefore(model.names[index])
        .trimEnd()
    Text(text = prefix, maxLines = 1, softWrap = false)
    Spacer(modifier = Modifier.width(4.dp))
    AnimatedContent(
        targetState = index,
        transitionSpec = {
            (slideInVertically(tween(350)) { it } + fadeIn(tween(350))) togetherWith
                (slideOutVertically(tween(350)) { -it } + fadeOut(tween(200))) using
                SizeTransform(clip = true) { _, _ -> tween(300) }
        },
        modifier = Modifier.weight(1f, fill = false),
        label = "teleprompter",
    ) { shown ->
        Text(text = model.names[shown], maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Spacer(modifier = Modifier.width(8.dp))
    PositionMarks(count = count, index = index)
}

@Composable
private fun PositionMarks(count: Int, index: Int) {
    val lit = teleprompterMark(index, count)
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count.coerceAtMost(MAX_TELEPROMPTER_MARKS)) { mark ->
            val on = mark == lit
            val width by animateDpAsState(if (on) 12.dp else 4.dp, tween(300), label = "mark")
            Box(
                modifier = Modifier
                    .size(width = width, height = 4.dp)
                    .alpha(if (on) 1f else 0.45f)
                    .background(MaterialTheme.colorScheme.onPrimary, RoundedCornerShape(2.dp)),
            )
        }
    }
}

/**
 * 1d: one 14 dp dot per category with a 2 dp ring in the button's text colour, so every palette
 * colour keeps 3:1 against the button whatever its own contrast (WCAG 1.4.11). Categories have
 * no colour: [categoryColorIndex] derives a fixed one from the id; the palette is the darker set
 * on a light button (dark theme) and the lighter tonal set on a dark one.
 */
@Composable
private fun ColorDots(ids: List<Long>) {
    val palette = if (MaterialTheme.colorScheme.primary.luminance() > 0.5f) DotPaletteOnLight else DotPaletteOnDark
    val ring = MaterialTheme.colorScheme.onPrimary
    Row(horizontalArrangement = Arrangement.spacedBy((-3).dp)) {
        ids.take(MAX_COLOR_DOTS).forEach { id ->
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .border(2.dp, ring, CircleShape)
                    .padding(2.dp)
                    .background(palette[categoryColorIndex(id, palette.size)], CircleShape),
            )
        }
    }
}

/**
 * 1f: one 28 dp disc per category with its initial, overlapping by 9 dp; at most three, the last
 * reads "+N". When the selection starts they fan out (4 dp apart) for a moment and close again.
 */
@Composable
private fun StackedInitials(names: List<String>, reducedMotion: Boolean) {
    val (initials, more) = remember(names) { stackedInitials(names) }
    var fanned by remember { mutableStateOf(false) }
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) return@LaunchedEffect
        delay(FAN_DELAY_MS)
        fanned = true
        delay(FAN_HOLD_MS)
        fanned = false
    }
    val gap by animateDpAsState(
        targetValue = if (fanned) 4.dp else (-9).dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "fan",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
        val discs = initials + if (more > 0) listOf("+$more") else emptyList()
        discs.forEach { text -> InitialDisc(text) }
    }
}

@Composable
private fun InitialDisc(text: String) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
        )
    }
}

/**
 * 1e: Material 3 Expressive `SplitButtonLayout`. The leading segment adds (1a label, long-press
 * still opens the sheet); the trailing one, at least 48 dp wide, opens the destination sheet and
 * its chevron turns while pressed or while the sheet is open. Two TalkBack stops.
 */
@Composable
private fun SplitAddButton(
    model: AddButtonModel,
    visibleLabel: String,
    addEnabled: Boolean,
    changeEnabled: Boolean,
    showIcon: Boolean,
    interactive: Boolean,
    interactionSource: MutableInteractionSource,
    onClick: () -> Unit,
    onChangeDestination: () -> Unit,
    leadingSemantics: Modifier,
    modifier: Modifier = Modifier,
) {
    val trailingSource = remember { MutableInteractionSource() }
    val trailingPressed by trailingSource.collectIsPressedAsState()
    val turned = trailingPressed || model.sheetOpen
    val rotation by animateFloatAsState(if (turned) 180f else 0f, tween(300), label = "chevron")
    val trailingLabel = stringResource(MKMR.strings.add_button_change_destination_of_add)
    // The leading segment takes what the bar leaves after the 48 dp chevron and the 2 dp gap.
    BoxWithConstraints(modifier = modifier) {
        val leadingMax = if (constraints.hasBoundedWidth) {
            (maxWidth - TRAILING_MIN_WIDTH - SplitButtonDefaults.Spacing).coerceAtLeast(TRAILING_MIN_WIDTH)
        } else {
            Dp.Unspecified
        }
        SplitAddButtonLayout(
            model = model,
            visibleLabel = visibleLabel,
            addEnabled = addEnabled,
            changeEnabled = changeEnabled,
            showIcon = showIcon,
            interactive = interactive,
            interactionSource = interactionSource,
            trailingSource = trailingSource,
            rotation = rotation,
            trailingLabel = trailingLabel,
            leadingMax = leadingMax,
            onClick = onClick,
            onChangeDestination = onChangeDestination,
            leadingSemantics = leadingSemantics,
        )
    }
}

@Composable
private fun SplitAddButtonLayout(
    model: AddButtonModel,
    visibleLabel: String,
    addEnabled: Boolean,
    changeEnabled: Boolean,
    showIcon: Boolean,
    interactive: Boolean,
    interactionSource: MutableInteractionSource,
    trailingSource: MutableInteractionSource,
    rotation: Float,
    trailingLabel: String,
    leadingMax: Dp,
    onClick: () -> Unit,
    onChangeDestination: () -> Unit,
    leadingSemantics: Modifier,
) {
    SplitButtonLayout(
        leadingButton = {
            SplitButtonDefaults.LeadingButton(
                onClick = onClick,
                modifier = Modifier
                    .height(SPLIT_HEIGHT)
                    .widthIn(max = leadingMax)
                    .then(leadingSemantics),
                enabled = addEnabled || !interactive,
                shapes = SplitButtonDefaults.leadingButtonShapesFor(SPLIT_HEIGHT),
                contentPadding = SplitButtonDefaults.leadingButtonContentPaddingFor(SPLIT_HEIGHT),
                interactionSource = interactionSource,
            ) {
                if (showIcon) {
                    Icon(imageVector = Icons.Outlined.LibraryAdd, contentDescription = null)
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Row(
                    modifier = Modifier.clearAndSetSemantics {},
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (model.asks) {
                        Text(text = visibleLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else {
                        FirstNameAndCount(model, visibleLabel)
                    }
                }
            }
        },
        trailingButton = {
            SplitButtonDefaults.TrailingButton(
                onClick = { if (interactive) onChangeDestination() },
                modifier = Modifier
                    .height(SPLIT_HEIGHT)
                    .widthIn(min = TRAILING_MIN_WIDTH)
                    .then(
                        if (interactive) {
                            Modifier.semantics { contentDescription = trailingLabel }
                        } else {
                            Modifier.clearAndSetSemantics {}
                        },
                    ),
                enabled = changeEnabled || !interactive,
                shapes = SplitButtonDefaults.trailingButtonShapesFor(SPLIT_HEIGHT),
                contentPadding = SplitButtonDefaults.trailingButtonContentPaddingFor(SPLIT_HEIGHT),
                interactionSource = trailingSource,
            ) {
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.rotate(rotation),
                )
            }
        },
    )
}

/** Press feedback of the long-press (annex "La pulsación larga"). */
@Immutable
private data class HoldFeedback(val scale: Float, val corner: Dp, val halo: Float)

@Composable
private fun rememberHoldFeedback(
    interactionSource: MutableInteractionSource,
    enabled: Boolean,
    reducedMotion: Boolean,
): HoldFeedback {
    val pressed by interactionSource.collectIsPressedAsState()
    // 0 idle, 1 squeezed (first 35 % of the hold), 2 growing towards the sheet
    var phase by remember { mutableIntStateOf(0) }
    LaunchedEffect(pressed, enabled) {
        if (!pressed || !enabled) {
            phase = 0
            return@LaunchedEffect
        }
        phase = 1
        delay(HOLD_SQUEEZE_MS)
        phase = 2
    }
    val still = reducedMotion
    val scale by animateFloatAsState(
        targetValue = when {
            still -> 1f
            phase == 1 -> 0.95f
            phase == 2 -> 1.05f
            else -> 1f
        },
        animationSpec = if (phase == 2) {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        } else {
            tween(150)
        },
        label = "holdScale",
    )
    val corner by animateDpAsState(if (phase == 2) 28.dp else 16.dp, tween(if (still) 0 else 250), label = "holdCorner")
    val halo by animateFloatAsState(if (phase == 2 && !still) 1f else 0f, tween(250), label = "holdHalo")
    return HoldFeedback(scale = scale, corner = corner, halo = halo)
}

/**
 * Long-press on a Material button that only takes `onClick`: a press held [LONG_PRESS_MS] fires
 * [onLongPress] with a haptic tick. The returned flag tells `onClick` to swallow the release that
 * follows; a new press clears it.
 */
@Composable
private fun rememberLongPress(
    interactionSource: MutableInteractionSource,
    enabled: Boolean,
    onLongPress: () -> Unit,
): BooleanArray {
    val fired = remember { BooleanArray(1) }
    val haptic = LocalHapticFeedback.current
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    LaunchedEffect(interactionSource, enabled) {
        if (!enabled) return@LaunchedEffect
        interactionSource.interactions.collectLatest { interaction ->
            if (interaction is PressInteraction.Press) {
                fired[0] = false
                delay(LONG_PRESS_MS)
                fired[0] = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                currentOnLongPress()
            }
        }
    }
    return fired
}

/** "Remove animations" (animator duration scale 0). */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { context.animatorDurationScale == 0f }
}

private const val LONG_PRESS_MS = 500L
private const val HOLD_SQUEEZE_MS = 175L
private const val FAN_DELAY_MS = 300L
private const val FAN_HOLD_MS = 1_300L
private const val DISABLED_ALPHA = 0.38f
private const val HALO_ALPHA = 0.22f
private val HALO_SPREAD = 10.dp
private val SPLIT_HEIGHT = 56.dp
private val TRAILING_MIN_WIDTH = 48.dp
private const val TABULAR_FIGURES = "tnum"

/** Tonal dot colours for a dark (light-theme) button, from the annex mock plus three more. */
private val DotPaletteOnDark = listOf(
    Color(0xFFB26A00),
    Color(0xFF1D6F78),
    Color(0xFF5B4BA8),
    Color(0xFF2E6B3A),
    Color(0xFF1F5FA8),
    Color(0xFF8E3A8A),
)

/** The same hues, darker, for a light (dark-theme) button. */
private val DotPaletteOnLight = listOf(
    Color(0xFF7A4A00),
    Color(0xFF12525A),
    Color(0xFF43368A),
    Color(0xFF1F4D29),
    Color(0xFF16437A),
    Color(0xFF6A2867),
)
