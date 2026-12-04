package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.core.preference.asState
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.browse.ExtensionStoresScreen
import eu.kanade.tachiyomi.ui.category.sources.SourceCategoryScreen
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.authenticate
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import mihon.domain.extension.interactor.GetExtensionStoreCountAsFlow
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

object SettingsBrowseScreen : SearchableSettings {
    @Suppress("unused")
    private fun readResolve(): Any = SettingsBrowseScreen

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.browse

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow

        val sourcePreferences = remember { Injekt.get<SourcePreferences>() }
        val getExtensionStoreCountAsFlow = remember { Injekt.get<GetExtensionStoreCountAsFlow>() }

        val reposCount by getExtensionStoreCountAsFlow().collectAsState(0)

        // SY -->
        val scope = rememberCoroutineScope()
        val hideFeedTab by remember { Injekt.get<UiPreferences>().hideFeedTab().asState(scope) }
        val uiPreferences = remember { Injekt.get<UiPreferences>() }
        // SY <--
        // KMK -->
        val relatedMangasInOverflow by uiPreferences.expandRelatedMangas().collectAsState()
        // KMK <--
        return listOf(
            // SY -->
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.label_sources),
                preferenceItems = persistentListOf(
                    // KMK -->
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.relatedMangas(),
                        title = stringResource(KMR.strings.pref_source_related_mangas),
                        subtitle = stringResource(KMR.strings.pref_source_related_mangas_summary),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = uiPreferences.expandRelatedMangas(),
                        title = stringResource(KMR.strings.pref_expand_related_mangas),
                        subtitle = stringResource(KMR.strings.pref_expand_related_mangas_summary),
                        enabled = sourcePreferences.relatedMangas().get(),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = uiPreferences.relatedMangasInOverflow(),
                        enabled = !relatedMangasInOverflow,
                        title = stringResource(KMR.strings.put_related_mangas_in_overflow),
                        subtitle = stringResource(KMR.strings.put_related_mangas_in_overflow_summary),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = uiPreferences.showHomeOnRelatedMangas(),
                        title = stringResource(KMR.strings.pref_show_home_on_related_mangas),
                        subtitle = stringResource(KMR.strings.pref_show_home_on_related_mangas_summary),
                        enabled = sourcePreferences.relatedMangas().get(),
                    ),
                    // KMK <--
                    run {
                        val count by sourcePreferences.sourcesTabCategories().collectAsState()
                        // MIKO -->
                        val activePreset by sourcePreferences.activeSourcePreset().collectAsState()
                        // §3.11: source categories are "Source groups"
                        val categoriesSubtitle =
                            pluralStringResource(MKMR.plurals.num_source_groups, count.size, count.size)
                        val activePresetSubtitle =
                            stringResource(MKMR.strings.source_preset_active, activePreset)
                        // MIKO <--
                        Preference.PreferenceItem.TextPreference(
                            // MIKO -->
                            title = stringResource(MKMR.strings.source_presets),
                            // MIKO <--
                            // MIKO -->
                            subtitle = if (activePreset.isEmpty()) {
                                categoriesSubtitle
                            } else {
                                "$categoriesSubtitle — $activePresetSubtitle"
                            },
                            // MIKO <--
                            onClick = {
                                navigator.push(SourceCategoryScreen())
                            },
                        )
                    },
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.sourcesTabCategoriesFilter(),
                        title = stringResource(SYMR.strings.pref_source_source_filtering),
                        subtitle = stringResource(SYMR.strings.pref_source_source_filtering_summery),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = uiPreferences.useNewSourceNavigation(),
                        title = stringResource(SYMR.strings.pref_source_navigation),
                        subtitle = stringResource(SYMR.strings.pref_source_navigation_summery),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.allowLocalSourceHiddenFolders(),
                        title = stringResource(SYMR.strings.pref_local_source_hidden_folders),
                        subtitle = stringResource(SYMR.strings.pref_local_source_hidden_folders_summery),
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                // MIKO: R0.13, "Portada" so it does not clash with the "Novedades" (Updates) tab
                title = stringResource(MKMR.strings.browse_feed_label),
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = uiPreferences.hideFeedTab(),
                        // MIKO: R0.13, the feed is "Portada" (es), not "Novedades"
                        title = stringResource(MKMR.strings.pref_hide_browse_feed),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = uiPreferences.feedTabInFront(),
                        // MIKO: R0.13, the feed is "Portada" (es), not "Novedades"
                        title = stringResource(MKMR.strings.pref_browse_feed_position),
                        subtitle = stringResource(MKMR.strings.pref_browse_feed_position_summary),
                        enabled = hideFeedTab.not(),
                    ),
                    // KMK -->
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.hideInLibraryFeedItems(),
                        title = stringResource(MR.strings.pref_hide_in_library_items),
                    ),
                    // KMK <--
                ),
            ),
            // SY <--
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.label_sources),
                preferenceItems = persistentListOf(
                    // MIKO -->
                    Preference.PreferenceItem.ListPreference(
                        preference = sourcePreferences.sourceMode(),
                        entries = persistentMapOf(
                            SourcePreferences.SourceMode.BOTH to stringResource(MKMR.strings.source_mode_both),
                            SourcePreferences.SourceMode.EXTENSIONS to stringResource(MKMR.strings.source_mode_extensions),
                            SourcePreferences.SourceMode.PARSERS to stringResource(MKMR.strings.source_mode_parsers),
                        ),
                        title = stringResource(MKMR.strings.pref_source_mode),
                        subtitle = stringResource(MKMR.strings.source_mode_summary),
                    ),
                    // R1.4: what a long-press does on a title in a catalog
                    Preference.PreferenceItem.ListPreference(
                        preference = sourcePreferences.catalogLongPress(),
                        entries = persistentMapOf(
                            SourcePreferences.CatalogLongPress.SELECT to
                                stringResource(MKMR.strings.pref_catalog_long_press_select),
                            SourcePreferences.CatalogLongPress.QUICK_ADD to
                                stringResource(MKMR.strings.pref_catalog_long_press_quick_add),
                        ),
                        title = stringResource(MKMR.strings.pref_catalog_long_press),
                        subtitleProvider = { value, entries ->
                            entries[value].orEmpty() + "\n" +
                                stringResource(MKMR.strings.pref_catalog_long_press_summary)
                        },
                    ),
                    // MIKO <--
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.hideInLibraryItems(),
                        title = stringResource(MR.strings.pref_hide_in_library_items),
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.extensionStores),
                        subtitle = pluralStringResource(MR.plurals.num_repos, reposCount.toInt(), reposCount),
                        onClick = {
                            navigator.push(ExtensionStoresScreen())
                        },
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_category_nsfw_content),
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.showNsfwSource(),
                        title = stringResource(MR.strings.pref_show_nsfw_source),
                        subtitle = stringResource(MR.strings.requires_app_restart),
                        onValueChanged = {
                            (context as FragmentActivity).authenticate(
                                title = context.stringResource(MR.strings.pref_category_nsfw_content),
                            )
                        },
                    ),
                    // MIKO -->
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.showAdultBuiltInSources(),
                        title = stringResource(MKMR.strings.pref_show_adult_built_in_sources),
                        subtitle = stringResource(MKMR.strings.pref_show_adult_built_in_sources_summary),
                        onValueChanged = {
                            (context as FragmentActivity).authenticate(
                                title = context.stringResource(MR.strings.pref_category_nsfw_content),
                            )
                        },
                    ),
                    // MIKO <--
                    Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.parental_controls_info)),
                ),
            ),
        )
    }
}
