package eu.kanade.presentation.browse.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Comment
import androidx.compose.material.icons.outlined.Explicit
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.kanade.domain.source.model.SourceFeature
import eu.kanade.domain.source.model.SourceKind
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.Badge
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.mikoColors

/*
 * MIKO — shared visuals for source kinds and features. Used by the Sources tab, library covers,
 * global search, manga details and the migration screens, so all of them agree on icon + colour.
 */

/** Icon representing a [SourceKind]. */
val SourceKind.icon: ImageVector
    get() = when (this) {
        SourceKind.LOCAL -> Icons.Outlined.Folder
        SourceKind.BUILT_IN -> Icons.Outlined.Memory
        SourceKind.BUILT_IN_DEDICATED -> Icons.Outlined.AutoAwesome
        SourceKind.EXTENSION -> Icons.Outlined.Extension
        SourceKind.EXTENSION_ENHANCED -> Icons.Outlined.Hub
        SourceKind.NOT_INSTALLED -> Icons.Outlined.Warning
    }

/*
 * R4.1 (DESIGN-target "Chips de tipo de fuente"): no kind uses `primary` or `errorContainer`.
 * EXT+ used to be primary and NOT INSTALLED errorContainer, which in dark "Original" were the
 * same red; BUILT-IN+ used `tertiary`, the downloaded-badge colour on the same covers.
 */

/** Container colour of a [SourceKind] (badge background). */
@Composable
fun SourceKind.containerColor(): Color = when (this) {
    SourceKind.LOCAL -> MaterialTheme.colorScheme.surfaceVariant
    SourceKind.BUILT_IN -> MaterialTheme.colorScheme.surfaceContainerHighest
    SourceKind.BUILT_IN_DEDICATED -> MaterialTheme.colorScheme.tertiaryContainer
    SourceKind.EXTENSION -> MaterialTheme.colorScheme.secondaryContainer
    SourceKind.EXTENSION_ENHANCED -> MaterialTheme.colorScheme.secondary
    SourceKind.NOT_INSTALLED -> MaterialTheme.colorScheme.surface
}

