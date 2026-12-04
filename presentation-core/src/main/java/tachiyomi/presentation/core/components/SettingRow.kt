package tachiyomi.presentation.core.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.util.secondaryItemAlpha

/**
 * What kind of preference a [SettingRow] draws. It decides the row's accessibility contract:
 * the whole row is the single focus stop, carries the role and exposes the state, and the
 * control drawn inside it (switch, box, radio) is passive (`onCheckedChange = null`) and draws
 * its own disabled look; the row dims only its texts.
 */
@Immutable
sealed interface SettingRowControl {
    /** A plain action: tapping runs something (no persistent state). */
    data object Action : SettingRowControl

    /** Opens a screen, dialog or list of choices; the current value goes in the summary. */
    data object Navigation : SettingRowControl

    data class Switch(val checked: Boolean) : SettingRowControl

    data class Checkbox(val checked: Boolean) : SettingRowControl

    data class Radio(val selected: Boolean) : SettingRowControl

    /** Include / exclude / off filters; pass the spoken state ("Included", …) as `stateDescription`. */
    data class TriState(val state: ToggleableState) : SettingRowControl

    /**
     * A slider row: not tappable itself. The `bottom` slot is the one focus stop and must carry the
     * title and value (`contentDescription` / `stateDescription`) plus the range and set-progress
     * semantics; the row hides its texts from TalkBack so they are not read twice. A merged row
     * can't be the stop: the Material3 slider is a merge boundary with its own node, and a merging
     * node with children moves its description into a fake child. So `BaseSliderItem` gives that
     * semantics to a box around the slider with `clearAndSetSemantics` (a leaf, no children) and
     * mirrors the slider's keyboard focus on it.
     */
    data object Slider : SettingRowControl
}

/**
 * Layout metrics of a [SettingRow]. The inherited screens keep their own metrics through
 * [SettingRowDefaults.preferenceStyle] and [SettingRowDefaults.sheetStyle]; new Miko surfaces use
 * [SettingRowDefaults.style] (16 dp inset, `bodyLarge` title, `bodyMedium` summary).
 */
@Immutable
data class SettingRowStyle(
    val minHeight: Dp,
    /** Padding around the whole row (inside the touch area). */
    val rowPadding: PaddingValues,
    /** Padding of the column that holds title, summary and extra content. */
    val bodyPadding: PaddingValues,
    /** Padding applied to the title, summary and disabled-reason texts themselves. */
    val textPadding: PaddingValues,
    val leadingPadding: PaddingValues,
    val trailingPadding: PaddingValues,
    /** Gap between leading slot, body and trailing slot. */
    val slotSpacing: Dp,
    /** Gap between the row and the [SettingRow] `bottom` slot (sliders). */
    val bottomSpacing: Dp,
    val titleStyle: TextStyle,
    val titleMaxLines: Int,
    val summaryStyle: TextStyle,
    /** [Color.Unspecified] keeps the inherited look: content colour at secondary alpha. */
    val summaryColor: Color,
    val summaryMaxLines: Int,
)

object SettingRowDefaults {
    /** Minimum touch target of every row (R0.2). */
    val MinHeight = 48.dp

    /** Minimum height of a row that has a summary line. */
    val MinHeightWithSummary = 56.dp

    /** The target anatomy of DESIGN-target.md § SettingRow, for new Miko surfaces. */
    @Composable
    fun style(hasSummary: Boolean = false): SettingRowStyle = SettingRowStyle(
        minHeight = if (hasSummary) MinHeightWithSummary else MinHeight,
        rowPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        bodyPadding = PaddingValues(0.dp),
        textPadding = PaddingValues(0.dp),
        leadingPadding = PaddingValues(0.dp),
        trailingPadding = PaddingValues(0.dp),
        slotSpacing = 16.dp,
        bottomSpacing = 2.dp,
        titleStyle = MaterialTheme.typography.bodyLarge,
        titleMaxLines = 2,
        summaryStyle = MaterialTheme.typography.bodyMedium,
        summaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
        summaryMaxLines = 4,
    )

