package eu.kanade.tachiyomi.ui.manga

import android.content.res.Configuration
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.core.preference.asState
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.browse.RelatedMangasContent
import eu.kanade.presentation.browse.components.BrowseSourceSimpleToolbar
import eu.kanade.presentation.browse.components.CatalogSelectionActionBar
import eu.kanade.presentation.browse.components.CatalogSelectionTopBar
import eu.kanade.presentation.journal.ActionSnackbarEffect
import eu.kanade.tachiyomi.ui.browse.BulkFavoriteScreenModel
import eu.kanade.tachiyomi.ui.browse.source.SourcesScreen
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.webview.WebViewActivity
import exh.recs.sources.RECOMMENDS_SOURCE
import kotlinx.coroutines.CoroutineScope
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.model.Manga
import tachiyomi.presentation.core.components.material.Scaffold
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

@Composable
fun RelatedMangasScreen(
    screenModel: MangaScreenModel,
    bulkFavoriteScreenModel: BulkFavoriteScreenModel,
    navigateUp: () -> Unit,
    navigator: Navigator,
    scope: CoroutineScope,
    successState: MangaScreenModel.State.Success,
) {
    val sourcePreferences: SourcePreferences = Injekt.get()
    var displayMode by sourcePreferences.sourceDisplayMode().asState(scope)

    val bulkFavoriteState by bulkFavoriteScreenModel.state.collectAsState()

    val haptic = LocalHapticFeedback.current
    // MIKO -->
    val context = LocalContext.current
    // MIKO <--

    val snackbarHostState = remember { SnackbarHostState() }
    // MIKO --> R1.2
    ActionSnackbarEffect(snackbarHostState)
    // MIKO <--

    Scaffold(
        topBar = { scrollBehavior ->
            if (bulkFavoriteState.selectionMode) {
                // MIKO --> R1.4: contextual top bar; the actions moved to the bottom bar
                CatalogSelectionTopBar(
                    bulkFavoriteScreenModel = bulkFavoriteScreenModel,
                    state = bulkFavoriteState,
                    visibleMangas = { selectableRelated(successState) },
                )
                // MIKO <--
            } else {
                BrowseSourceSimpleToolbar(
                    navigateUp = navigateUp,
                    title = successState.manga.title,
                    displayMode = displayMode,
                    onDisplayModeChange = { displayMode = it },
                    scrollBehavior = scrollBehavior,
                    toggleSelectionMode = bulkFavoriteScreenModel::toggleSelectionMode,
                    isRunning = bulkFavoriteState.isRunning,
                )
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        // MIKO --> R1.5
        bottomBar = { CatalogSelectionActionBar(bulkFavoriteScreenModel, bulkFavoriteState) },
        // MIKO <--
    ) { paddingValues ->
        RelatedMangasContent(
            relatedMangas = successState.relatedMangasSorted,
            getMangaState = { manga -> screenModel.getManga(initialManga = manga) },
            columns = getColumnsPreference(LocalConfiguration.current.orientation),
            displayMode = displayMode,
            contentPadding = paddingValues,
            // MIKO --> external suggestions (AniList/MAL) carry no local id and are never
            // selectable/favoritable in bulk; tapping opens the smart search, long-press opens the
            // tracker page — same pattern as exh/recs/RecommendsScreen.kt.
            onMangaClick = { manga ->
                when {
                    manga.source == RECOMMENDS_SOURCE ->
                        navigator.push(SourcesScreen(SourcesScreen.SmartSearchConfig(manga.ogTitle)))
                    bulkFavoriteState.selectionMode -> bulkFavoriteScreenModel.toggleSelection(manga)
                    else -> navigator.push(MangaScreen(manga.id, true))
                }
            },
            onMangaLongClick = { manga ->
                when {
                    manga.source == RECOMMENDS_SOURCE ->
                        WebViewActivity.newIntent(context, manga.url, title = manga.title).let(context::startActivity)
                    // R1.4: long-press selects, a second one takes the range
                    else -> bulkFavoriteScreenModel.onCatalogLongPress(
                        manga = manga,
                        ordered = { selectableRelated(successState) },
                        haptic = haptic,
                    )
                }
            },
            // MIKO <--
            onKeywordClick = { query ->
                navigator.push(BrowseSourceScreen(successState.source.id, query))
            },
            onKeywordLongClick = { query ->
                navigator.push(GlobalSearchScreen(query))
            },
            selection = bulkFavoriteState.selection,
        )
    }
}

// MIKO --> R1.4: the titles that can be selected, in screen order (external suggestions cannot)
internal fun selectableRelated(successState: MangaScreenModel.State.Success): List<Manga> =
    successState.relatedMangasSorted.orEmpty()
        .filterIsInstance<RelatedManga.Success>()
        .flatMap { it.mangaList }
        .filter { it.source != RECOMMENDS_SOURCE }
// MIKO <--

private fun getColumnsPreference(orientation: Int): GridCells {
    val libraryPreferences: LibraryPreferences = Injekt.get()

    val isLandscape = orientation == Configuration.ORIENTATION_LANDSCAPE
    val columns = if (isLandscape) {
        libraryPreferences.landscapeColumns()
    } else {
        libraryPreferences.portraitColumns()
    }.get()
    return if (columns == 0) GridCells.Adaptive(128.dp) else GridCells.Fixed(columns)
}
