package eu.kanade.tachiyomi.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEach
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabNavigator
import eu.kanade.core.preference.asState
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.domain.ui.model.NavTabId
import eu.kanade.domain.ui.model.resolveNavTabs
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.download.DownloadQueueScreen
import eu.kanade.tachiyomi.ui.favorites.FavoritesScreen
import eu.kanade.tachiyomi.ui.favorites.FavoritesTab
import eu.kanade.tachiyomi.ui.history.HistoryTab
import eu.kanade.tachiyomi.ui.home.nav.MikoNavBottomBar
import eu.kanade.tachiyomi.ui.home.nav.MikoNavContentHost
import eu.kanade.tachiyomi.ui.home.nav.MikoNavStartBar
import eu.kanade.tachiyomi.ui.home.nav.rememberMikoNavController
import eu.kanade.tachiyomi.ui.home.nav.rememberNavStyle
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.libraryUpdateError.LibraryUpdateErrorScreen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.more.MoreTab
import eu.kanade.tachiyomi.ui.updates.UpdatesBadgeCounter
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import soup.compose.material.motion.animation.materialFadeThroughIn
import soup.compose.material.motion.animation.materialFadeThroughOut
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.NavigationBar
import tachiyomi.presentation.core.components.material.NavigationRail
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

object HomeScreen : Screen() {
    private fun readResolve(): Any = HomeScreen

    private val librarySearchEvent = Channel<String>()
    private val openTabEvent = Channel<Tab>()
    private val showBottomNavEvent = Channel<Boolean>()

    private const val TAB_FADE_DURATION = 200
    private const val TAB_NAVIGATOR_KEY = "HomeTabs"

    // MIKO --> R0.13: navigation label sizing
    /** Font scale above which labels that do not fit hide the unselected ones (C3-08). */
    private const val LABEL_FALLBACK_FONT_SCALE = 1.15f
    private val NavLabelHorizontalPadding = 2.dp
    private val NavLabelSafetyMargin = 1.dp
    private val NavLabelMinFontSize = 10.sp
    private val NavRailSlotWidth = 80.dp
    // MIKO <--

    // MIKO -->
    /**
     * The tab list is no longer a constant: order and visibility come from the navigation preset
     * ([resolveNavTabs]), so the bar is rebuilt whenever the preset or the SY switches change.
     */
    private fun tabOf(id: NavTabId): eu.kanade.presentation.util.Tab = when (id) {
        NavTabId.LIBRARY -> LibraryTab
        NavTabId.UPDATES -> UpdatesTab
        NavTabId.HISTORY -> HistoryTab
        NavTabId.BROWSE -> BrowseTab
        NavTabId.FAVORITES -> FavoritesTab
        NavTabId.MORE -> MoreTab
    }
    // MIKO <--

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow

        // SY -->
        val scope = rememberCoroutineScope()
        val alwaysShowLabel by remember {
            Injekt.get<UiPreferences>().bottomBarLabels().asState(scope)
        }
        // SY <--

        // MIKO -->
        val uiPreferences = remember { Injekt.get<UiPreferences>() }
        val navPreset by remember { uiPreferences.bottomNavPreset().asState(scope) }
        val showNavUpdates by remember { uiPreferences.showNavUpdates().asState(scope) }
        val showNavHistory by remember { uiPreferences.showNavHistory().asState(scope) }
        val tabs = remember(navPreset, showNavUpdates, showNavHistory) {
            resolveNavTabs(navPreset, showNavUpdates, showNavHistory).map(::tabOf)
        }
        // The first tab of the preset is the home tab: initial destination and back target.
        val homeTab = tabs.first()
        // F-33: a medium-width window (landscape phone, split tablet) gets the rail as well
        val tabletUiMode by remember { uiPreferences.tabletUiMode().asState(scope) }
        val configuration = LocalConfiguration.current
        val showNavRail = useNavigationRail(
            tabletUi = isTabletUi(),
            mode = tabletUiMode,
            windowWidthDp = configuration.screenWidthDp,
            windowHeightDp = configuration.screenHeightDp,
            tabCount = tabs.size,
            fontScale = LocalDensity.current.fontScale,
        )
        // Annex request 2: "Classic" is the bar/rail below; the other styles live in ui/home/nav.
        val navStyle = rememberNavStyle()
        val mikoNav = rememberMikoNavController()
        // MIKO <--

