package eu.kanade.presentation.browse.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import eu.kanade.presentation.components.DropdownMenu
import kotlinx.collections.immutable.ImmutableList
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource

// MIKO -->
/**
 * F-07 (proposal §3.2 item 2): the Explore toolbar keeps two named icon actions (Global search,
 * Filter) and puts the rest here, as text: "Only 18+ sources" (a check), "Source groups" (opens
 * the preset menu in place) and "Sources display". The preset menu is the same
 * [SourcePresetDropdownMenu] the old toolbar icon opened.
 */
@Composable
fun SourcesOverflowMenu(
    nsfwOnly: Boolean,
    onToggleNsfwOnly: () -> Unit,
    presets: ImmutableList<String>,
    activePreset: String,
    onSelectPreset: (String) -> Unit,
    onClickManagePresets: () -> Unit,
    onClickDisplay: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var presetsExpanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menuExpanded = !menuExpanded }) {
            Icon(
                imageVector = Icons.Outlined.MoreVert,
                contentDescription = stringResource(MR.strings.action_menu_overflow_description),
            )
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            val checkedText = stringResource(MR.strings.selected)
            val uncheckedText = stringResource(MR.strings.not_selected)
            DropdownMenuItem(
                text = { Text(stringResource(MKMR.strings.sources_menu_nsfw_only)) },
                onClick = {
                    menuExpanded = false
                    onToggleNsfwOnly()
                },
                trailingIcon = { Checkbox(checked = nsfwOnly, onCheckedChange = null) },
                modifier = Modifier.semantics {
                    role = Role.Checkbox
                    stateDescription = if (nsfwOnly) checkedText else uncheckedText
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        if (activePreset.isEmpty()) {
                            stringResource(MKMR.strings.source_presets)
                        } else {
                            stringResource(MKMR.strings.sources_menu_presets_active, activePreset)
                        },
                    )
                },
                onClick = {
                    menuExpanded = false
                    presetsExpanded = true
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(MKMR.strings.sources_display_settings)) },
                onClick = {
                    menuExpanded = false
                    onClickDisplay()
                },
            )
        }
        SourcePresetDropdownMenu(
            expanded = presetsExpanded,
            onDismissRequest = { presetsExpanded = false },
            presets = presets,
            activePreset = activePreset,
            onSelectPreset = onSelectPreset,
            onClickManagePresets = onClickManagePresets,
        )
    }
}
// MIKO <--
