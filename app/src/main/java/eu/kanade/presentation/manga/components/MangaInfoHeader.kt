package eu.kanade.presentation.manga.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallMerge
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HourglassDisabled
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.mikepenz.markdown.model.markdownAnnotator
import com.mikepenz.markdown.model.markdownAnnotatorConfig
import com.mikepenz.markdown.utils.getUnescapedTextInNode
import eu.kanade.domain.source.model.SourceKind
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.browse.components.SourceKindBadge
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.coil.staticCover
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.util.system.copyToClipboard
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.findChildOfType
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_NON_COMPLETED
import tachiyomi.domain.manga.interactor.FetchInterval
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.components.material.TextButton
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.clickableNoIndication
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.presentation.core.util.secondaryItemAlpha
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import tachiyomi.domain.manga.model.MangaCover as DomainMangaCover

@Composable
fun MangaInfoBox(
    isTabletUi: Boolean,
    appBarPadding: Dp,
    manga: Manga,
    sourceName: String,
    isStubSource: Boolean,
    // KMK -->
    isSourceIncognito: Boolean,
    // KMK <--
    onCoverClick: () -> Unit,
    doSearch: (query: String, global: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    // KMK -->
    librarySearch: (query: String) -> Unit,
    onSourceClick: () -> Unit,
    onCoverLoaded: (DomainMangaCover) -> Unit,
    coverRatio: MutableFloatState,
    // KMK <--
    // MIKO -->
    sourceKind: SourceKind? = null,
    onSourceInfoClick: (() -> Unit)? = null,
    // MIKO <--
) {
    // KMK -->
    val usePanoramaCover by Injekt.get<UiPreferences>().usePanoramaCoverMangaInfo().collectAsState()
    val topAlignCover by Injekt.get<UiPreferences>().topAlignCover().collectAsState()
    // KMK <--
    Box(modifier = modifier) {
        // Backdrop
        val backdropGradientColors = listOf(
            Color.Transparent,
            MaterialTheme.colorScheme.background,
        )
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(manga)
                .crossfade(true)
                // MIKO -->
                .staticCover()
                // MIKO <--
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            // KMK -->
            onSuccess = { result ->
                val image = result.result.image
                coverRatio.floatValue = image.height.toFloat() / image.width
            },
            // KMK <--
            modifier = Modifier
                .matchParentSize()
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = backdropGradientColors,
                            // KMK -->
                            startY = size.height / 2,
                            // KMK <--
                        ),
                    )
                }
                // KMK -->
                .background(MaterialTheme.colorScheme.surfaceTint.copy(alpha = 0.4f))
                .blur(7.dp)
                // .blur(4.dp)
                // KMK <--
                .alpha(0.2f),
        )

        // Manga & source info
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            if (!isTabletUi) {
                MangaAndSourceTitlesSmall(
                    appBarPadding = appBarPadding,
                    manga = manga,
                    sourceName = sourceName,
                    isStubSource = isStubSource,
                    // KMK -->
                    isSourceIncognito = isSourceIncognito,
                    // KMK <--
                    onCoverClick = onCoverClick,
                    doSearch = doSearch,
                    // KMK -->
                    librarySearch = librarySearch,
                    onSourceClick = onSourceClick,
                    onCoverLoaded = onCoverLoaded,
                    coverRatio = coverRatio,
                    usePanoramaCover = usePanoramaCover,
                    topAlignCover = topAlignCover,
                    // KMK <--
                    // MIKO -->
                    sourceKind = sourceKind,
                    onSourceInfoClick = onSourceInfoClick,
                    // MIKO <--
                )
            } else {
                MangaAndSourceTitlesLarge(
                    appBarPadding = appBarPadding,
                    manga = manga,
                    sourceName = sourceName,
                    isStubSource = isStubSource,
                    // KMK -->
                    isSourceIncognito = isSourceIncognito,
                    // KMK <--
                    onCoverClick = onCoverClick,
                    doSearch = doSearch,
                    // KMK -->
                    librarySearch = librarySearch,
                    onSourceClick = onSourceClick,
                    onCoverLoaded = onCoverLoaded,
                    coverRatio = coverRatio,
                    usePanoramaCover = usePanoramaCover,
                    // KMK <--
                    // MIKO -->
                    sourceKind = sourceKind,
                    onSourceInfoClick = onSourceInfoClick,
                    // MIKO <--
                )
            }
        }
    }
}

