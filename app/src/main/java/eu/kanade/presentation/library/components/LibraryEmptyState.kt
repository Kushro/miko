package eu.kanade.presentation.library.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import eu.kanade.presentation.more.onboarding.GETTING_STARTED_URL
import eu.kanade.tachiyomi.ui.home.HomeScreen
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyState
import tachiyomi.presentation.core.screens.EmptyStateAction

// MIKO --> R4.2: the empty library offers a way forward (C1-40, LIB-01). "Explore sources" is the
// main action; the getting-started guide stays as the secondary one it always was.
@Composable
fun LibraryEmptyState(modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    EmptyState(
        message = stringResource(MR.strings.information_empty_library),
        cause = stringResource(MKMR.strings.library_empty_cause),
        modifier = modifier,
        primaryAction = EmptyStateAction(
            label = stringResource(MKMR.strings.library_empty_browse),
            icon = Icons.Outlined.Explore,
            onClick = { scope.launch { HomeScreen.openTab(HomeScreen.Tab.Browse()) } },
        ),
        secondaryActions = persistentListOf(
            EmptyStateAction(
                label = stringResource(MR.strings.getting_started_guide),
                icon = Icons.AutoMirrored.Outlined.HelpOutline,
                onClick = { uriHandler.openUri(GETTING_STARTED_URL) },
            ),
        ),
    )
}
// MIKO <--
