package eu.kanade.tachiyomi.ui.history

import android.content.Context
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import eu.kanade.core.preference.asState
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.NavTabId
import eu.kanade.domain.ui.model.resolveNavTabs
import eu.kanade.presentation.category.components.CategorySheet
import eu.kanade.presentation.category.components.toCategoryChecks
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.components.SourceVisibilityDialog
import eu.kanade.presentation.history.HistoryScreen
import eu.kanade.presentation.history.components.HistoryDeleteAllDialog
import eu.kanade.presentation.history.components.HistoryDeleteDialog
import eu.kanade.presentation.history.components.HistoryDeleteScopedDialog
import eu.kanade.presentation.history.components.HistoryFilterDialog
import eu.kanade.presentation.journal.ActionSnackbarEffect
import eu.kanade.presentation.manga.DuplicateMangaDialog
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.connections.discord.DiscordRPCService
import eu.kanade.tachiyomi.data.connections.discord.DiscordScreen
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import mihon.feature.migration.dialog.MigrateMangaDialog
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

data object HistoryTab : Tab {
    @Suppress("unused")
    private fun readResolve(): Any = HistoryTab

    private val snackbarHostState = SnackbarHostState()

    private val resumeLastChapterReadEvent = Channel<Unit>()

    override val options: TabOptions
        @Composable
        get() {
            val isSelected = LocalTabNavigator.current.current.key == key
            val image = AnimatedImageVector.animatedVectorResource(R.drawable.anim_history_enter)
            return TabOptions(
                index = 2u,
                title = stringResource(MR.strings.label_recent_manga),
                icon = rememberAnimatedVectorPainter(image, isSelected),
            )
        }

    override suspend fun onReselect(navigator: Navigator) {
        resumeLastChapterReadEvent.send(Unit)
    }

    // SY -->
    // MIKO: the SY switch alone no longer decides; the navigation preset does (only CUSTOM reads it)
    @Composable
    override fun isEnabled(): Boolean {
        val scope = rememberCoroutineScope()
        // MIKO -->
        val uiPreferences = remember { Injekt.get<UiPreferences>() }
        val preset by remember { uiPreferences.bottomNavPreset().asState(scope) }
        val showUpdates by remember { uiPreferences.showNavUpdates().asState(scope) }
        val showHistory by remember { uiPreferences.showNavHistory().asState(scope) }
        return NavTabId.HISTORY in resolveNavTabs(preset, showUpdates, showHistory)
        // MIKO <--
    }
    // SY <--

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val screenModel = rememberScreenModel { HistoryScreenModel() }
        // MIKO --> "Undo" for the adds of the selection bar (R1.5) and the journaled actions
        ActionSnackbarEffect(snackbarHostState)
        // MIKO <--
        val state by screenModel.state.collectAsState()
        // KMK -->
        val settingsScreenModel = rememberScreenModel { HistorySettingsScreenModel() }
        val usePanoramaCover by settingsScreenModel.historyPreferences.usePanoramaCover().collectAsState()
        // KMK <--
        // MIKO -->
        val sourcePreferences = remember { Injekt.get<SourcePreferences>() }
        val sourceHidePresets by sourcePreferences.sourceHidePresets().collectAsState()
        // MIKO <--

        HistoryScreen(
            state = state,
            snackbarHostState = snackbarHostState,
            onSearchQueryChange = screenModel::updateSearchQuery,
            onClickCover = { navigator.push(MangaScreen(it)) },
            onClickResume = screenModel::getNextChapterForManga,
            onDialogChange = screenModel::setDialog,
            onClickFavorite = screenModel::addFavorite,
            // KMK -->
            toggleSelectionMode = screenModel::toggleSelectionMode,
            onSelectAll = screenModel::toggleAllSelection,
            onInvertSelection = screenModel::invertSelection,
            onHistorySelected = screenModel::toggleSelection,
            onFilterClicked = screenModel::showFilterDialog,
            hasActiveFilters = state.hasActiveFilters,
            usePanoramaCover = usePanoramaCover,
            // KMK <--
            // MIKO -->
            onClearScope = screenModel::disableCategoryScope,
            onDeleteScopedClicked = screenModel::showDeleteScopedDialog,
            onSourceVisibilityClicked = screenModel::showSourceVisibilityDialog,
            onAddSelectionToLibrary = screenModel::addSelectionToLibrary,
            // MIKO <--
        )