@Composable
fun MangaActionRow(
    favorite: Boolean,
    trackingCount: Int,
    nextUpdate: Instant?,
    isUserIntervalMode: Boolean,
    onAddToLibraryClicked: () -> Unit,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onTrackingClicked: () -> Unit,
    onEditIntervalClicked: (() -> Unit)?,
    onEditCategory: (() -> Unit)?,
    // SY -->
    onMergeClicked: (() -> Unit)?,
    // SY <--
    // KMK -->
    status: Long,
    interval: Int,
    // KMK <--
    modifier: Modifier = Modifier,
    // MIKO --> null when the source has no comments enhancement, which hides the button
    onCommentsClicked: (() -> Unit)? = null,
    // MIKO <--
) {
    // KMK -->
    val libraryPreferences: LibraryPreferences = Injekt.get()
    val restrictions = libraryPreferences.autoUpdateMangaRestrictions().get()
    val notSkipCompleted = MANGA_NON_COMPLETED !in restrictions || status != SManga.COMPLETED.toLong()
    val selectedInterval by remember(interval) { mutableIntStateOf(if (interval < 0) -interval else 0) }
    // KMK <--
    // MIKO --> "not set" is still enabled: onSurfaceVariant keeps 4.5:1. 0.38 alpha is only for disabled.
    val defaultActionButtonColor = MaterialTheme.colorScheme.onSurfaceVariant
    val disabledActionButtonColor = MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
    // MIKO <--

    // TODO: show something better when using custom interval
    val nextUpdateDays = remember(nextUpdate, selectedInterval, notSkipCompleted) {
        return@remember if (nextUpdate != null &&
            // KMK -->
            notSkipCompleted
            // KMK <--
        ) {
            val now = Instant.now()
            now.until(nextUpdate, ChronoUnit.DAYS).toInt().coerceAtLeast(0)
                // KMK -->
                .takeIf { selectedInterval != FetchInterval.MANUAL_DISABLE }
                ?: FetchInterval.MANUAL_DISABLE
            // KMK <--
        } else {
            null
        }
    }

    // MIKO --> labels are resolved first so the whole row can share one font size
    val libraryTitle = if (favorite) {
        stringResource(MR.strings.in_library)
    } else {
        // short visible label; the accessible name stays complete
        stringResource(MR.strings.action_add)
    }
    val intervalTitle = when (nextUpdateDays) {
        null -> stringResource(MR.strings.not_applicable)
        0 -> stringResource(MR.strings.manga_interval_expected_update_soon)
        // KMK -->
        FetchInterval.MANUAL_DISABLE -> stringResource(MR.strings.disabled)
        // KMK <--
        else -> pluralStringResource(
            MR.plurals.day,
            count = nextUpdateDays,
            nextUpdateDays,
        )
    }
    val trackingTitle = if (trackingCount == 0) {
        stringResource(MR.strings.manga_tracking_tab)
    } else {
        pluralStringResource(MR.plurals.num_trackers, count = trackingCount, trackingCount)
    }
    val webTitle = stringResource(MKMR.strings.manga_action_web)
    val commentsTitle = stringResource(MKMR.strings.comments)
    val mergeTitle = stringResource(SYMR.strings.merge)
    val rowTitles = listOfNotNull(
        libraryTitle,
        intervalTitle,
        trackingTitle,
        webTitle.takeIf { onWebViewClicked != null },
        commentsTitle.takeIf { onCommentsClicked != null },
        mergeTitle.takeIf { onMergeClicked != null },
    )

    BoxWithConstraints(modifier = modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp)) {
        val labelFontSize = rememberActionRowFontSize(rowTitles, constraints)
        Row(modifier = Modifier.fillMaxWidth()) {
            // MIKO <--
            MangaActionButton(
                // MIKO -->
                title = libraryTitle,
                fontSize = labelFontSize,
                // MIKO <--
                icon = if (favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                color = if (favorite) MaterialTheme.colorScheme.primary else defaultActionButtonColor,
                onClick = onAddToLibraryClicked,
                onLongClick = onEditCategory,
                // MIKO -->
                contentDescription = if (favorite) null else stringResource(MR.strings.add_to_library),
                // MIKO <--
            )
            MangaActionButton(
                // MIKO -->
                title = intervalTitle,
                fontSize = labelFontSize,
                // MIKO <--
                icon = Icons.Default.HourglassEmpty
                    // KMK -->
                    .takeIf { nextUpdateDays != FetchInterval.MANUAL_DISABLE }
                    ?: Icons.Default.HourglassDisabled,
                // KMK <--
                color = if (
                    // MIKO -->
                    onEditIntervalClicked == null
                ) {
                    disabledActionButtonColor
                } else if (
                    // MIKO <--
                    isUserIntervalMode ||
                    // KMK -->
                    nextUpdateDays?.let { it <= 1 } == true
                    // KMK <--
                ) {
                    MaterialTheme.colorScheme.primary
                } else {
                    defaultActionButtonColor
                },
                onClick = { onEditIntervalClicked?.invoke() },
                // MIKO --> without a callback (not in library) the button does nothing: say so
                enabled = onEditIntervalClicked != null,
                // MIKO <--
            )
            MangaActionButton(
                // MIKO -->
                title = trackingTitle,
                fontSize = labelFontSize,
                // MIKO <--
                icon = if (trackingCount == 0) Icons.Outlined.Sync else Icons.Outlined.Done,
                color = if (trackingCount == 0) defaultActionButtonColor else MaterialTheme.colorScheme.primary,
                onClick = onTrackingClicked,
            )
            if (onWebViewClicked != null) {
                MangaActionButton(
                    // MIKO -->
                    title = webTitle,
                    fontSize = labelFontSize,
                    // MIKO <--
                    icon = Icons.Outlined.Public,
                    color = MaterialTheme.colorScheme.primary, // KMK: defaultActionButtonColor
                    onClick = onWebViewClicked,
                    onLongClick = onWebViewLongClicked,
                    // MIKO -->
                    contentDescription = stringResource(MR.strings.action_open_in_web_view),
                    // MIKO <--
                )
            }
            // MIKO -->
            if (onCommentsClicked != null) {
                MangaActionButton(
                    title = commentsTitle,
                    fontSize = labelFontSize,
                    icon = Icons.AutoMirrored.Outlined.Comment,
                    color = MaterialTheme.colorScheme.primary,
                    onClick = onCommentsClicked,
                )
            }
            // MIKO <--
            // SY -->
            if (onMergeClicked != null) {
                MangaActionButton(
                    // MIKO -->
                    title = mergeTitle,
                    fontSize = labelFontSize,
                    // MIKO <--
                    icon = Icons.AutoMirrored.Outlined.CallMerge,
                    color = MaterialTheme.colorScheme.primary, // KMK: defaultActionButtonColor
                    onClick = onMergeClicked,
                )
            }
            // SY <--
        }
        // MIKO -->
    }
    // MIKO <--
}

