package eu.kanade.tachiyomi.ui.manga

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.materialkolor.ktx.blend
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeEffect
import dev.icerock.moko.resources.StringResource
import eu.kanade.core.util.ifSourcesLoaded
import eu.kanade.domain.manga.model.hasCustomCover
import eu.kanade.domain.manga.model.toSManga
import eu.kanade.domain.selection.CategoryCheck
import eu.kanade.domain.source.model.SourceFeature
import eu.kanade.domain.source.model.kind
import eu.kanade.domain.source.service.SourceCapabilitiesCache
import eu.kanade.presentation.browse.components.BulkFavoriteDialogs
import eu.kanade.presentation.browse.components.SourceInfoDialog
import eu.kanade.presentation.category.components.CategorySheet
import eu.kanade.presentation.category.components.toCategoryChecks
import eu.kanade.presentation.components.NavigatorAdaptiveSheet
import eu.kanade.presentation.journal.ActionSnackbarEffect
import eu.kanade.presentation.manga.ChapterSettingsDialog
import eu.kanade.presentation.manga.DuplicateMangaDialog
import eu.kanade.presentation.manga.EditCoverAction
import eu.kanade.presentation.manga.MangaScreen
import eu.kanade.presentation.manga.components.AddTagDialog
import eu.kanade.presentation.manga.components.ChapterBookmarkTypeDialog
import eu.kanade.presentation.manga.components.ClearMangaDialog
import eu.kanade.presentation.manga.components.DeleteChaptersDialog
import eu.kanade.presentation.manga.components.EnhanceCoverChoiceDialog
import eu.kanade.presentation.manga.components.EnhanceCoverProgressDialog
import eu.kanade.presentation.manga.components.EnhanceCoverResultDialog
import eu.kanade.presentation.manga.components.MangaCoverDialog
import eu.kanade.presentation.manga.components.RedownloadCoverConfirmDialog
import eu.kanade.presentation.manga.components.ScanlatorFilterDialog
import eu.kanade.presentation.manga.components.SetIntervalDialog
import eu.kanade.presentation.manga.components.TrackerSignInDialog
import eu.kanade.presentation.more.settings.screen.SettingsEhScreen
import eu.kanade.presentation.theme.TachiyomiTheme
import eu.kanade.presentation.util.AssistContentScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.source.ConfigurableSource
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.isLocalOrStub
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.browse.BulkFavoriteScreenModel
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionsScreen
import eu.kanade.tachiyomi.ui.browse.extension.details.SourcePreferencesScreen
import eu.kanade.tachiyomi.ui.browse.source.SourcesScreen
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceScreen
import eu.kanade.tachiyomi.ui.browse.source.feed.SourceFeedScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.deeplink.MikoEntryLink
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.manga.comments.SourceCommentsScreen
import eu.kanade.tachiyomi.ui.manga.merged.EditMergedSettingsDialog
import eu.kanade.tachiyomi.ui.manga.notes.MangaNotesScreen
import eu.kanade.tachiyomi.ui.manga.track.TrackInfoDialogHomeScreen
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.webview.WebViewActivity
import eu.kanade.tachiyomi.ui.webview.WebViewScreen
import eu.kanade.tachiyomi.util.error.humanizeError
import eu.kanade.tachiyomi.util.system.LocaleHelper
import eu.kanade.tachiyomi.util.system.copyToClipboard
import eu.kanade.tachiyomi.util.system.toast
import exh.pagepreview.PagePreviewScreen
import exh.recs.RecommendsScreen
import exh.recs.sources.RECOMMENDS_SOURCE
import exh.source.ExhPreferences
import exh.source.MERGED_SOURCE_ID
import exh.source.anyIs
import exh.source.getMainSource
import exh.source.isEhBasedSource
import exh.ui.metadata.MetadataViewScreen
import exh.ui.smartsearch.SmartSearchScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import logcat.LogPriority
import mihon.feature.migration.config.MigrationConfigScreen
import mihon.feature.migration.dialog.MigrateMangaDialog
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchUI
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.lang.withNonCancellableContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.model.ChapterBookmarkType
import tachiyomi.domain.journal.model.ActionOrigin
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.interactor.GetRemoteManga
import tachiyomi.domain.source.model.StubSource
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.source.kotatsu.KotatsuSource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class MangaScreen(
    private val mangaId: Long,
    /**
     * If it is opened from Source then it will auto expand the manga description.
     * - `true`: Expand description if it's not favorited
     * - `false`: Don't expand description
     */
    val fromSource: Boolean = false,
    private val smartSearchConfig: SourcesScreen.SmartSearchConfig? = null,
) : Screen(), AssistContentScreen {

    private var assistUrl: String? = null

    override fun onProvideAssistUrl() = assistUrl

    @Composable
    override fun Content() {
        if (!ifSourcesLoaded()) {
            LoadingScreen()
            return
        }

        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val lifecycleOwner = LocalLifecycleOwner.current
        val screenModel = rememberScreenModel {
            MangaScreenModel(
                context = context,
                lifecycle = lifecycleOwner.lifecycle,
                mangaId = mangaId,
                isFromSource = fromSource,
                smartSearched = smartSearchConfig != null,
            )
        }

        val state by screenModel.state.collectAsStateWithLifecycle()

        if (state is MangaScreenModel.State.Loading) {
            LoadingScreen()
            return
        }

        val successState = state as MangaScreenModel.State.Success

        // KMK -->
        val bulkFavoriteScreenModel = rememberScreenModel {
            // MIKO --> R1.3: the Activity screen names where the add came from
            BulkFavoriteScreenModel(origin = ActionOrigin.DETAILS)
            // MIKO <--
        }
        val bulkFavoriteState by bulkFavoriteScreenModel.state.collectAsState()

        val showingRelatedMangasScreen = rememberSaveable { mutableStateOf(false) }

        BackHandler(enabled = bulkFavoriteState.selectionMode || showingRelatedMangasScreen.value) {
            when {
                bulkFavoriteState.selectionMode -> bulkFavoriteScreenModel.backHandler()
                showingRelatedMangasScreen.value -> showingRelatedMangasScreen.value = false
            }
        }

        val content = @Composable {
            Crossfade(
                targetState = showingRelatedMangasScreen.value,
                label = "manga_related_crossfade",
            ) { showRelatedMangasScreen ->
                when (showRelatedMangasScreen) {
                    true -> RelatedMangasScreen(
                        screenModel = screenModel,
                        successState = successState,
                        bulkFavoriteScreenModel = bulkFavoriteScreenModel,
                        navigateUp = { showingRelatedMangasScreen.value = false },
                        navigator = navigator,
                        scope = scope,
                    )
                    false -> MangaDetailContent(
                        context = context,
                        screenModel = screenModel,
                        successState = successState,
                        bulkFavoriteScreenModel = bulkFavoriteScreenModel,
                        showRelatedMangasScreen = { showingRelatedMangasScreen.value = true },
                        navigator = navigator,
                        scope = scope,
                    )
                }
            }
        }

        val seedColor = successState.seedColor
        TachiyomiTheme(
            seedColor = seedColor.takeIf { screenModel.themeCoverBased },
        ) {
            content()
        }

        BulkFavoriteDialogs(
            bulkFavoriteScreenModel = bulkFavoriteScreenModel,
            dialog = bulkFavoriteState.dialog,
        )
    }

    @Composable
    fun MangaDetailContent(
        context: Context,
        screenModel: MangaScreenModel,
        successState: MangaScreenModel.State.Success,
        bulkFavoriteScreenModel: BulkFavoriteScreenModel,
        showRelatedMangasScreen: () -> Unit,
        navigator: Navigator,
        scope: CoroutineScope,
    ) {
        // KMK <--
        val haptic = LocalHapticFeedback.current
        val isHttpSource = remember { successState.source is HttpSource }

        LaunchedEffect(successState.manga, screenModel.source) {
            if (isHttpSource) {
                try {
                    withIOContext {
                        assistUrl = getMangaUrl(screenModel.manga, screenModel.source)
                    }
                } catch (e: Exception) {
                    logcat(LogPriority.ERROR, e) { "Failed to get manga URL" }
                }
            }
        }

        // SY -->
        LaunchedEffect(Unit) {
            screenModel.redirectFlow
                .take(1)
                .onEach {
                    navigator.replace(
                        MangaScreen(it.mangaId),
                    )
                }
                .launchIn(this)
        }
        // SY <--

        // KMK -->
        val coverRatio = remember { mutableFloatStateOf(1f) }
        val hazeState = remember { HazeState() }
        val fullCoverBackground = MaterialTheme.colorScheme.surfaceTint.blend(MaterialTheme.colorScheme.surface)

        val isHentaiEnabled: Boolean = Injekt.get<ExhPreferences>().isHentaiEnabled().get()
        val isConfigurableSource = successState.source.anyIs<ConfigurableSource>() ||
            (successState.source.isEhBasedSource() && isHentaiEnabled)
        // KMK <--

        // MIKO -->
        var showSourceInfoDialog by remember { mutableStateOf(false) }
        var showTrackerSignIn by remember { mutableStateOf(false) }
        ActionSnackbarEffect(screenModel.snackbarHostState)
        // MIKO <--

        MangaScreen(
            state = successState,
            snackbarHostState = screenModel.snackbarHostState,
            nextUpdate = successState.manga.expectedNextUpdate,
            isTabletUi = isTabletUi(),
            chapterSwipeStartAction = screenModel.chapterSwipeStartAction,
            chapterSwipeEndAction = screenModel.chapterSwipeEndAction,
            navigateUp = navigator::pop,
            onChapterClicked = { openChapter(context, it) },
            onDownloadChapter = screenModel::runChapterDownloadActions.takeIf { !successState.source.isLocalOrStub() },
            onAddToLibraryClicked = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                screenModel.toggleFavorite()
            },
            // SY -->
            onWebViewClicked = {
                if (successState.mergedData == null) {
                    openMangaInWebView(
                        navigator,
                        screenModel.manga,
                        screenModel.source,
                    )
                } else {
                    mergedMangaAction(
                        context,
                        navigator,
                        successState.mergedData,
                        // KMK -->
                        action = { _, nav, manga, source -> openMangaInWebView(nav, manga, source) },
                        titleRes = MR.strings.action_open_in_web_view,
                        // KMK <--
                    )
                }
            }.takeIf { isHttpSource },
            // SY <--
            onWebViewLongClicked = {
                // KMK -->
                if (successState.mergedData == null) {
                    // KMK <--
                    copyMangaUrl(
                        context,
                        screenModel.manga,
                        screenModel.source,
                    )
                    // KMK -->
                } else {
                    mergedMangaAction(
                        context,
                        navigator,
                        successState.mergedData,
                        action = { ctx, _, manga, source -> copyMangaUrl(ctx, manga, source) },
                        titleRes = MR.strings.action_copy_link,
                    )
                    // KMK <--
                }
            }.takeIf { isHttpSource },
            onTrackingClicked = {
                if (!successState.hasLoggedInTrackers) {
                    // MIKO --> R4.3: say why before leaving the title (C1-28)
                    showTrackerSignIn = true
                    // MIKO <--
                } else {
                    screenModel.showTrackDialog()
                }
            },
            onTagSearch = { scope.launch { performGenreSearch(navigator, it, screenModel.source!!) } },
            onFilterButtonClicked = screenModel::showSettingsDialog,
            onRefresh = screenModel::fetchAllFromSource,
            onContinueReading = { continueReading(context, screenModel.getNextUnreadChapter()) },
            onSearch = { query, global -> scope.launch { performSearch(navigator, query, global) } },
            // KMK -->
            librarySearch = { query ->
                scope.launch { performSearch(navigator, query, global = false, library = true) }
            },
            // KMK <--
            onCoverClicked = screenModel::showCoverDialog,
            onShareClicked = {
                // KMK -->
                if (successState.mergedData == null) {
                    // KMK <--
                    shareManga(context, screenModel.manga, screenModel.source)
                    // KMK -->
                } else {
                    mergedMangaAction(
                        context,
                        navigator,
                        successState.mergedData,
                        action = { ctx, _, manga, source -> shareManga(ctx, manga, source) },
                        titleRes = MR.strings.action_share,
                    )
                    // KMK <--
                }
            }.takeIf { isHttpSource },
            onDownloadActionClicked = screenModel::runDownloadAction.takeIf { !successState.source.isLocalOrStub() },
            onEditCategoryClicked = screenModel::showChangeCategoryDialog.takeIf { successState.manga.favorite },
            onEditFetchIntervalClicked = screenModel::showSetFetchIntervalDialog.takeIf {
                successState.manga.favorite
            },
            onMigrateClicked = {
                navigator.push(MigrationConfigScreen(successState.manga.id))
            }.takeIf { successState.manga.favorite },
            // SY -->
            previewsRowCount = successState.previewsRowCount,
            onMetadataViewerClicked = {
                openMetadataViewer(
                    navigator,
                    successState.manga,
                    // KMK -->
                    successState.seedColor,
                    // KMK <--
                )
            },
            onEditInfoClicked = screenModel::showEditMangaInfoDialog,
            onRecommendClicked = {
                openRecommends(navigator, screenModel.source?.getMainSource(), successState.manga)
            },
            onMergedSettingsClicked = screenModel::showEditMergedSettingsDialog,
            onMergeClicked = { openSmartSearch(navigator, successState.manga) },
            onMergeWithAnotherClicked = {
                mergeWithAnother(navigator, context, successState.manga, screenModel::smartSearchMerge)
            },
            onOpenPagePreview = { page ->
                openPagePreview(context, successState.chapters.minByOrNull { it.chapter.sourceOrder }?.chapter, page)
            },
            onMorePreviewsClicked = { openMorePagePreviews(navigator, successState.manga) },
            // SY <--
            onEditNotesClicked = { navigator.push(MangaNotesScreen(manga = successState.manga)) },
            onMultiBookmarkClicked = screenModel::bookmarkChapters,
            onMultiMarkAsReadClicked = screenModel::markChaptersRead,
            onMarkPreviousAsReadClicked = screenModel::markPreviousChapterRead,
            onMultiDeleteClicked = screenModel::showDeleteChapterDialog,
            onChapterSwipe = screenModel::chapterSwipe,
            onChapterSelected = screenModel::toggleSelection,
            onAllChapterSelected = screenModel::toggleAllSelection,
            onInvertSelection = screenModel::invertSelection,
            // KMK -->
            getMangaState = { screenModel.getManga(initialManga = it) },
            onClickSourceSettingsClicked = {
                when {
                    successState.source.isEhBasedSource() && isHentaiEnabled ->
                        navigator.push(SettingsEhScreen)
                    successState.source.anyIs<ConfigurableSource>() ->
                        navigator.push(SourcePreferencesScreen(successState.source.id))
                    else -> {}
                }
            }.takeIf { isConfigurableSource },
            onClearManga = { screenModel.showClearMangaDialog() },
            onOpenMangaFolder = {
                if (successState.mergedData == null) {
                    screenModel.openMangaFolder(screenModel.source, screenModel.manga)
                } else {
                    mergedMangaAction(
                        context,
                        navigator,
                        successState.mergedData,
                        action = { _, _, manga, source -> screenModel.openMangaFolder(source, manga) },
                        titleRes = KMR.strings.action_open_folder,
                    )
                }
            }
                .takeIf { successState.source !is StubSource },
            onRelatedMangasScreenClick = {
                if (successState.isRelatedMangasFetched == null) {
                    scope.launchIO { screenModel.fetchRelatedMangasFromSource(onDemand = true) }
                }
                showRelatedMangasScreen()
            },
            // MIKO --> external suggestions (AniList/MAL) carry no local id: tapping one opens the
            // smart search instead of a MangaScreen it can't resolve, long-press opens the tracker
            // page. Same pattern as exh/recs/RecommendsScreen.kt.
            onRelatedMangaClick = { manga ->
                if (manga.source == RECOMMENDS_SOURCE) {
                    navigator.push(SourcesScreen(SourcesScreen.SmartSearchConfig(manga.ogTitle)))
                } else {
                    navigator.push(MangaScreen(manga.id, true))
                }
            },
            onRelatedMangaLongClick = { manga ->
                if (manga.source == RECOMMENDS_SOURCE) {
                    WebViewActivity.newIntent(context, manga.url, title = manga.title).let(context::startActivity)
                } else {
                    // R1.4: the inline row follows "Long-press in catalogs" like every catalog
                    // surface; a selection continues on the related-titles screen, which has the bars.
                    bulkFavoriteScreenModel.onCatalogLongPress(
                        manga = manga,
                        ordered = { selectableRelated(successState) },
                        haptic = haptic,
                    )
                    if (bulkFavoriteScreenModel.state.value.selectionMode) showRelatedMangasScreen()
                }
            },
            // MIKO <--
            onSourceClick = {
                if (successState.source !is StubSource) {
                    // KMK -->
                    if (successState.mergedData == null) {
                        screenModel.source?.let { browseSource(navigator, it, screenModel.useNewSourceNavigation) }
                    } else {
                        mergedMangaAction(
                            context,
                            navigator,
                            successState.mergedData,
                            action = { _, nav, _, source ->
                                source?.let { browseSource(nav, it, screenModel.useNewSourceNavigation) }
                            },
                            titleRes = MR.strings.browse,
                        )
                    }
                    // KMK <--
                } else {
                    navigator.push(ExtensionsScreen(searchSource = successState.source.name))
                }
            },
            onCoverLoaded = {
                if (screenModel.themeCoverBased || successState.manga.favorite) screenModel.setPaletteColor(it)
            },
            coverRatio = coverRatio,
            onPaletteScreenClick = { navigator.push(PaletteScreen(successState.seedColor?.toArgb())) },
            hazeState = hazeState,
            // KMK <--
            // MIKO -->
            onSourceInfoClick = { showSourceInfoDialog = true },
            onRatingChange = screenModel::setLocalRating,
            localTags = remember(successState.localTags) { successState.localTags.map { it.name } },
            onAddTag = screenModel::showAddTagDialog,
            onRemoveLocalTag = screenModel::removeLocalTag,
            onCopyTagToLocal = screenModel::copyGenreAsLocalTag,
            onChapterBookmarkTypeClicked = screenModel::showChapterBookmarkTypeDialog,
            onCommentsClicked = {
                navigator.push(SourceCommentsScreen(mangaId = successState.manga.id))
            }.takeIf { successState.commentsAvailable },
            // MIKO <--
        )

        // MIKO -->
        if (showSourceInfoDialog) {
            val source = successState.source
            val features by produceState<Set<SourceFeature>?>(null, source) {
                value = Injekt.get<SourceCapabilitiesCache>().get(source)
            }
            val installedExtension = remember(source.id) {
                Injekt.get<ExtensionManager>().installedExtensionsFlow.value
                    .find { extension -> extension.sources.any { it.id == source.id } }
            }
            SourceInfoDialog(
                sourceName = source.name,
                sourceId = source.id,
                languageLabel = LocaleHelper.getSourceDisplayName(source.lang, context),
                kind = remember(source) { source.kind },
                features = features,
                extensionLabel = installedExtension?.let {
                    context.stringResource(MKMR.strings.source_info_extension, it.name, it.versionName)
                },
                parserLabel = (source as? KotatsuSource)?.let {
                    context.stringResource(MKMR.strings.source_info_parser, it.parserName)
                },
                onDismissRequest = { showSourceInfoDialog = false },
            )
        }
        // MIKO <--

        var showScanlatorsDialog by remember { mutableStateOf(false) }

        val onDismissRequest = {
            screenModel.dismissDialog()
            // KMK -->
            if (screenModel.autoOpenTrack && screenModel.showTrackDialogAfterCategorySelection) {
                screenModel.showTrackDialogAfterCategorySelection = false
                if (successState.manga.favorite) screenModel.showTrackDialog()
            }
            // KMK <--
        }
        when (val dialog = successState.dialog) {
            null -> {}
            is MangaScreenModel.Dialog.ChangeCategory -> {
                // MIKO --> R1.6: the category sheet replaces the "Set categories" dialog (MNG-02)
                val initial = remember(dialog) { dialog.initialSelection.toCategoryChecks() }
                val saved = dialog.manga.favorite
                CategorySheet(
                    title = if (saved) {
                        stringResource(MKMR.strings.category_sheet_title_edit_one, dialog.manga.title)
                    } else {
                        stringResource(MKMR.strings.category_sheet_title_add_one, dialog.manga.title)
                    },
                    initial = initial,
                    confirmLabel = stringResource(if (saved) MR.strings.action_save else MR.strings.action_add),
                    onDismissRequest = onDismissRequest,
                    onConfirm = { assignment ->
                        val current = initial.filterValues { it == CategoryCheck.CHECKED }.keys.toList()
                        screenModel.moveMangaToCategoriesAndAddToLibrary(dialog.manga, assignment.resolve(current))
                    },
                    offerAlwaysUse = !saved,
                    preselectLastUsed = !saved,
                )
                // MIKO <--
            }
            is MangaScreenModel.Dialog.DeleteChapters -> {
                DeleteChaptersDialog(
                    onDismissRequest = onDismissRequest,
                    onConfirm = {
                        screenModel.toggleAllSelection(false)
                        screenModel.deleteChapters(dialog.chapters)
                    },
                )
            }

            is MangaScreenModel.Dialog.DuplicateManga -> {
                DuplicateMangaDialog(
                    duplicates = dialog.duplicates,
                    onDismissRequest = onDismissRequest,
                    onConfirm = { screenModel.toggleFavorite(onRemoved = {}, checkDuplicate = false) },
                    onOpenManga = { navigator.push(MangaScreen(it.id)) },
                    onMigrate = { screenModel.showMigrateDialog(it) },
                    // KMK -->
                    targetManga = dialog.manga,
                    // KMK <--
                )
            }

            is MangaScreenModel.Dialog.Migrate -> {
                MigrateMangaDialog(
                    current = dialog.current,
                    target = dialog.target,
                    // Initiated from the context of [dialog.target] so we show [dialog.current].
                    onClickTitle = { navigator.push(MangaScreen(dialog.current.id)) },
                    onDismissRequest = onDismissRequest,
                )
            }
            MangaScreenModel.Dialog.SettingsSheet -> ChapterSettingsDialog(
                onDismissRequest = onDismissRequest,
                manga = successState.manga,
                onDownloadFilterChanged = screenModel::setDownloadedFilter,
                onUnreadFilterChanged = screenModel::setUnreadFilter,
                onBookmarkedFilterChanged = screenModel::setBookmarkedFilter,
                onSortModeChanged = screenModel::setSorting,
                onDisplayModeChanged = screenModel::setDisplayMode,
                onSetAsDefault = screenModel::setCurrentSettingsAsDefault,
                onResetToDefault = screenModel::resetToDefaultSettings,
                scanlatorFilterActive = successState.scanlatorFilterActive,
                onScanlatorFilterClicked = { showScanlatorsDialog = true },
            )
            MangaScreenModel.Dialog.TrackSheet -> {
                NavigatorAdaptiveSheet(
                    screen = TrackInfoDialogHomeScreen(
                        mangaId = successState.manga.id,
                        mangaTitle = successState.manga.title,
                        sourceId = successState.source.id,
                    ),
                    enableSwipeDismiss = { it.lastItem is TrackInfoDialogHomeScreen },
                    onDismissRequest = onDismissRequest,
                )
            }
            MangaScreenModel.Dialog.FullCover -> {
                val sm = rememberScreenModel { MangaCoverScreenModel(successState.manga.id) }
                val manga by sm.state.collectAsState()
                // MIKO -->
                val enhanceDialog by sm.enhanceDialog.collectAsState()
                val coverSizeBytes by sm.coverSizeBytes.collectAsState()
                var showRedownloadConfirm by remember { mutableStateOf(false) }
                // MIKO <--
                if (manga != null) {
                    val getContent = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
                        if (it == null) return@rememberLauncherForActivityResult
                        sm.editCover(context, it)
                    }
                    // KMK -->
                    val externalStoragePermissionNotGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                        context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                        PackageManager.PERMISSION_DENIED
                    val saveCoverPermissionRequester = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestPermission(),
                        onResult = {
                            sm.saveCover(context)
                        },
                    )
                    // KMK <--
                    MangaCoverDialog(
                        manga = manga!!,
                        snackbarHostState = sm.snackbarHostState,
                        isCustomCover = remember(manga) { manga!!.hasCustomCover() },
                        onShareClick = { sm.shareCover(context) },
                        onSaveClick = {
                            // KMK -->
                            if (externalStoragePermissionNotGranted) {
                                saveCoverPermissionRequester.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            } else {
                                // KMK <--
                                sm.saveCover(context)
                            }
                        },
                        onEditClick = {
                            when (it) {
                                EditCoverAction.EDIT -> getContent.launch("image/*")
                                EditCoverAction.DELETE -> sm.deleteCustomCover(context)
                            }
                        },
                        onDismissRequest = onDismissRequest,
                        // MIKO -->
                        onEnhanceClick = sm::showEnhanceDialog,
                        coverSizeBytes = coverSizeBytes,
                        onRedownloadClick = { showRedownloadConfirm = true },
                        onRecompressClick = { sm.recompressCover(context) },
                        onImageLoaded = sm::refreshCoverSize,
                        // MIKO <--
                        // KMK -->
                        modifier = Modifier
                            .hazeEffect(
                                state = hazeState,
                                style = HazeStyle(
                                    backgroundColor = Color.Transparent,
                                    tint = HazeDefaults.tint(fullCoverBackground),
                                    blurRadius = 10.dp,
                                ),
                            ),
                        // KMK <--
                    )
                    // MIKO --> layered on top of the cover viewer, not instead of it: the screen's
                    // single `dialog` slot is already taken by FullCover.
                    when (val enhance = enhanceDialog) {
                        null -> {}
                        is MangaCoverScreenModel.EnhanceDialog.ChooseMode -> {
                            EnhanceCoverChoiceDialog(
                                remoteAvailable = enhance.remoteAvailable,
                                onDismissRequest = sm::dismissEnhanceDialog,
                                onSelect = { remote -> sm.enhanceCover(context, remote) },
                                preferRemote = enhance.preferRemote,
                            )
                        }
                        is MangaCoverScreenModel.EnhanceDialog.InProgress -> {
                            EnhanceCoverProgressDialog(
                                status = enhance.status,
                                percent = enhance.percent,
                                onCancel = sm::dismissEnhanceDialog,
                            )
                        }
                        is MangaCoverScreenModel.EnhanceDialog.Result -> {
                            EnhanceCoverResultDialog(
                                beforeWidth = enhance.before.width,
                                beforeHeight = enhance.before.height,
                                beforeBytes = enhance.before.bytes,
                                afterWidth = enhance.after.width,
                                afterHeight = enhance.after.height,
                                afterBytes = enhance.after.bytes,
                                onKeep = sm::keepEnhancedCover,
                                onRevert = { sm.revertEnhancedCover(context) },
                            )
                        }
                    }
                    // MIKO <--
                    // MIKO -->
                    if (showRedownloadConfirm) {
                        RedownloadCoverConfirmDialog(
                            onDismissRequest = { showRedownloadConfirm = false },
                            onConfirm = { sm.redownloadCover(context) },
                        )
                    }
                    // MIKO <--
                } else {
                    LoadingScreen(Modifier.systemBarsPadding())
                }
            }
            is MangaScreenModel.Dialog.SetFetchInterval -> {
                SetIntervalDialog(
                    interval = dialog.manga.fetchInterval,
                    nextUpdate = dialog.manga.expectedNextUpdate,
                    onDismissRequest = onDismissRequest,
                    onValueChanged = { interval: Int -> screenModel.setFetchInterval(dialog.manga, interval) }
                        .takeIf { screenModel.isUpdateIntervalEnabled },
                )
            }
            // SY -->
            is MangaScreenModel.Dialog.EditMangaInfo -> {
                EditMangaDialog(
                    manga = dialog.manga,
                    // KMK -->
                    coverRatio = coverRatio,
                    // KMK <--
                    onDismissRequest = screenModel::dismissDialog,
                    onPositiveClick = screenModel::updateMangaInfo,
                )
            }

            is MangaScreenModel.Dialog.EditMergedSettings -> {
                EditMergedSettingsDialog(
                    mergedData = dialog.mergedData,
                    onDismissRequest = screenModel::dismissDialog,
                    onDeleteClick = screenModel::deleteMerge,
                    onPositiveClick = screenModel::updateMergeSettings,
                    // KMK -->
                    onOpenEntryClick = { merge ->
                        merge.mangaId?.let { navigator.push(MangaScreen(it)) }
                    },
                    // KMK <--
                )
            }
            // SY <--
            // KMK -->
            is MangaScreenModel.Dialog.ClearManga -> {
                ClearMangaDialog(
                    onDismissRequest = onDismissRequest,
                    onConfirm = screenModel::clearManga,
                )
            }
            // KMK <--
            // MIKO -->
            is MangaScreenModel.Dialog.AddTag -> {
                var tagQuery by remember { mutableStateOf("") }
                var tagSuggestions by remember { mutableStateOf(emptyList<String>()) }
                LaunchedEffect(tagQuery) {
                    tagSuggestions = screenModel.tagSuggestions(tagQuery)
                }
                AddTagDialog(
                    suggestions = tagSuggestions,
                    onQueryChange = { tagQuery = it },
                    onDismissRequest = onDismissRequest,
                    onConfirm = screenModel::addTag,
                )
            }
            is MangaScreenModel.Dialog.ChapterBookmarkType -> {
                // Null (no radio preselected) when the selection is mixed or not bookmarked yet.
                val currentType = dialog.chapters
                    .map { chapter ->
                        if (chapter.bookmark) {
                            successState.chapterBookmarkTypes[chapter.id] ?: ChapterBookmarkType.GENERIC
                        } else {
                            null
                        }
                    }
                    .distinct()
                    .singleOrNull()
                ChapterBookmarkTypeDialog(
                    current = currentType,
                    onDismissRequest = onDismissRequest,
                    onSelect = { type -> screenModel.setChapterBookmarkType(dialog.chapters, type) },
                )
            }
            // MIKO <--
        }

        // MIKO --> R4.3
        if (showTrackerSignIn) {
            TrackerSignInDialog(
                onDismissRequest = { showTrackerSignIn = false },
                onGoToTracking = { navigator.push(SettingsScreen(SettingsScreen.Destination.Tracking)) },
            )
        }
        // MIKO <--
        if (showScanlatorsDialog) {
            ScanlatorFilterDialog(
                availableScanlators = successState.availableScanlators,
                excludedScanlators = successState.excludedScanlators,
                // KMK -->
                priorityMode = successState.manga.scanlatorPriorityMode,
                scanlatorPriorities = successState.scanlatorPriorities,
                // KMK <--
                onDismissRequest = { showScanlatorsDialog = false },
                // KMK -->
                onConfirm = screenModel::setScanlatorFilterSettings,
                // KMK <--
            )
        }
    }

    private fun continueReading(context: Context, unreadChapter: Chapter?) {
        if (unreadChapter != null) openChapter(context, unreadChapter)
    }

    private fun openChapter(context: Context, chapter: Chapter) {
        context.startActivity(ReaderActivity.newIntent(context, mangaId, chapter.id))
    }

    @Suppress("LocalVariableName")
    private fun getMangaUrl(manga_: Manga?, source_: Source?): String? {
        val manga = manga_ ?: return null
        val source = source_ as? HttpSource ?: return null

        return try {
            source.getMangaUrl(manga.toSManga())
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("LocalVariableName")
    private fun openMangaInWebView(navigator: Navigator, manga_: Manga?, source_: Source?) {
        getMangaUrl(manga_, source_)?.let { url ->
            navigator.push(
                WebViewScreen(
                    url = url,
                    initialTitle = manga_?.title,
                    sourceId = source_?.id,
                ),
            )
        }
    }

    @Suppress("LocalVariableName")
    private fun shareManga(context: Context, manga_: Manga?, source_: Source?) {
        try {
            // MIKO -->
            val manga = manga_ ?: return
            val source = source_ as? HttpSource ?: return
            // Optional: the entry link alone is still worth sharing when the source can't build a web URL.
            val webUrl = getMangaUrl(manga, source)

            val entryLink = MikoEntryLink(
                sourceId = source.id,
                title = manga.title,
                mangaUrl = manga.url,
                sourceName = source.name,
                lang = source.lang,
                versionId = source.versionId,
                author = manga.author,
                // MikoEntryLink keeps the first 5 genres and truncates the author itself
                genres = manga.genre.orEmpty(),
                status = manga.status,
            ).toUri()

            // The public web URL stays in the message: recipients without Miko (or with a
            // chat app that doesn't linkify custom schemes) still get something they can open.
            val message = buildString {
                appendLine(manga.title)
                append(entryLink)
                if (webUrl != null) {
                    appendLine()
                    appendLine()
                    append(webUrl)
                }
            }
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            val chooser = Intent.createChooser(shareIntent, context.stringResource(MR.strings.action_share))
                .apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
            context.startActivity(chooser)
            // MIKO <--
        } catch (e: Exception) {
            // MIKO --> R0.5
            context.toast(context.humanizeError(e))
            // MIKO <--
        }
    }

    /**
     * Perform a search using the provided query.
     *
     * @param query the search query to the parent controller
     */
    private suspend fun performSearch(
        navigator: Navigator,
        query: String,
        global: Boolean,
        // KMK -->
        library: Boolean = false,
        // KMK <--
    ) {
        if (global) {
            navigator.push(GlobalSearchScreen(query))
            return
        }

        if (navigator.size < 2) {
            return
        }

        // KMK -->
        navigator.popUntil { screen ->
            screen is HomeScreen ||
                (!library && (screen is BrowseSourceScreen || screen is SourceFeedScreen))
        }
        // KMK <--

        when (val previousController = navigator.lastItem) {
            is HomeScreen -> {
                // KMK -->
                // navigator.pop()
                // KMK <--
                previousController.search(query)
            }
            is BrowseSourceScreen -> {
                // KMK -->
                // navigator.pop()
                // KMK <--
                previousController.search(query)
            }
            // SY -->
            is SourceFeedScreen -> {
                // KMK -->
                // navigator.pop()
                // navigator.replace(BrowseSourceScreen(previousController.sourceId, query))
                navigator.push(BrowseSourceScreen(previousController.sourceId, query))
                // KMK <--
            }
            // SY <--
        }
    }

    /**
     * Performs a genre search using the provided genre name.
     *
     * @param genreName the search genre to the parent controller
     */
    private suspend fun performGenreSearch(navigator: Navigator, genreName: String, source: Source) {
        if (navigator.size < 2) {
            return
        }

        var previousController: cafe.adriel.voyager.core.screen.Screen
        var idx = navigator.size - 2
        while (idx >= 0) {
            previousController = navigator.items[idx--]
            if (previousController is BrowseSourceScreen && source is HttpSource) {
                // KMK -->
                // navigator.pop()
                navigator.popUntil { navigator.size == idx + 2 }
                // KMK <--
                previousController.searchGenre(genreName)
                return
            }
            // KMK -->
            if (previousController is SourceFeedScreen && source is HttpSource) {
                navigator.popUntil { navigator.size == idx + 2 }
                navigator.push(BrowseSourceScreen(previousController.sourceId, ""))
                previousController = navigator.lastItem as BrowseSourceScreen
                previousController.searchGenre(genreName)
                return
            }
            // KMK <--
        }
        performSearch(navigator, genreName, global = false)
    }

    /**
     * Copy Manga URL to Clipboard
     */
    @Suppress("LocalVariableName")
    private fun copyMangaUrl(context: Context, manga_: Manga?, source_: Source?) {
        val manga = manga_ ?: return
        val source = source_ as? HttpSource ?: return
        val url = source.getMangaUrl(manga.toSManga())
        context.copyToClipboard(url, url)
    }

    // SY -->
    private fun openMetadataViewer(
        navigator: Navigator,
        manga: Manga,
        // KMK -->
        seedColor: Color?,
        // KMK <--
    ) {
        navigator.push(MetadataViewScreen(manga.id, manga.source, seedColor?.toArgb()))
    }

    private fun mergedMangaAction(
        context: Context,
        navigator: Navigator,
        mergedMangaData: MergedMangaData,
        // KMK -->
        action: (Context, Navigator, Manga, HttpSource?) -> Unit,
        titleRes: StringResource,
        // KMK <--
    ) {
        val sourceManager: SourceManager = Injekt.get()
        // KMK -->
        val mergedMangaAndSources = mergedMangaData.manga.values
            .filterNot { it.source == MERGED_SOURCE_ID }
            .map { manga -> manga to sourceManager.getOrStub(manga.source) }
        // KMK <--
        MaterialAlertDialogBuilder(context)
            .setTitle(titleRes.getString(context))
            .setSingleChoiceItems(
                Array(mergedMangaAndSources.size) { index ->
                    // KMK -->
                    mergedMangaAndSources[index].second.toString()
                    // KMK <--
                },
                -1,
            ) { dialog, index ->
                dialog.dismiss()
                // KMK -->
                val (manga, source) = mergedMangaAndSources[index]
                action(context, navigator, manga, source as? HttpSource)
                // KMK <--
            }
            .setNegativeButton(MR.strings.action_cancel.getString(context), null)
            .show()
    }

    // KMK -->
    private fun browseSource(navigator: Navigator, source: Source, useNewSourceNavigation: Boolean) {
        val screen = when {
            // Clicked on source of an entry being merged with previous entry or
            // source of an recommending entry (to search again)
            smartSearchConfig != null -> SmartSearchScreen(source.id, smartSearchConfig)
            useNewSourceNavigation -> SourceFeedScreen(source.id)
            else -> BrowseSourceScreen(source.id, GetRemoteManga.QUERY_POPULAR)
        }
        when (screen) {
            // When doing a migrate/recommend => replace previous screen to perform search again.
            is SmartSearchScreen -> {
                navigator.popUntil { it is SmartSearchScreen }
                if (navigator.size > 1) navigator.replace(screen) else navigator.push(screen)
            }

            is SourceFeedScreen -> {
                navigator.popUntil { it is SourceFeedScreen }
                if (navigator.size > 1) navigator.replace(screen) else navigator.push(screen)
            }

            else -> {
                navigator.popUntil { it is BrowseSourceScreen }
                if (navigator.size > 1) navigator.replace(screen) else navigator.push(screen)
            }
        }
    }
    // KMK <--

    private fun openMorePagePreviews(navigator: Navigator, manga: Manga) {
        navigator.push(PagePreviewScreen(manga.id))
    }

    private fun openPagePreview(context: Context, chapter: Chapter?, page: Int) {
        chapter ?: return
        context.startActivity(ReaderActivity.newIntent(context, chapter.mangaId, chapter.id, page))
    }
    // SY <--

    // EXH -->
    /**
     * Called when click Merge on an entry to search for entries to merge.
     */
    private fun openSmartSearch(navigator: Navigator, manga: Manga) {
        val smartSearchConfig = SourcesScreen.SmartSearchConfig(manga.title, manga.id)

        navigator.push(SourcesScreen(smartSearchConfig))
    }

    @OptIn(DelicateCoroutinesApi::class)
    private fun mergeWithAnother(
        navigator: Navigator,
        context: Context,
        manga: Manga,
        smartSearchMerge: suspend (Manga, Long) -> Manga,
    ) {
        launchUI {
            try {
                val mergedManga = withNonCancellableContext {
                    smartSearchMerge(manga, smartSearchConfig?.origMangaId!!)
                }

                navigator.popUntil { it is SourcesScreen }
                navigator.pop()
                // KMK -->
                if (navigator.lastItem !is MangaScreen) {
                    navigator push MangaScreen(mergedManga.id)
                } else {
                    // KMK <--
                    navigator replace MangaScreen(mergedManga.id)
                }
                context.toast(SYMR.strings.entry_merged)
            } catch (e: Exception) {
                if (e is CancellationException) throw e

                // MIKO --> R0.5
                context.toast(context.stringResource(SYMR.strings.failed_merge, context.humanizeError(e)))
                // MIKO <--
            }
        }
    }
    // EXH <--

    // AZ -->
    private fun openRecommends(navigator: Navigator, source: Source?, manga: Manga) {
        source ?: return
        RecommendsScreen.Args.SingleSourceManga(manga.id, source.id)
            .let(::RecommendsScreen)
            .let(navigator::push)
    }
    // AZ <--
}