        TabNavigator(
            tab = /* MIKO --> */ homeTab /* MIKO <-- */,
            key = TAB_NAVIGATOR_KEY,
        ) { tabNavigator ->
            // Provide usable navigator to content screen
            CompositionLocalProvider(LocalNavigator provides navigator) {
                // MIKO --> shared by the classic bar and the Miko styles (was inside bottomBar)
                val bottomNavVisible by produceState(initialValue = true) {
                    showBottomNavEvent.receiveAsFlow().collectLatest { value = it }
                }
                // MIKO <--
                Scaffold(
                    startBar = {
                        if (/* MIKO --> */ showNavRail && navStyle == NavStyle.CLASSIC /* MIKO <-- */) {
                            // MIKO -->
                            val railSlotPx = with(LocalDensity.current) { NavRailSlotWidth.roundToPx() }
                            val labelSize = rememberNavLabelSize(tabs, railSlotPx)
                            val showAllLabels = labelSize.showAllLabels(alwaysShowLabel)
                            // MIKO <--
                            NavigationRail {
                                // MIKO: `tabs` already honours the preset, no isEnabled() filter needed
                                tabs.fastForEach {
                                    NavigationRailItem(
                                        it,
                                        // SY -->
                                        showAllLabels,
                                        // SY <--
                                        labelSize.fontSize,
                                    )
                                }
                            }
                        }
                        // MIKO -->
                        MikoNavStartBar(style = navStyle, tabs = tabs, visible = bottomNavVisible)
                        // MIKO <--
                    },
                    bottomBar = {
                        if (/* MIKO --> */ !showNavRail && navStyle == NavStyle.CLASSIC /* MIKO <-- */) {
                            AnimatedVisibility(
                                visible = bottomNavVisible,
                                enter = expandVertically(),
                                exit = shrinkVertically(),
                            ) {
                                // MIKO --> R0.13: one label size for the whole bar, measured on its width
                                BoxWithConstraints {
                                    val labelSize = rememberNavLabelSize(tabs, constraints.maxWidth / tabs.size)
                                    val showAllLabels = labelSize.showAllLabels(alwaysShowLabel)
                                    // MIKO <--
                                    NavigationBar {
                                        // MIKO: `tabs` already honours the preset, no isEnabled() filter needed
                                        tabs.fastForEach {
                                            NavigationBarItem(
                                                it,
                                                // SY -->
                                                showAllLabels,
                                                // SY <--
                                                labelSize.fontSize,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        // MIKO -->
                        MikoNavBottomBar(
                            style = navStyle,
                            tabs = tabs,
                            visible = bottomNavVisible,
                            controller = mikoNav,
                        )
                        // MIKO <--
                    },
                    contentWindowInsets = WindowInsets(0),
                ) { contentPadding ->
                    Box(
                        modifier = Modifier
                            .padding(contentPadding)
                            .consumeWindowInsets(contentPadding),
                    ) {
                        // MIKO --> scroll, bottom room and the floating styles (annex request 2)
                        MikoNavContentHost(
                            style = navStyle,
                            tabs = tabs,
                            visible = bottomNavVisible,
                            controller = mikoNav,
                        ) {
                            // MIKO <--
                            AnimatedContent(
                                targetState = tabNavigator.current,
                                transitionSpec = {
                                    materialFadeThroughIn(
                                        initialScale = 1f,
                                        durationMillis = TAB_FADE_DURATION,
                                    ) togetherWith
                                        materialFadeThroughOut(durationMillis = TAB_FADE_DURATION)
                                },
                                label = "tabContent",
                                contentKey = { it.key },
                            ) {
                                tabNavigator.saveableState(key = "currentTab", it) {
                                    it.Content()
                                }
                            }
                            // MIKO -->
                        }
                        // MIKO <--
                    }
                }
            }

            val goToLibraryTab = { tabNavigator.current = LibraryTab }
            // MIKO -->
            // Back goes to the first tab of the preset, not necessarily Library.
            BackHandler(
                enabled = tabNavigator.current != homeTab,
                onBack = { tabNavigator.current = homeTab },
            )

            // A preset change can leave the current tab off the bar: fall back to the home tab.
            LaunchedEffect(tabs) {
                val current = tabNavigator.current
                if (tabs.none { it::class == current::class }) {
                    tabNavigator.current = homeTab
                }
            }

            // Read inside the long-lived collectors below, which are not restarted on preset change.
            val currentTabs by rememberUpdatedState(tabs)
            // MIKO <--

            LaunchedEffect(Unit) {
                launch {
                    librarySearchEvent.receiveAsFlow().collectLatest {
                        goToLibraryTab()
                        LibraryTab.search(it)
                    }
                }
                launch {
                    openTabEvent.receiveAsFlow().collectLatest {
                        val target: eu.kanade.presentation.util.Tab = when (it) {
                            is Tab.Library -> LibraryTab
                            Tab.Updates -> UpdatesTab
                            Tab.History -> HistoryTab
                            is Tab.Browse -> {
                                if (it.toExtensions) {
                                    BrowseTab.showExtension()
                                }
                                BrowseTab
                            }
                            // MIKO --> C18: Favorites is a first-level tab now
                            Tab.Favorites -> FavoritesTab
                            // MIKO <--
                            is Tab.More -> MoreTab
                        }
                        // MIKO -->
                        // Tabs hidden by the preset are still reachable: push them like MoreScreen does.
                        if (target in currentTabs) {
                            tabNavigator.current = target
                        } else if (target == FavoritesTab) {
                            // R0.13: off the bar (STANDARD); the pushed screen has a back arrow.
                            navigator.push(FavoritesScreen())
                        } else {
                            navigator.push(target)
                        }
                        // MIKO <--

                        if (it is Tab.Library && it.mangaIdToOpen != null) {
                            navigator.push(MangaScreen(it.mangaIdToOpen))
                        }
                        if (it is Tab.More) {
                            if (it.toDownloads) {
                                navigator.push(DownloadQueueScreen)
                                // KMK -->
                            } else if (it.toLibraryUpdateErrors) {
                                navigator.push(LibraryUpdateErrorScreen())
                                // KMK <--
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun RowScope.NavigationBarItem(
        tab: eu.kanade.presentation.util.Tab,
        // SY -->
        alwaysShowLabel: Boolean,
        // SY <--
        // MIKO -->
        labelFontSize: TextUnit = TextUnit.Unspecified,
        // MIKO <--
    ) {
        val tabNavigator = LocalTabNavigator.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val selected = tabNavigator.current::class == tab::class
        NavigationBarItem(
            selected = selected,
            onClick = {
                if (!selected) {
                    tabNavigator.current = tab
                } else {
                    scope.launch { tab.onReselect(navigator) }
                }
            },
            icon = { NavigationIconItem(tab) },
            // MIKO: R0.13, shrink to fit instead of cutting the word
            label = { NavLabel(tab.options.title, labelFontSize) },
            alwaysShowLabel = /* SY --> */alwaysShowLabel, /* SY <-- */
        )
    }

    @Composable
    fun NavigationRailItem(
        tab: eu.kanade.presentation.util.Tab,
        // SY -->
        alwaysShowLabel: Boolean,
        // SY <--
        // MIKO -->
        labelFontSize: TextUnit = TextUnit.Unspecified,
        // MIKO <--
    ) {
        val tabNavigator = LocalTabNavigator.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val selected = tabNavigator.current::class == tab::class
        NavigationRailItem(
            selected = selected,
            onClick = {
                if (!selected) {
                    tabNavigator.current = tab
                } else {
                    scope.launch { tab.onReselect(navigator) }
                }
            },
            icon = { NavigationIconItem(tab) },
            // MIKO: R0.13, shrink to fit instead of cutting the word
            label = { NavLabel(tab.options.title, labelFontSize) },
            alwaysShowLabel = /* SY --> */alwaysShowLabel, /* SY <-- */
        )
    }

    // MIKO -->
    /**
     * R0.13 (C3-08): tab label at the bar-wide [fontSize] from [rememberNavLabelSize], so every
     * label has the same size. 2 dp of padding on each side keeps at least 4 dp between labels.
     */
    @Composable
    private fun NavLabel(title: String, fontSize: TextUnit) {
        val style = MaterialTheme.typography.labelLarge
        val color = LocalContentColor.current
        BasicText(
            text = title,
            modifier = Modifier.padding(horizontal = NavLabelHorizontalPadding),
            style = if (fontSize.isSpecified) style.copy(fontSize = fontSize) else style,
            color = { color },
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }

    /** Shared label size of the bar; [allFit] is false when even [NavLabelMinFontSize] is too big. */
    private class NavLabelSize(val fontSize: TextUnit, val allFit: Boolean) {
        /** Above font scale 1.15, labels that still do not fit are shown for the selected item only. */
        fun showAllLabels(alwaysShowLabel: Boolean, fontScale: Float): Boolean =
            alwaysShowLabel && (allFit || fontScale <= LABEL_FALLBACK_FONT_SCALE)
    }

    @Composable
    private fun NavLabelSize.showAllLabels(alwaysShowLabel: Boolean): Boolean =
        showAllLabels(alwaysShowLabel, LocalDensity.current.fontScale)

    /**
     * One font size for every label of the bar (same approach as the details action row): the
     * largest size, up to labelLarge scaled by the user's font scale, at which the widest label
     * fits [slotWidthPx] minus its padding. Measured again only when the labels, the slot width,
     * the text style or the density (font scale included) change.
     */
    @Composable
    private fun rememberNavLabelSize(
        tabs: List<eu.kanade.presentation.util.Tab>,
        slotWidthPx: Int,
    ): NavLabelSize {
        val titles = tabs.map { tab -> key(tab) { tab.options.title } }
        val textMeasurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val style = MaterialTheme.typography.labelLarge
        return remember(titles, slotWidthPx, style, density, textMeasurer) {
            val maxSize = style.fontSize
            val fitPx = slotWidthPx - with(density) { ((NavLabelHorizontalPadding + NavLabelSafetyMargin) * 2).toPx() }
            val widestPx = titles.maxOfOrNull { title ->
                textMeasurer.measure(title, style, softWrap = false, maxLines = 1).size.width
            } ?: 0
            when {
                widestPx <= 0 || widestPx <= fitPx -> NavLabelSize(maxSize, allFit = true)
                fitPx <= 0f -> NavLabelSize(NavLabelMinFontSize, allFit = false)
                else -> {
                    val fitted = maxSize * (fitPx / widestPx)
                    if (fitted.value >= NavLabelMinFontSize.value) {
                        NavLabelSize(fitted, allFit = true)
                    } else {
                        NavLabelSize(NavLabelMinFontSize, allFit = false)
                    }
                }
            }
        }
    }
    // MIKO <--

    @Composable
    private fun NavigationIconItem(tab: eu.kanade.presentation.util.Tab) {
        BadgedBox(
            badge = {
                when {
                    tab is UpdatesTab -> {
                        val count by produceState(initialValue = 0) {
                            val pref = Injekt.get<LibraryPreferences>()
                            combine(
                                pref.newShowUpdatesCount().changes(),
                                // MIKO --> F-31: the rows of the list's "Today" group, not a running total
                                UpdatesBadgeCounter().count(),
                                // MIKO <--
                            ) { show, count -> if (show) count else 0 }
                                .collectLatest { value = it }
                        }
                        if (count > 0) {
                            Badge {
                                val desc = pluralStringResource(
                                    MR.plurals.notification_chapters_generic,
                                    count = count,
                                    count,
                                )
                                Text(
                                    text = count.toString(),
                                    modifier = Modifier.semantics { contentDescription = desc },
                                )
                            }
                        }
                    }
                    BrowseTab::class.isInstance(tab) -> {
                        val count by produceState(initialValue = 0) {
                            Injekt.get<SourcePreferences>().extensionUpdatesCount().changes()
                                .collectLatest { value = it }
                        }
                        if (count > 0) {
                            Badge {
                                val desc = pluralStringResource(
                                    MR.plurals.update_check_notification_ext_updates,
                                    count = count,
                                    count,
                                )
                                Text(
                                    text = count.toString(),
                                    modifier = Modifier.semantics { contentDescription = desc },
                                )
                            }
                        }
                    }
                }
            },
        ) {
            Icon(
                painter = tab.options.icon!!,
                contentDescription = tab.options.title,
                // TODO: https://issuetracker.google.com/u/0/issues/316327367
                tint = LocalContentColor.current,
            )
        }
    }

    suspend fun search(query: String) {
        librarySearchEvent.send(query)
    }

    suspend fun openTab(tab: Tab) {
        openTabEvent.send(tab)
    }

    suspend fun showBottomNav(show: Boolean) {
        showBottomNavEvent.send(show)
    }

    sealed interface Tab {
        data class Library(val mangaIdToOpen: Long? = null) : Tab
        data object Updates : Tab
        data object History : Tab
        data class Browse(val toExtensions: Boolean = false) : Tab
        // MIKO --> C18: first-level tab; replaces More(toFavorites = true)
        data object Favorites : Tab
        // MIKO <--
        data class More(
            val toDownloads: Boolean,
            // KMK -->
            val toLibraryUpdateErrors: Boolean = false,
            // KMK <--
        ) : Tab
    }
}