    /** Metrics of the inherited Settings screens (`BasePreferenceWidget`). */
    @Composable
    fun preferenceStyle(minHeight: Dp, titleStyle: TextStyle): SettingRowStyle = SettingRowStyle(
        minHeight = maxOf(minHeight, MinHeight),
        rowPadding = PaddingValues(0.dp),
        bodyPadding = PaddingValues(vertical = 16.dp),
        textPadding = PaddingValues(horizontal = 16.dp),
        leadingPadding = PaddingValues(start = 16.dp, end = 8.dp),
        trailingPadding = PaddingValues(end = 16.dp),
        slotSpacing = 0.dp,
        bottomSpacing = 0.dp,
        titleStyle = titleStyle,
        titleMaxLines = 2,
        summaryStyle = MaterialTheme.typography.bodySmall,
        summaryColor = Color.Unspecified,
        summaryMaxLines = 10,
    )

    /** Metrics of the inherited sheet rows (`SettingsItems.kt`): control first, label after. */
    @Composable
    fun sheetStyle(slotSpacing: Dp = 24.dp): SettingRowStyle = SettingRowStyle(
        minHeight = MinHeight,
        rowPadding = PaddingValues(
            horizontal = SettingsItemsPaddings.Horizontal,
            vertical = SettingsItemsPaddings.Vertical,
        ),
        bodyPadding = PaddingValues(0.dp),
        textPadding = PaddingValues(0.dp),
        leadingPadding = PaddingValues(0.dp),
        trailingPadding = PaddingValues(0.dp),
        slotSpacing = slotSpacing,
        bottomSpacing = 2.dp,
        titleStyle = MaterialTheme.typography.bodyMedium,
        titleMaxLines = Int.MAX_VALUE,
        summaryStyle = MaterialTheme.typography.bodySmall,
        summaryColor = Color.Unspecified,
        summaryMaxLines = 10,
    )
}

/**
 * The accessibility contract of a settings row, usable on its own by rows that keep a custom
 * layout: one merged focus stop, the role of [control], its state, and an optional explicit
 * [stateDescription] (tri-state filters, slider values).
 */
fun Modifier.settingRowSemantics(
    control: SettingRowControl,
    enabled: Boolean,
    onClick: (() -> Unit)?,
    stateDescription: String? = null,
): Modifier {
    val active = enabled && onClick != null
    val interaction = when (control) {
        is SettingRowControl.Switch -> Modifier.toggleable(
            value = control.checked,
            enabled = active,
            role = Role.Switch,
            onValueChange = { onClick?.invoke() },
        )
        is SettingRowControl.Checkbox -> Modifier.toggleable(
            value = control.checked,
            enabled = active,
            role = Role.Checkbox,
            onValueChange = { onClick?.invoke() },
        )
        is SettingRowControl.Radio -> Modifier.selectable(
            selected = control.selected,
            enabled = active,
            role = Role.RadioButton,
            onClick = { onClick?.invoke() },
        )
        is SettingRowControl.TriState ->
            Modifier
                .triStateToggleable(
                    state = control.state,
                    enabled = active,
                    role = Role.Checkbox,
                    onClick = { onClick?.invoke() },
                )
                .semantics {
                    testTagsAsResourceId = true
                    testTag = triStateRowTag(control.state)
                }
        // The slider itself is the stop (see SettingRowControl.Slider).
        SettingRowControl.Slider -> Modifier
        SettingRowControl.Action, SettingRowControl.Navigation -> Modifier.clickable(
            enabled = active,
            onClick = { onClick?.invoke() },
        )
    }
    return this
        .then(interaction)
        .then(
            if (stateDescription != null) {
                Modifier.semantics { this.stateDescription = stateDescription }
            } else {
                Modifier
            },
        )
}