/** Content colour of a [SourceKind] (badge foreground). */
@Composable
fun SourceKind.contentColor(): Color = when (this) {
    SourceKind.LOCAL -> MaterialTheme.colorScheme.onSurfaceVariant
    SourceKind.BUILT_IN -> MaterialTheme.colorScheme.onSurface
    SourceKind.BUILT_IN_DEDICATED -> MaterialTheme.colorScheme.onTertiaryContainer
    SourceKind.EXTENSION -> MaterialTheme.colorScheme.onSecondaryContainer
    SourceKind.EXTENSION_ENHANCED -> MaterialTheme.colorScheme.onSecondary
    SourceKind.NOT_INSTALLED -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** Icon colour of a [SourceKind]: the warning glyph of NOT INSTALLED carries the warning role. */
@Composable
fun SourceKind.iconColor(): Color = when (this) {
    SourceKind.NOT_INSTALLED -> MaterialTheme.mikoColors.warning
    else -> contentColor()
}

/** Kinds whose container is close to the surface get an `outline` border to stay visible. */
private val SourceKind.hasOutline: Boolean
    get() = this == SourceKind.BUILT_IN || this == SourceKind.NOT_INSTALLED

/** Icon representing a [SourceFeature]. */
val SourceFeature.icon: ImageVector
    get() = when (this) {
        SourceFeature.LATEST -> Icons.Outlined.NewReleases
        SourceFeature.SEARCH -> Icons.Outlined.Search
        SourceFeature.TAGS -> Icons.Outlined.Sell
        SourceFeature.TAG_EXCLUSION -> Icons.Outlined.Sell
        SourceFeature.YEAR -> Icons.Outlined.CalendarMonth
        SourceFeature.AUTHOR_SEARCH -> Icons.Outlined.Person
        SourceFeature.MULTI_LANGUAGE -> Icons.Outlined.Translate
        SourceFeature.LOGIN -> Icons.Outlined.Login
        SourceFeature.CONFIGURABLE -> Icons.Outlined.Tune
        SourceFeature.RELATED -> Icons.Outlined.Hub
        SourceFeature.NSFW -> Icons.Outlined.Explicit
        SourceFeature.METADATA -> Icons.Outlined.Info
        SourceFeature.FOLLOWS -> Icons.Outlined.Sync
        SourceFeature.ALTERNATIVE_DOMAINS -> Icons.Outlined.Link
        SourceFeature.CHAPTER_COMMENTS -> Icons.Outlined.Comment
    }

/**
 * Inline pill "⚙ BUILT-IN" for rows and headers. [compact] drops the label and keeps the icon.
 */
@Composable
fun SourceKindBadge(
    kind: SourceKind,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .background(kind.containerColor())
            .then(
                if (kind.hasOutline) {
                    Modifier.border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.extraSmall)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 4.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = kind.icon,
            contentDescription = stringResource(kind.titleRes),
            tint = kind.iconColor(),
            modifier = Modifier.size(12.dp),
        )
        if (!compact) {
            Text(
                text = stringResource(kind.shortLabelRes),
                color = kind.contentColor(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

/** Cover badge (18 dp high, for `BadgeGroup`) with the kind icon on the kind colour. */
@Composable
fun SourceKindCoverBadge(kind: SourceKind) {
    Badge(
        imageVector = kind.icon,
        color = kind.containerColor(),
        iconColor = kind.iconColor(),
    )
}

/**
 * Row of small feature icons for lists. `null` features = not detected yet (renders nothing);
 * only [SourceFeature.inlineFeatures] are shown.
 *
 * F-23 (DESIGN-target "Chips de tipo de fuente y glifos de capacidad"): at most [max] glyphs, then
 * "+n" for the rest. The glyphs are one 48 dp target that
 * opens the legend ([SourceFeatureLegendDialog]); TalkBack reads it as one button naming every
 * feature. A tap, not a long-press: holding a source row already opens its menu.
 */
@Composable
fun SourceFeatureIcons(
    features: Set<SourceFeature>?,
    modifier: Modifier = Modifier,
    max: Int = MAX_INLINE_FEATURES,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    if (features.isNullOrEmpty()) return
    val all = SourceFeature.inlineFeatures.filter { it in features }
    if (all.isEmpty()) return
    val (shown, hidden) = splitInlineFeatures(all, max)
    var legendOpen by remember { mutableStateOf(false) }
    val names = all.map { stringResource(it.titleRes) }
    val description = stringResource(MKMR.strings.source_features_a11y, names.joinToString(", "))
    val openLabel = stringResource(MKMR.strings.source_features_legend_open)
    Row(
        modifier = modifier
            // Batch H/I: a 48 dp target that does not make the row taller (batch G grew rows 96 → 126 px)
            .tallTouchTarget()
            .clickable(onClickLabel = openLabel, role = Role.Button) { legendOpen = true }
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick(label = openLabel) {
                    legendOpen = true
                    true
                }
            },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        // Batch I: the glyphs sit at the bottom of the 48 dp target, where the row shows them
        verticalAlignment = Alignment.Bottom,
    ) {
        shown.forEach { feature ->
            Icon(
                imageVector = feature.icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
        }
        if (hidden > 0) {
            Text(
                text = stringResource(MKMR.strings.source_features_more, hidden),
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                maxLines = 1,
            )
        }
    }
    if (legendOpen) {
        SourceFeatureLegendDialog(features = features, onDismissRequest = { legendOpen = false })
    }
}

/** The glyphs a list shows and how many go into "+n". */
internal fun splitInlineFeatures(features: List<SourceFeature>, max: Int): Pair<List<SourceFeature>, Int> {
    val shown = features.take(max.coerceAtLeast(0))
    return shown to (features.size - shown.size)
}

/**
 * Every inline glyph and its name; the ones this source lacks are dimmed and say so. With null
 * [features] (the list header's legend, batch E) every glyph is listed plainly.
 */
@Composable
fun SourceFeatureLegendDialog(
    features: Set<SourceFeature>?,
    onDismissRequest: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(MR.strings.action_close))
            }
        },
        title = { Text(stringResource(MKMR.strings.source_features)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                SourceFeature.inlineFeatures.forEach { feature ->
                    val has = features == null || feature in features
                    val name = stringResource(feature.titleRes)
                    val state = when {
                        features == null -> null
                        has -> stringResource(MKMR.strings.source_features_legend_has)
                        else -> stringResource(MKMR.strings.source_features_legend_lacks)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp)
                            .clearAndSetSemantics {
                                contentDescription = listOfNotNull(name, state).joinToString(", ")
                            },
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val color = if (has) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = LACKING_ALPHA)
                        }
                        Icon(
                            imageVector = feature.icon,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = if (has || state == null) {
                                name
                            } else {
                                stringResource(MKMR.strings.source_features_legend_line, name, state)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = color,
                        )
                    }
                }
            }
        },
    )
}

/**
 * Batch H/I: lays the target out [TOUCH_TARGET] tall, ending at its content's bottom, but reports
 * only the content's height to the row, so the row keeps its height while the 48 dp band
 * (overlapping the line and padding above) takes the tap. Compose does not clip pointer input to the
 * parent's bounds, so the overhang is touchable.
 */
private fun Modifier.tallTouchTarget(): Modifier = layout { measurable, constraints ->
    val target = TOUCH_TARGET.roundToPx()
    // The content's own height, asked through intrinsics: a measurable is measured only once.
    val visibleHeight = measurable.minIntrinsicHeight(constraints.maxWidth)
        .coerceIn(constraints.minHeight, constraints.maxHeight)
    val tall = measurable.measure(
        constraints.copy(minHeight = target, maxHeight = maxOf(target, constraints.maxHeight)),
    )
    layout(tall.width, visibleHeight) {
        // Batch I: grown upwards only. Centred, half of the target hung below the source row and
        // was cut there (69 px read in the dump); the line above (title, padding) has the room.
        tall.place(0, visibleHeight - tall.height)
    }
}

private val TOUCH_TARGET = 48.dp
private const val MAX_INLINE_FEATURES = 3
private const val LACKING_ALPHA = 0.6f
