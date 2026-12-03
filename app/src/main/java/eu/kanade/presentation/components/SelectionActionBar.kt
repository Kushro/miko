package eu.kanade.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.selection.SelectionActionId
import eu.kanade.domain.selection.planActions
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * MIKO — one action of a [SelectionActionBar]. [menu], when set, is a dropdown the action opens
 * instead of acting at once (e.g. the library's "Download" amounts); it receives whether it is
 * expanded and how to close it.
 */
@Immutable
data class SelectionAction(
    val id: SelectionActionId,
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val menu: (@Composable (expanded: Boolean, onDismissRequest: () -> Unit) -> Unit)? = null,
)

/** Height of the bar without the navigation bar inset; lists reserve it as bottom padding. */
val SelectionActionBarHeight = 80.dp

/**
 * MIKO — R1.5: the docked bottom bar of every selection (proposal 2.3.4). Every action shows an
 * icon and a label, each at least 64×48 dp; at most [preferredVisible] (4, or 3 when the font scale
 * is above 1.15) are visible and the rest go under "More". With nothing selected every action is
 * disabled. With [primaryAsFab] the first action is an extended FAB at the end of the bar, as the
 * catalog surfaces use it.
 *
 * Replaces `MangaBottomActionMenu`/`LibraryBottomActionMenu`/`BulkSelectionToolbar` at the call
 * sites; those stay untouched upstream code (see docs/features/library, "Merge checklist").
 */
@Composable
fun SelectionActionBar(
    visible: Boolean,
    selectedCount: Int,
    actions: List<SelectionAction>,
    preferredVisible: Int,
    modifier: Modifier = Modifier,
    primaryAsFab: Boolean = false,
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(expandFrom = Alignment.Bottom),
        exit = shrinkVertically(shrinkTowards = Alignment.Bottom),
    ) {
        val fontScale = LocalDensity.current.fontScale
        val plan = remember(actions, preferredVisible, fontScale) {
            planActions(actions, preferredVisible, fontScale)
        }
        val enabled = selectedCount > 0
        val fab = plan.visible.firstOrNull()?.takeIf { primaryAsFab }
        val inBar = if (fab != null) plan.visible.drop(1) else plan.visible

        Surface(
            modifier = modifier,
            shape = MaterialTheme.shapes.large.copy(bottomEnd = ZeroCornerSize, bottomStart = ZeroCornerSize),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                    .fillMaxWidth()
                    .height(SelectionActionBarHeight)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                inBar.forEach { action ->
                    BarAction(action = action, enabled = enabled && action.enabled)
                }
                if (plan.overflow.isNotEmpty()) {
                    MoreAction(overflow = plan.overflow, enabled = enabled)
                }
                if (fab != null) {
                    val fabEnabled = enabled && fab.enabled
                    ExtendedFloatingActionButton(
                        text = { Text(text = fab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        icon = { Icon(imageVector = fab.icon, contentDescription = null) },
                        onClick = { if (fabEnabled) fab.onClick() },
                        modifier = Modifier
                            .weight(2f, fill = false)
                            .alpha(if (fabEnabled) 1f else DISABLED_ALPHA),
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.BarAction(action: SelectionAction, enabled: Boolean) {
    var menuExpanded by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .weight(1f)
            .sizeIn(minWidth = 64.dp, minHeight = 48.dp)
            .fillMaxHeight(),
        contentAlignment = Alignment.Center,
    ) {
        ActionCell(
            label = action.label,
            icon = action.icon,
            enabled = enabled,
            onClick = {
                if (action.menu != null) menuExpanded = true else action.onClick()
            },
        )
        action.menu?.invoke(menuExpanded) { menuExpanded = false }
    }
}

@Composable
private fun RowScope.MoreAction(overflow: List<SelectionAction>, enabled: Boolean) {
    var expanded by remember { mutableStateOf(false) }
    // An overflow action with its own menu opens it anchored here, once "More" is closed.
    var openedMenu by remember { mutableStateOf<SelectionActionId?>(null) }
    Box(
        modifier = Modifier
            .weight(1f)
            .sizeIn(minWidth = 64.dp, minHeight = 48.dp)
            .fillMaxHeight(),
        contentAlignment = Alignment.Center,
    ) {
        ActionCell(
            label = stringResource(MR.strings.label_more),
            icon = Icons.Outlined.MoreVert,
            enabled = enabled,
            onClick = { expanded = true },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            overflow.forEach { action ->
                DropdownMenuItem(
                    text = { Text(text = action.label) },
                    leadingIcon = { Icon(imageVector = action.icon, contentDescription = null) },
                    enabled = action.enabled,
                    onClick = {
                        expanded = false
                        if (action.menu != null) openedMenu = action.id else action.onClick()
                    },
                )
            }
        }
        overflow.forEach { action ->
            action.menu?.invoke(openedMenu == action.id) { openedMenu = null }
        }
    }
}

@Composable
private fun ActionCell(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minWidth = 64.dp, minHeight = 48.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // The label below names the action; the icon is decorative.
        Icon(imageVector = icon, contentDescription = null)
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/**
 * MIKO — R1.4: the contextual top bar of a selection (proposal 2.3.3): "✕", "15 selected" with an
 * optional supporting line, the "Select all" icon (the one icon-only action, with tooltip and
 * accessible name) and "Invert selection" as text in the overflow menu.
 */
@Composable
fun SelectionTopBar(
    selectedCount: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    isRunning: Boolean = false,
) {
    val selectAllTitle = stringResource(MR.strings.action_select_all)
    val invertTitle = stringResource(MKMR.strings.selection_invert)
    AppBar(
        modifier = modifier,
        titleContent = {
            AppBarTitle(
                title = pluralStringResource(MKMR.plurals.selection_count, selectedCount, selectedCount),
                subtitle = supportingText,
            )
        },
        actions = {
            if (isRunning) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .size(24.dp),
                    strokeWidth = 2.dp,
                )
            }
            AppBarActions(
                persistentListOf(
                    AppBar.Action(
                        title = selectAllTitle,
                        icon = Icons.Outlined.SelectAll,
                        onClick = onSelectAll,
                    ),
                    AppBar.OverflowAction(
                        title = invertTitle,
                        onClick = onInvertSelection,
                    ),
                ),
            )
        },
        isActionMode = true,
        onCancelActionMode = onClose,
    )
}

private const val DISABLED_ALPHA = 0.38f