/**
 * The resource id a tri-state row exposes, so a uiautomator dump tells Excluded from Off. Before
 * API 36 an `AccessibilityNodeInfo` only has a boolean `checked` (Excluded, `Indeterminate`, and
 * Off both report `checked=false`), and uiautomator on API 31 doesn't print `stateDescription`.
 * TalkBack ignores resource ids and reads the `stateDescription` (Included / Excluded / Off).
 */
fun triStateRowTag(state: ToggleableState): String = when (state) {
    ToggleableState.On -> "tristate_included"
    ToggleableState.Indeterminate -> "tristate_excluded"
    ToggleableState.Off -> "tristate_off"
}

/**
 * One row for every preference kind: switch, checkbox, radio/choice, tri-state, slider, text and
 * navigation. Anatomy: optional [leading] slot, [title], [summary], a [disabledReason] line shown
 * only while disabled, optional [trailing] control, and an optional full-width [bottom] slot
 * (the slider). The row is at least 48 dp tall and is one focus stop (see [settingRowSemantics]).
 *
 * @param extraContent drawn under the summary inside the text column, for inherited widgets that
 * pass a free-form subcomponent.
 */
@Composable
fun SettingRow(
    title: String?,
    modifier: Modifier = Modifier,
    summary: CharSequence? = null,
    control: SettingRowControl = SettingRowControl.Action,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    disabledReason: String? = null,
    stateDescription: String? = null,
    style: SettingRowStyle = SettingRowDefaults.style(hasSummary = !summary.isNullOrBlank()),
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null,
    bottom: (@Composable () -> Unit)? = null,
) {
    val contentAlpha = if (enabled) 1f else DISABLED_ALPHA
    Column(
        modifier = modifier
            .settingRowSemantics(
                control = control,
                enabled = enabled,
                onClick = onClick,
                stateDescription = stateDescription,
            )
            .fillMaxWidth()
            .heightIn(min = style.minHeight)
            .padding(style.rowPadding),
        verticalArrangement = Arrangement.spacedBy(style.bottomSpacing, Alignment.CenterVertically),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // The slider in [bottom] reads title and value itself.
                .then(if (control == SettingRowControl.Slider) Modifier.clearAndSetSemantics {} else Modifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(style.slotSpacing),
        ) {
            if (leading != null) {
                Box(
                    modifier = Modifier.padding(style.leadingPadding),
                    content = { leading() },
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(style.bodyPadding),
            ) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        modifier = Modifier
                            .padding(style.textPadding)
                            .alpha(contentAlpha),
                        style = style.titleStyle,
                        maxLines = style.titleMaxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!summary.isNullOrBlank()) {
                    SettingRowSummary(text = summary, style = style, alpha = contentAlpha)
                }
                if (!enabled && !disabledReason.isNullOrBlank()) {
                    SettingRowSummary(text = disabledReason, style = style, alpha = 1f)
                }
                extraContent?.invoke(this)
            }
            if (trailing != null) {
                Box(
                    modifier = Modifier.padding(style.trailingPadding),
                    content = { trailing() },
                )
            }
        }
        bottom?.invoke()
    }
}

@Composable
private fun SettingRowSummary(text: CharSequence, style: SettingRowStyle, alpha: Float) {
    val textModifier = Modifier
        .padding(style.textPadding)
        .then(if (style.summaryColor == Color.Unspecified) Modifier.secondaryItemAlpha() else Modifier)
        .alpha(alpha)
    if (text is AnnotatedString) {
        Text(
            text = text,
            modifier = textModifier,
            style = style.summaryStyle,
            color = style.summaryColor,
            maxLines = style.summaryMaxLines,
            overflow = TextOverflow.Ellipsis,
        )
    } else {
        Text(
            text = text.toString(),
            modifier = textModifier,
            style = style.summaryStyle,
            color = style.summaryColor,
            maxLines = style.summaryMaxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