@Composable
fun ExpandableMangaDescription(
    defaultExpandState: Boolean,
    description: String?,
    tagsProvider: () -> List<String>?,
    notes: String,
    onTagSearch: (String) -> Unit,
    onCopyTagToClipboard: (tag: String) -> Unit,
    onEditNotes: () -> Unit,
    // SY -->
    searchMetadataChips: SearchMetadataChips?,
    doSearch: (query: String, global: Boolean) -> Unit,
    // SY <--
    modifier: Modifier = Modifier,
    // MIKO -->
    localTags: List<String> = emptyList(),
    onAddTag: (() -> Unit)? = null,
    onRemoveLocalTag: ((String) -> Unit)? = null,
    onCopyTagToLocal: ((String) -> Unit)? = null,
    // MIKO <--
) {
    // KMK -->
    val uiPreferences = Injekt.get<UiPreferences>()
    val pureDarkMode = uiPreferences.themeDarkAmoled().get()
    // KMK <--
    Column(modifier = modifier) {
        val (expanded, onExpanded) = rememberSaveable {
            mutableStateOf(defaultExpandState)
        }
        val desc =
            description.takeIf { !it.isNullOrBlank() } ?: stringResource(MR.strings.description_placeholder)

        MangaSummary(
            description = desc,
            expanded = expanded,
            notes = notes,
            onEditNotesClicked = onEditNotes,
            modifier = Modifier
                .padding(top = 8.dp)
                .padding(horizontal = 16.dp)
                .clickableNoIndication { onExpanded(!expanded) },
        )
        val tags = tagsProvider()
        // MIKO --> the tag block also shows when the entry only has local tags, or none at all but
        // the user can add some.
        if (!tags.isNullOrEmpty() || localTags.isNotEmpty() || onAddTag != null) {
            // MIKO <--
            Box(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .padding(vertical = 12.dp)
                    .animateContentSize(animationSpec = spring())
                    .fillMaxWidth(),
            ) {
                var showMenu by remember { mutableStateOf(false) }
                var tagSelected by remember { mutableStateOf("") }
                // MIKO -->
                var tagSelectedIsLocal by remember { mutableStateOf(false) }
                // MIKO <--
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(text = stringResource(MR.strings.action_search)) },
                        onClick = {
                            onTagSearch(tagSelected)
                            showMenu = false
                        },
                    )
                    // SY -->
                    DropdownMenuItem(
                        text = { Text(text = stringResource(MR.strings.action_global_search)) },
                        onClick = {
                            doSearch(tagSelected, true)
                            showMenu = false
                        },
                    )
                    // SY <--
                    DropdownMenuItem(
                        text = { Text(text = stringResource(MR.strings.action_copy_to_clipboard)) },
                        onClick = {
                            onCopyTagToClipboard(tagSelected)
                            showMenu = false
                        },
                    )
                    // MIKO -->
                    if (onCopyTagToLocal != null &&
                        !tagSelectedIsLocal &&
                        localTags.none { it.equals(tagSelected, ignoreCase = true) }
                    ) {
                        DropdownMenuItem(
                            text = { Text(text = stringResource(MKMR.strings.tag_copy_from_source)) },
                            onClick = {
                                onCopyTagToLocal(tagSelected)
                                showMenu = false
                            },
                        )
                    }
                    if (onRemoveLocalTag != null && tagSelectedIsLocal) {
                        DropdownMenuItem(
                            text = { Text(text = stringResource(MKMR.strings.remove_tag)) },
                            onClick = {
                                onRemoveLocalTag(tagSelected)
                                showMenu = false
                            },
                        )
                    }
                    // MIKO <--
                }
                // MIKO -->
                val onRemoteTagClick: (String) -> Unit = {
                    tagSelected = it
                    tagSelectedIsLocal = false
                    showMenu = true
                }
                val onLocalTagClick: (String) -> Unit = {
                    tagSelected = it
                    tagSelectedIsLocal = true
                    showMenu = true
                }
                val hasRemoteTags = !tags.isNullOrEmpty() || searchMetadataChips != null
                val showSectionHeaders = hasRemoteTags && localTags.isNotEmpty()
                // MIKO <--
                if (expanded) {
                    // MIKO --> the remote/local sections are stacked, each with its own optional header
                    Column(
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
                    ) {
                        if (hasRemoteTags) {
                            if (showSectionHeaders) {
                                TagsSectionHeader(text = stringResource(MKMR.strings.remote_tags))
                            }
                            // SY -->
                            if (searchMetadataChips != null) {
                                NamespaceTags(
                                    tags = searchMetadataChips,
                                    onClick = /* MIKO */ onRemoteTagClick,
                                    // KMK -->
                                    pureDarkMode = pureDarkMode,
                                    // KMK <--
                                )
                            } else {
                                // SY <--
                                FlowRow(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
                                ) {
                                    tags.orEmpty().forEach {
                                        TagsChip(
                                            modifier = DefaultTagChipModifier,
                                            text = it,
                                            onClick = { onRemoteTagClick(it) },
                                            // KMK -->
                                            pureDarkMode = pureDarkMode,
                                            // KMK <--
                                        )
                                    }
                                }
                            }
                        }
                        if (localTags.isNotEmpty() || onAddTag != null) {
                            if (showSectionHeaders) {
                                TagsSectionHeader(text = stringResource(MKMR.strings.local_tags))
                            }
                            FlowRow(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
                            ) {
                                localTags.forEach {
                                    LocalTagChip(
                                        modifier = DefaultTagChipModifier,
                                        text = it,
                                        onClick = { onLocalTagClick(it) },
                                    )
                                }
                                if (onAddTag != null) {
                                    AddTagChip(modifier = DefaultTagChipModifier, onClick = onAddTag)
                                }
                            }
                        }
                    }
                    // MIKO <--
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = MaterialTheme.padding.medium),
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
                    ) {
                        items(items = tags.orEmpty()) {
                            TagsChip(
                                modifier = DefaultTagChipModifier,
                                text = it,
                                onClick = {
                                    /* MIKO */ onRemoteTagClick(it)
                                },
                                // KMK -->
                                pureDarkMode = pureDarkMode,
                                // KMK <--
                            )
                        }
                        // MIKO -->
                        items(items = localTags) {
                            LocalTagChip(
                                modifier = DefaultTagChipModifier,
                                text = it,
                                onClick = { onLocalTagClick(it) },
                            )
                        }
                        if (onAddTag != null) {
                            item {
                                AddTagChip(modifier = DefaultTagChipModifier, onClick = onAddTag)
                            }
                        }
                        // MIKO <--
                    }
                }
            }
        }
    }
}

