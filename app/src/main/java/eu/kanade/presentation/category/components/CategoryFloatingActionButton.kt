package eu.kanade.presentation.category.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import eu.kanade.presentation.components.LabeledExtendedFloatingActionButton
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.shouldExpandFAB

@Composable
fun CategoryFloatingActionButton(
    lazyListState: LazyListState,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier,
    // MIKO --> R4.6: screens that create something specific say what ("New group").
    text: String = stringResource(MR.strings.action_add),
    // MIKO <--
) {
    // MIKO -->
    LabeledExtendedFloatingActionButton(
        text = text,
        icon = Icons.Outlined.Add,
        // MIKO <--
        onClick = onCreate,
        expanded = lazyListState.shouldExpandFAB(),
        modifier = modifier,
    )
}