        val onDismissRequest = { screenModel.setDialog(null) }
        when (val dialog = state.dialog) {
            is HistoryScreenModel.Dialog.Delete -> {
                HistoryDeleteDialog(
                    onDismissRequest = onDismissRequest,
                    onDelete = { all ->
                        // KMK -->
                        if (all) {
                            screenModel.removeAllFromHistory(dialog.histories)
                        } else {
                            screenModel.removeFromHistory(dialog.histories)
                        }
                        // KMK <--
                    },
                )
            }
            is HistoryScreenModel.Dialog.DeleteAll -> {
                HistoryDeleteAllDialog(
                    onDismissRequest = onDismissRequest,
                    onDelete = screenModel::removeAllHistory,
                )
            }
            is HistoryScreenModel.Dialog.DuplicateManga -> {
                DuplicateMangaDialog(
                    duplicates = dialog.duplicates,
                    onDismissRequest = onDismissRequest,
                    onConfirm = { screenModel.addFavorite(dialog.manga) },
                    onOpenManga = { navigator.push(MangaScreen(it.id)) },
                    onMigrate = { screenModel.showMigrateDialog(dialog.manga, it) },
                    // KMK -->
                    targetManga = dialog.manga,
                    // KMK <--
                )
            }
            is HistoryScreenModel.Dialog.ChangeCategory -> {
                // MIKO --> Batch J: the category sheet (mockup 04) instead of the "Set categories" dialog
                CategorySheet(
                    title = stringResource(MKMR.strings.category_sheet_title_add_one, dialog.manga.title),
                    initial = dialog.initialSelection.toCategoryChecks(),
                    confirmLabel = stringResource(MR.strings.action_add),
                    onDismissRequest = onDismissRequest,
                    onConfirm = { assignment -> screenModel.addToLibrary(listOf(dialog.manga), assignment) },
                    offerAlwaysUse = true,
                    preselectLastUsed = true,
                )
                // MIKO <--
            }
            is HistoryScreenModel.Dialog.Migrate -> {
                MigrateMangaDialog(
                    current = dialog.current,
                    target = dialog.target,
                    // Initiated from the context of [dialog.target] so we show [dialog.current].
                    onClickTitle = { navigator.push(MangaScreen(dialog.current.id)) },
                    onDismissRequest = onDismissRequest,
                )
            }
            // KMK -->
            is HistoryScreenModel.Dialog.FilterSheet -> {
                HistoryFilterDialog(
                    onDismissRequest = onDismissRequest,
                    screenModel = settingsScreenModel,
                )
            }
            // KMK <--
            // MIKO -->
            is HistoryScreenModel.Dialog.DeleteScoped -> {
                val scopeCategory = state.scopeCategory
                HistoryDeleteScopedDialog(
                    scopeName = if (scopeCategory != null) scopeCategory.visualName else null,
                    onDeleteEverything = screenModel::removeAllHistory,
                    onDeleteShown = screenModel::removeShownFromHistory,
                    onDismissRequest = onDismissRequest,
                )
            }
            is HistoryScreenModel.Dialog.SourceVisibility -> {
                SourceVisibilityDialog(
                    rows = dialog.rows,
                    hiddenSourceIds = state.hiddenSourceIds,
                    presets = sourceHidePresets.presets.toImmutableList(),
                    onDismissRequest = onDismissRequest,
                    onConfirm = screenModel::setHiddenSources,
                    onSavePreset = screenModel::saveSourceHidePreset,
                    onDeletePreset = screenModel::deleteSourceHidePreset,
                )
            }
            // R1.5: "Add to library" of the selection, when the categories must be asked
            is HistoryScreenModel.Dialog.AddToLibrarySheet -> {
                val single = dialog.mangas.singleOrNull()
                CategorySheet(
                    title = if (single != null) {
                        stringResource(MKMR.strings.category_sheet_title_add_one, single.title)
                    } else {
                        pluralStringResource(
                            MKMR.plurals.category_sheet_title_add,
                            dialog.mangas.size,
                            dialog.mangas.size,
                        )
                    },
                    initial = emptyMap(),
                    confirmLabel = stringResource(MR.strings.action_add),
                    onDismissRequest = onDismissRequest,
                    onConfirm = { assignment -> screenModel.addToLibrary(dialog.mangas, assignment) },
                    offerAlwaysUse = true,
                    preselectLastUsed = true,
                )
            }
            // MIKO <--
            null -> {}
        }

        // MIKO --> R1.5: the selection bar replaces the navigation bar while selecting, as in Library
        LaunchedEffect(state.selectionMode) {
            HomeScreen.showBottomNav(!state.selectionMode)
        }
        // MIKO <--

        // KMK -->
        LaunchedEffect(state.isLoading) {
            if (!state.isLoading) {
                // KMK <--
                (context as? MainActivity)?.ready = true

                // AM (DISCORD) -->
                with(DiscordRPCService) {
                    discordScope.launchIO { setScreen(context, DiscordScreen.HISTORY) }
                }
                // <-- AM (DISCORD)
            }
        }

        LaunchedEffect(Unit) {
            screenModel.events.collectLatest { e ->
                when (e) {
                    HistoryScreenModel.Event.InternalError ->
                        snackbarHostState.showSnackbar(context.stringResource(MR.strings.internal_error))
                    HistoryScreenModel.Event.HistoryCleared ->
                        snackbarHostState.showSnackbar(context.stringResource(MR.strings.clear_history_completed))
                    is HistoryScreenModel.Event.OpenChapter -> openChapter(context, e.chapter)
                }
            }
        }

        LaunchedEffect(Unit) {
            resumeLastChapterReadEvent.receiveAsFlow().collectLatest {
                openChapter(context, screenModel.getNextChapter())
            }
        }
    }

    private suspend fun openChapter(context: Context, chapter: Chapter?) {
        if (chapter != null) {
            val intent = ReaderActivity.newIntent(context, chapter.mangaId, chapter.id)
            context.startActivity(intent)
        } else {
            snackbarHostState.showSnackbar(context.stringResource(MR.strings.no_next_chapter))
        }
    }
}
