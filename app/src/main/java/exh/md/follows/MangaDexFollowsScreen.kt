package exh.md.follows

import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.core.util.ifSourcesLoaded
import eu.kanade.domain.source.catalog.withLibraryState
import eu.kanade.presentation.browse.BrowseSourceContent
import eu.kanade.presentation.browse.components.BrowseSourceSimpleToolbar
import eu.kanade.presentation.browse.components.BulkFavoriteDialogs
import eu.kanade.presentation.browse.components.CatalogSelectionActionBar
import eu.kanade.presentation.browse.components.CatalogSelectionTopBar
import eu.kanade.presentation.browse.components.RemoveMangaDialog
import eu.kanade.presentation.category.components.CategorySheet
import eu.kanade.presentation.category.components.toCategoryChecks
import eu.kanade.presentation.journal.ActionSnackbarEffect
import eu.kanade.presentation.manga.DuplicateMangaDialog
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.browse.BulkFavoriteScreenModel
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceScreenModel
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import mihon.feature.migration.dialog.MigrateMangaDialog
import mihon.presentation.core.util.collectAsLazyPagingItems
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen

class MangaDexFollowsScreen(private val sourceId: Long) : Screen() {

    @Composable
    override fun Content() {
        if (!ifSourcesLoaded()) {
            LoadingScreen()
            return
        }

        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current
        val screenModel = rememberScreenModel { MangaDexFollowsScreenModel(sourceId) }
        val state by screenModel.state.collectAsState()

        // KMK -->
        val bulkFavoriteScreenModel = rememberScreenModel { BulkFavoriteScreenModel() }
        val bulkFavoriteState by bulkFavoriteScreenModel.state.collectAsState()

        BackHandler(enabled = bulkFavoriteState.selectionMode) {
            bulkFavoriteScreenModel.backHandler()
        }
        // KMK <--

        val snackbarHostState = remember { SnackbarHostState() }
        // MIKO --> R1.2
        ActionSnackbarEffect(snackbarHostState)
        // MIKO <--

        // KMK -->
        val mangaList = screenModel.mangaPagerFlowFlow.collectAsLazyPagingItems()
        // KMK <--
        // MIKO --> R1.7: "in library" is read from one set, never from the page snapshots
        val favoriteIds by screenModel.favoriteIds.collectAsState()
        LaunchedEffect(favoriteIds) { bulkFavoriteScreenModel.syncLibraryState(favoriteIds) }
        // MIKO <--
        Scaffold(
            topBar = { scrollBehavior ->
                // KMK -->
                if (bulkFavoriteState.selectionMode) {
                    // MIKO --> R1.4: contextual top bar; the actions moved to the bottom bar
                    CatalogSelectionTopBar(
                        bulkFavoriteScreenModel = bulkFavoriteScreenModel,
                        state = bulkFavoriteState,
                        visibleMangas = {
                            mangaList.itemSnapshotList.items.map { it.first }
                                .withLibraryState(screenModel.favoriteIds.value)
                        },
                    )
                    // MIKO <--
                } else {
                    // KMK <--
                    BrowseSourceSimpleToolbar(
                        title = stringResource(SYMR.strings.mangadex_follows),
                        displayMode = screenModel.displayMode,
                        onDisplayModeChange = { screenModel.displayMode = it },
                        navigateUp = navigator::pop,
                        scrollBehavior = scrollBehavior,
                        // KMK -->
                        toggleSelectionMode = bulkFavoriteScreenModel::toggleSelectionMode,
                        isRunning = bulkFavoriteState.isRunning,
                        // KMK <--
                    )
                }
            },
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState)
            },
            // MIKO --> R1.5
            bottomBar = { CatalogSelectionActionBar(bulkFavoriteScreenModel, bulkFavoriteState) },
            // MIKO <--
        ) { paddingValues ->
            BrowseSourceContent(
                source = screenModel.source,
                mangaList = mangaList,
                columns = screenModel.getColumnsPreference(LocalConfiguration.current.orientation),
                // SY -->
                ehentaiBrowseDisplayMode = screenModel.ehentaiBrowseDisplayMode,
                // SY <--
                displayMode = screenModel.displayMode,
                snackbarHostState = snackbarHostState,
                contentPadding = paddingValues,
                onWebViewClick = null,
                onHelpClick = null,
                onLocalSourceHelpClick = null,
                onMangaClick = { manga ->
                    // KMK -->
                    if (bulkFavoriteState.selectionMode) {
                        bulkFavoriteScreenModel.toggleSelection(manga)
                    } else {
                        // KMK <--
                        navigator.push(MangaScreen(manga.id, true))
                    }
                },
                onMangaLongClick = { manga ->
                    // MIKO --> R1.4: long-press selects (a second one takes the range); with
                    // "Quick add" it adds or removes as before
                    bulkFavoriteScreenModel.onCatalogLongPress(
                        manga = manga,
                        ordered = {
                            mangaList.itemSnapshotList.items.map { it.first }
                                .withLibraryState(screenModel.favoriteIds.value)
                        },
                        haptic = haptic,
                        quickAdd = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            // MIKO <--
                            scope.launchIO {
                                val duplicates = screenModel.getDuplicateLibraryManga(manga)
                                when {
                                    // MIKO --> R1.7: the set, not a snapshot that may predate an add
                                    screenModel.isInLibraryNow(manga) -> screenModel.setDialog(
                                        BrowseSourceScreenModel.Dialog.RemoveManga(manga),
                                    )
                                    // MIKO <--
                                    duplicates.isNotEmpty() -> screenModel.setDialog(
                                        BrowseSourceScreenModel.Dialog.AddDuplicateManga(manga, duplicates),
                                    )
                                    else -> screenModel.addFavorite(manga)
                                }
                            }
                            // MIKO -->
                        },
                    )
                    // MIKO <--
                },
                // KMK -->
                selection = bulkFavoriteState.selection,
                // KMK <--
                // MIKO --> R1.7
                favoriteIds = favoriteIds,
                // MIKO <--
            )
        }

        val onDismissRequest = { screenModel.setDialog(null) }
        when (val dialog = state.dialog) {
            is BrowseSourceScreenModel.Dialog.AddDuplicateManga -> {
                DuplicateMangaDialog(
                    duplicates = dialog.duplicates,
                    onDismissRequest = onDismissRequest,
                    onConfirm = { screenModel.addFavorite(dialog.manga) },
                    onOpenManga = { navigator.push(MangaScreen(it.id)) },
                    // KMK -->
                    targetManga = dialog.manga,
                    onMigrate = { screenModel.setDialog(BrowseSourceScreenModel.Dialog.Migrate(dialog.manga, it)) },
                    // KMK <--
                )
            }
            // KMK -->
            is BrowseSourceScreenModel.Dialog.Migrate -> {
                MigrateMangaDialog(
                    current = dialog.current,
                    target = dialog.target,
                    // Initiated from the context of [dialog.target] so we show [dialog.current].
                    onClickTitle = { navigator.push(MangaScreen(dialog.current.id)) },
                    onDismissRequest = onDismissRequest,
                )
            }
            // KMK <--
            is BrowseSourceScreenModel.Dialog.RemoveManga -> {
                RemoveMangaDialog(
                    onDismissRequest = onDismissRequest,
                    onConfirm = {
                        screenModel.changeMangaFavorite(dialog.manga)
                    },
                    mangaToRemove = dialog.manga,
                )
            }
            is BrowseSourceScreenModel.Dialog.ChangeMangaCategory -> {
                // MIKO --> Batch J: the category sheet (mockup 04), as in BrowseSourceScreen
                CategorySheet(
                    title = stringResource(MKMR.strings.category_sheet_title_add_one, dialog.manga.title),
                    initial = dialog.initialSelection.toCategoryChecks(),
                    confirmLabel = stringResource(MR.strings.action_add),
                    onDismissRequest = onDismissRequest,
                    onConfirm = { assignment ->
                        screenModel.addToLibraryJournaled(dialog.manga, assignment.resolve(emptyList()))
                    },
                    offerAlwaysUse = true,
                    preselectLastUsed = true,
                )
                // MIKO <--
            }
            else -> {}
        }

        // KMK -->
        // Bulk-favorite actions only
        BulkFavoriteDialogs(
            bulkFavoriteScreenModel = bulkFavoriteScreenModel,
            dialog = bulkFavoriteState.dialog,
        )
        // KMK <--
    }
}