// MIKO -->
/** Discreet caption separating the "source tags" and "my tags" chip groups. */
@Composable
private fun TagsSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .secondaryItemAlpha(),
    )
}

/** A user-defined tag: same size as [TagsChip] but tinted so it reads as "mine". */
@Composable
private fun LocalTagChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
        SuggestionChip(
            modifier = modifier,
            onClick = onClick,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Label,
                    contentDescription = null,
                    modifier = Modifier.size(TagChipIconSize),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            },
            label = {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            colors = SuggestionChipDefaults.suggestionChipColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            border = null,
        )
    }
}

/** Trailing "+" chip that opens the add-tag dialog. */
@Composable
private fun AddTagChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
        SuggestionChip(
            modifier = modifier,
            onClick = onClick,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(TagChipIconSize),
                )
            },
            label = {
                Text(
                    text = stringResource(MKMR.strings.local_tag_add),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
    }
}
// MIKO <--

@Composable
private fun MangaAndSourceTitlesLarge(
    appBarPadding: Dp,
    manga: Manga,
    sourceName: String,
    isStubSource: Boolean,
    // KMK -->
    isSourceIncognito: Boolean,
    // KMK <--
    onCoverClick: () -> Unit,
    doSearch: (query: String, global: Boolean) -> Unit,
    // KMK -->
    librarySearch: (query: String) -> Unit,
    onSourceClick: () -> Unit,
    onCoverLoaded: (DomainMangaCover) -> Unit,
    coverRatio: MutableFloatState,
    usePanoramaCover: Boolean = false,
    // KMK <--
    // MIKO -->
    sourceKind: SourceKind? = null,
    onSourceInfoClick: (() -> Unit)? = null,
    // MIKO <--
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = appBarPadding + 16.dp, end = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // KMK -->
        if (usePanoramaCover && coverRatio.floatValue <= RatioSwitchToPanorama) {
            MangaCover.Panorama(
                modifier = Modifier.fillMaxWidth(0.65f),
                data = ImageRequest.Builder(LocalContext.current)
                    .data(manga)
                    .crossfade(true)
                    .build(),
                contentDescription = stringResource(MR.strings.manga_cover),
                onClick = onCoverClick,
                // KMK -->
                onCoverLoaded = { mangaCover, result ->
                    val image = result.result.image
                    coverRatio.floatValue = image.height.toFloat() / image.width
                    onCoverLoaded(mangaCover)
                },
                // KMK <--
            )
        } else {
            // KMK <--
            MangaCover.Book(
                modifier = Modifier.fillMaxWidth(0.65f),
                data = ImageRequest.Builder(LocalContext.current)
                    .data(manga)
                    .crossfade(true)
                    .build(),
                contentDescription = stringResource(MR.strings.manga_cover),
                onClick = onCoverClick,
                // KMK -->
                onCoverLoaded = { mangaCover, result ->
                    val image = result.result.image
                    coverRatio.floatValue = image.height.toFloat() / image.width
                    onCoverLoaded(mangaCover)
                },
                // KMK <--
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        MangaContentInfo(
            title = manga.title,
            author = manga.author,
            artist = manga.artist,
            status = manga.status,
            sourceName = sourceName,
            isStubSource = isStubSource,
            // KMK -->
            isSourceIncognito = isSourceIncognito,
            // KMK <--
            doSearch = doSearch,
            textAlign = TextAlign.Center,
            // KMK -->
            librarySearch = librarySearch,
            onSourceClick = onSourceClick,
            // KMK <--
            // MIKO -->
            sourceKind = sourceKind,
            onSourceInfoClick = onSourceInfoClick,
            // MIKO <--
        )
    }
}

@Composable
private fun MangaAndSourceTitlesSmall(
    appBarPadding: Dp,
    manga: Manga,
    sourceName: String,
    isStubSource: Boolean,
    // KMK -->
    isSourceIncognito: Boolean,
    // KMK <--
    onCoverClick: () -> Unit,
    doSearch: (query: String, global: Boolean) -> Unit,
    // KMK -->
    librarySearch: (query: String) -> Unit,
    onSourceClick: () -> Unit,
    onCoverLoaded: (DomainMangaCover) -> Unit,
    coverRatio: MutableFloatState,
    usePanoramaCover: Boolean = false,
    topAlignCover: Boolean = false,
    // KMK <--
    // MIKO -->
    sourceKind: SourceKind? = null,
    onSourceInfoClick: (() -> Unit)? = null,
    // MIKO <--
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = appBarPadding + 16.dp, end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = if (topAlignCover) Alignment.Top else Alignment.CenterVertically,
    ) {
        // KMK -->
        if (usePanoramaCover && coverRatio.floatValue <= RatioSwitchToPanorama) {
            MangaCover.Panorama(
                modifier = Modifier
                    .sizeIn(maxHeight = 100.dp)
                    // KMK -->
                    .align(if (topAlignCover) Alignment.Top else Alignment.CenterVertically),
                // KMK <--
                data = ImageRequest.Builder(LocalContext.current)
                    .data(manga)
                    .crossfade(true)
                    .build(),
                contentDescription = stringResource(MR.strings.manga_cover),
                onClick = onCoverClick,
                // KMK -->
                onCoverLoaded = { mangaCover, result ->
                    val image = result.result.image
                    coverRatio.floatValue = image.height.toFloat() / image.width
                    onCoverLoaded(mangaCover)
                },
                // KMK <--
            )
        } else {
            // KMK <--
            MangaCover.Book(
                modifier = Modifier
                    .sizeIn(maxWidth = 100.dp)
                    // KMK -->
                    .align(if (topAlignCover) Alignment.Top else Alignment.CenterVertically),
                // KMK <--
                data = ImageRequest.Builder(LocalContext.current)
                    .data(manga)
                    .crossfade(true)
                    .build(),
                contentDescription = stringResource(MR.strings.manga_cover),
                onClick = onCoverClick,
                // KMK -->
                onCoverLoaded = { mangaCover, result ->
                    val image = result.result.image
                    coverRatio.floatValue = image.height.toFloat() / image.width
                    onCoverLoaded(mangaCover)
                },
                // KMK <--
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            MangaContentInfo(
                title = manga.title,
                author = manga.author,
                artist = manga.artist,
                status = manga.status,
                sourceName = sourceName,
                isStubSource = isStubSource,
                // KMK -->
                isSourceIncognito = isSourceIncognito,
                // KMK <--
                doSearch = doSearch,
                // KMK -->
                librarySearch = librarySearch,
                onSourceClick = onSourceClick,
                // KMK <--
                // MIKO -->
                sourceKind = sourceKind,
                onSourceInfoClick = onSourceInfoClick,
                // MIKO <--
            )
        }
    }
}

@Suppress("UnusedReceiverParameter")
@Composable
private fun ColumnScope.MangaContentInfo(
    title: String,
    author: String?,
    artist: String?,
    status: Long,
    sourceName: String,
    isStubSource: Boolean,
    // KMK -->
    isSourceIncognito: Boolean,
    // KMK <--
    doSearch: (query: String, global: Boolean) -> Unit,
    textAlign: TextAlign? = LocalTextStyle.current.textAlign,
    // KMK -->
    librarySearch: (query: String) -> Unit,
    onSourceClick: () -> Unit,
    // KMK <--
    // MIKO -->
    sourceKind: SourceKind? = null,
    onSourceInfoClick: (() -> Unit)? = null,
    // MIKO <--
) {
    val context = LocalContext.current
    // KMK -->
    var showMenu by remember { mutableStateOf(false) }
    var tagSelected by remember { mutableStateOf("") }
    DropdownMenu(
        expanded = showMenu,
        onDismissRequest = { showMenu = false },
    ) {
        DropdownMenuItem(
            text = { Text(text = stringResource(KMR.strings.action_library_search)) },
            onClick = {
                librarySearch(tagSelected)
                showMenu = false
            },
        )
        DropdownMenuItem(
            text = { Text(text = stringResource(MR.strings.action_global_search)) },
            onClick = {
                doSearch(tagSelected, true)
                showMenu = false
            },
        )
        DropdownMenuItem(
            text = { Text(text = stringResource(MR.strings.action_copy_to_clipboard)) },
            onClick = {
                context.copyToClipboard(
                    tagSelected,
                    tagSelected,
                )
                showMenu = false
            },
        )
    }
    // KMK <--
    Text(
        text = title.ifBlank { stringResource(MR.strings.unknown_title) },
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.clickableNoIndication(
            onLongClick = {
                if (title.isNotBlank()) {
                    // KMK -->
                    tagSelected = title
                    showMenu = true
                    // KMK <--
                }
            },
            onClick = { if (title.isNotBlank()) doSearch(title, true) },
        ),
        textAlign = textAlign,
    )

    Spacer(modifier = Modifier.height(2.dp))

    Row(
        modifier = Modifier.secondaryItemAlpha(),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.PersonOutline,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = author?.takeIf { it.isNotBlank() }
                ?: stringResource(MR.strings.unknown_author),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier
                .clickableNoIndication(
                    onLongClick = {
                        if (!author.isNullOrBlank()) {
                            // KMK -->
                            tagSelected = author
                            showMenu = true
                            // KMK <--
                        }
                    },
                    onClick = { if (!author.isNullOrBlank()) doSearch(author, true) },
                ),
            textAlign = textAlign,
        )
    }

    if (!artist.isNullOrBlank() && author != artist) {
        Row(
            modifier = Modifier.secondaryItemAlpha(),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Brush,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = artist,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier
                    .clickableNoIndication(
                        onLongClick = {
                            // KMK -->
                            tagSelected = artist
                            showMenu = true
                            // KMK <--
                        },
                        onClick = { doSearch(artist, true) },
                    ),
                textAlign = textAlign,
            )
        }
    }

    Spacer(modifier = Modifier.height(2.dp))

    Row(
        modifier = Modifier.secondaryItemAlpha(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = when (status) {
                SManga.ONGOING.toLong() -> Icons.Outlined.Schedule
                SManga.COMPLETED.toLong() -> Icons.Outlined.DoneAll
                SManga.LICENSED.toLong() -> Icons.Outlined.AttachMoney
                SManga.PUBLISHING_FINISHED.toLong() -> Icons.Outlined.Done
                SManga.CANCELLED.toLong() -> Icons.Outlined.Close
                SManga.ON_HIATUS.toLong() -> Icons.Outlined.Pause
                else -> Icons.Outlined.Block
            },
            contentDescription = null,
            modifier = Modifier
                .padding(end = 4.dp)
                .size(16.dp),
        )
        ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
            Text(
                text = when (status) {
                    SManga.ONGOING.toLong() -> stringResource(MR.strings.ongoing)
                    SManga.COMPLETED.toLong() -> stringResource(MR.strings.completed)
                    SManga.LICENSED.toLong() -> stringResource(MR.strings.licensed)
                    SManga.PUBLISHING_FINISHED.toLong() -> stringResource(MR.strings.publishing_finished)
                    SManga.CANCELLED.toLong() -> stringResource(MR.strings.cancelled)
                    SManga.ON_HIATUS.toLong() -> stringResource(MR.strings.on_hiatus)
                    else -> stringResource(MR.strings.unknown)
                },
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
            )
            // KMK -->
            if (isSourceIncognito) {
                DotSeparatorText()
                Icon(
                    painter = rememberVectorPainter(ImageVector.vectorResource(R.drawable.ic_glasses_with_hat_24dp)),
                    contentDescription = stringResource(MR.strings.pref_incognito_mode),
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(16.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            // KMK <--
            DotSeparatorText()
            if (isStubSource) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(16.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
            // MIKO -->
            if (sourceKind != null) {
                SourceKindBadge(
                    kind = sourceKind,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .then(
                            if (onSourceInfoClick != null) {
                                Modifier.clickableNoIndication(onClick = onSourceInfoClick)
                            } else {
                                Modifier
                            },
                        ),
                    compact = true,
                )
            }
            // MIKO <--
            Text(
                text = sourceName,
                modifier = Modifier.clickableNoIndication(
                    // KMK -->
                    onLongClick = {
                        tagSelected = sourceName
                        showMenu = true
                    },
                    onClick = {
                        onSourceClick()
                    },
                    // KMK <--
                ),
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun descriptionAnnotator(loadImages: Boolean, linkStyle: SpanStyle) = remember(loadImages, linkStyle) {
    markdownAnnotator(
        annotate = { content, child ->
            if (!loadImages && child.type == MarkdownElementTypes.IMAGE) {
                val inlineLink = child.findChildOfType(MarkdownElementTypes.INLINE_LINK)

                val url = inlineLink?.findChildOfType(MarkdownElementTypes.LINK_DESTINATION)
                    ?.getUnescapedTextInNode(content)
                    ?: inlineLink?.findChildOfType(MarkdownElementTypes.AUTOLINK)
                        ?.findChildOfType(MarkdownTokenTypes.AUTOLINK)
                        ?.getUnescapedTextInNode(content)
                    ?: return@markdownAnnotator false

                val textNode = inlineLink?.findChildOfType(MarkdownElementTypes.LINK_TITLE)
                    ?: inlineLink?.findChildOfType(MarkdownElementTypes.LINK_TEXT)
                val altText = textNode?.findChildOfType(MarkdownTokenTypes.TEXT)
                    ?.getUnescapedTextInNode(content).orEmpty()

                withLink(LinkAnnotation.Url(url = url)) {
                    pushStyle(linkStyle)
                    appendInlineContent(MARKDOWN_INLINE_IMAGE_TAG)
                    append(altText)
                    pop()
                }

                return@markdownAnnotator true
            }

            if (child.type in DISALLOWED_MARKDOWN_TYPES) {
                append(content.substring(child.startOffset, child.endOffset))
                return@markdownAnnotator true
            }

            false
        },
        config = markdownAnnotatorConfig(
            eolAsNewLine = true,
        ),
    )
}

@Composable
private fun MangaSummary(
    description: String,
    notes: String,
    expanded: Boolean,
    onEditNotesClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val preferences = remember { Injekt.get<UiPreferences>() }
    val loadImages = remember { preferences.imagesInDescription().get() }
    val animProgress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        label = "summary",
    )
    var infoHeight by remember { mutableIntStateOf(0) }
    Layout(
        modifier = modifier.clipToBounds(),
        contents = listOf(
            {
                // shrunk: calculate minimum size when shrunk
                Text(
                    // Shows at least 3 lines if no notes
                    // when there are notes show 6
                    text = if (notes.isBlank()) "\n\n" else "\n\n\n\n\n",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            {
                // actual: the actual displayed content
                Column(
                    modifier = Modifier.onSizeChanged { size ->
                        infoHeight = size.height
                    },
                ) {
                    MangaNotesSection(
                        content = notes,
                        expanded = expanded,
                        onEditNotes = onEditNotesClicked,
                    )
                    SelectionContainer {
                        MarkdownRender(
                            content = description,
                            modifier = Modifier.secondaryItemAlpha(),
                            annotator = descriptionAnnotator(
                                loadImages = loadImages,
                                linkStyle = getMarkdownLinkStyle().toSpanStyle(),
                            ),
                            loadImages = loadImages,
                        )
                    }
                }
            },
            {
                // scrim
                val colors = listOf(Color.Transparent, MaterialTheme.colorScheme.background)
                Box(
                    modifier = Modifier.background(Brush.verticalGradient(colors = colors)),
                    contentAlignment = Alignment.Center,
                ) {
                    val image = AnimatedImageVector.animatedVectorResource(R.drawable.anim_caret_down)
                    Icon(
                        painter = rememberAnimatedVectorPainter(image, !expanded),
                        contentDescription = stringResource(
                            if (expanded) MR.strings.manga_info_collapse else MR.strings.manga_info_expand,
                        ),
                        // KMK -->
                        tint = MaterialTheme.colorScheme.primary, // KMK: onBackground
                        // KMK <--
                        modifier = Modifier.background(Brush.radialGradient(colors = colors.asReversed())),
                    )
                }
            },
        ),
    ) { (shrunk, actual, scrim), constraints ->
        val shrunkHeight = shrunk.single()
            .measure(constraints)
            .height
        val heightDelta = infoHeight - shrunkHeight
        val scrimHeight = 24.dp.roundToPx()

        val actualPlaceable = actual.single()
            .measure(constraints)
        val scrimPlaceable = scrim.single()
            .measure(Constraints.fixed(width = constraints.maxWidth, height = scrimHeight))

        val currentHeight = shrunkHeight + ((heightDelta + scrimHeight) * animProgress).roundToInt()
        layout(constraints.maxWidth, currentHeight) {
            actualPlaceable.place(0, 0)

            val scrimY = currentHeight - scrimHeight
            scrimPlaceable.place(0, scrimY)
        }
    }
}

private val DefaultTagChipModifier = Modifier.padding(vertical = 4.dp)

// MIKO -->
/** Leading-icon size of the local/add tag chips (Material 3 chip icon size). */
private val TagChipIconSize = 18.dp
// MIKO <--

@Composable
private fun RowScope.MangaActionButton(
    title: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    // MIKO -->
    fontSize: TextUnit = ActionButtonFontSize,
    contentDescription: String? = null,
    enabled: Boolean = true,
    // MIKO <--
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.weight(1f)
            // MIKO -->
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            ),
        // MIKO <--
        onLongClick = onLongClick,
        // MIKO -->
        enabled = enabled,
        contentPadding = ActionButtonContentPadding,
        // MIKO <--
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.height(4.dp))
            // MIKO -->
            ActionButtonLabel(
                text = title,
                color = color,
                fontSize = fontSize,
                hideFromSemantics = contentDescription != null,
            )
            // MIKO <--
        }
    }
}

// MIKO -->
private val ActionButtonHorizontalPadding = 4.dp
private val ActionButtonContentPadding = PaddingValues(horizontal = ActionButtonHorizontalPadding, vertical = 8.dp)
private val ActionButtonFontSize = 12.sp
private val ActionButtonLineHeight = 16.sp

/** Room left on each side of the longest word so glyph overhang is never clipped. */
private val ActionButtonWordSafetyMargin = 3.dp

/**
 * One font size for every label of the action row: the largest size, up to [ActionButtonFontSize]
 * (scaled by the user's font scale), at which the longest word of every label fits its button on
 * one line. All buttons share the same weight, so they all get `rowWidth / titles.size`. Measured
 * again only when the labels, the row width, the text style or the density change.
 */
@Composable
private fun rememberActionRowFontSize(titles: List<String>, rowConstraints: Constraints): TextUnit {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val baseStyle = MaterialTheme.typography.labelLarge.copy(fontSize = ActionButtonFontSize)
    val rowWidthPx = rowConstraints.maxWidth
    val hasBoundedWidth = rowConstraints.hasBoundedWidth
    return remember(titles, rowWidthPx, hasBoundedWidth, baseStyle, density, textMeasurer) {
        if (titles.isEmpty() || !hasBoundedWidth) return@remember ActionButtonFontSize
        val reservedPx = with(density) {
            ((ActionButtonHorizontalPadding + ActionButtonWordSafetyMargin) * 2).toPx()
        }
        val fitPx = rowWidthPx.toFloat() / titles.size - reservedPx
        val longestWordPx = titles
            .flatMap { it.split(' ') }
            .maxOf { word -> textMeasurer.measure(word, baseStyle, softWrap = false, maxLines = 1).size.width }
        when {
            fitPx <= 0f || longestWordPx <= 0 -> ActionButtonFontSize
            longestWordPx <= fitPx -> ActionButtonFontSize
            else -> ActionButtonFontSize * (fitPx / longestWordPx)
        }
    }
}

/**
 * Label of a [MangaActionButton]: at most two lines, at the row-wide [fontSize] computed by
 * [rememberActionRowFontSize] so no word is broken. [minLines] = [maxLines] with a fixed line height
 * keeps the row the same height whatever the label, so the header does not jump when it changes.
 */
@Composable
private fun ActionButtonLabel(
    text: String,
    color: Color,
    fontSize: TextUnit,
    hideFromSemantics: Boolean,
) {
    Text(
        text = text,
        color = color,
        fontSize = fontSize,
        lineHeight = ActionButtonLineHeight,
        textAlign = TextAlign.Center,
        overflow = TextOverflow.Ellipsis,
        minLines = 2,
        maxLines = 2,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (hideFromSemantics) Modifier.clearAndSetSemantics {} else Modifier),
    )
}
// MIKO <--
