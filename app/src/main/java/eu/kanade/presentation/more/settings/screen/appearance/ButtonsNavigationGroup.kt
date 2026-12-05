package eu.kanade.presentation.more.settings.screen.appearance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import eu.kanade.domain.ui.NavStylePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.NavEdgeSide
import eu.kanade.domain.ui.model.NavFabIcon
import eu.kanade.domain.ui.model.NavFabPosition
import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.domain.ui.model.NavToolbarAnchor
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.addButtonStylePreferenceItems
import eu.kanade.presentation.more.settings.widget.NavStylePreferenceWidget
import eu.kanade.presentation.more.settings.widget.NavStylePreview
import eu.kanade.tachiyomi.ui.home.nav.NavFabZone
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> Settings › Appearance › "Buttons and navigation". The group only lists rows; each row
// is a self-contained function returning its preference items, so other rows (the catalog's
// "Add" button) can join the group without touching the navigation row.

@Composable
fun getButtonsNavigationGroup(): Preference.PreferenceGroup = Preference.PreferenceGroup(
    title = stringResource(MKMR.strings.pref_group_buttons_navigation),
    preferenceItems = buildList {
        addAll(addButtonStylePreferenceItems(uiPreferences = remember { Injekt.get<UiPreferences>() }))
        addAll(navigationStylePreferenceItems())
    }.toImmutableList(),
)

/**
 * Annex request 2: the "Navigation" row (style dialog with live previews), followed by the
 * options of the chosen style only.
 */
@Composable
fun navigationStylePreferenceItems(): List<Preference.PreferenceItem<out Any, out Any>> {
    val preferences = remember { Injekt.get<NavStylePreferences>() }
    val style by preferences.navStyle().collectAsState()
    val fabPosition by preferences.fabPosition().collectAsState()
    val fabFree by preferences.fabFreePosition(landscape = false).collectAsState()
    val fabIcon by preferences.fabIcon().collectAsState()
    val toolbarAnchor by preferences.toolbarAnchor().collectAsState()
    val edgeSide by preferences.edgeSide().collectAsState()
    val railLabels by preferences.railLabels().collectAsState()
    val talkBackSummary = stringResource(MKMR.strings.pref_nav_collapse_talkback_summary)
    val freeSummary = stringResource(MKMR.strings.pref_nav_fab_position_free_summary)
    val title = stringResource(MKMR.strings.pref_nav_style)

    val styleRow = Preference.PreferenceItem.CustomPreference(title = title) {
        NavStylePreferenceWidget(
            title = title,
            value = style,
            onValueChange = { preferences.navStyle().set(it) },
            preview = { shown ->
                NavStylePreview(
                    style = shown,
                    fabZone = NavFabZone.of(fabPosition, fabFree),
                    fabIcon = fabIcon,
                    toolbarAnchor = toolbarAnchor,
                    edgeSide = edgeSide,
                    railLabels = railLabels,
                )
            },
        )
    }

    val options: List<Preference.PreferenceItem<out Any, out Any>> = when (style) {
        NavStyle.FAB_MENU -> listOf(
            Preference.PreferenceItem.ListPreference(
                preference = preferences.fabPosition(),
                entries = NavFabPosition.entries.associateWith { stringResource(it.titleRes) }.toImmutableMap(),
                title = stringResource(MKMR.strings.pref_nav_fab_position),
                // A format string for the default provider, not a typed lambda: a lambda taking
                // NavFabPosition crashed when its row briefly held another style's value (r6).
                subtitle = if (fabPosition == NavFabPosition.FREE) "%s · ${freeSummary.escapeFormat()}" else "%s",
            ),
            Preference.PreferenceItem.ListPreference(
                preference = preferences.fabIcon(),
                entries = NavFabIcon.entries.associateWith { stringResource(it.titleRes) }.toImmutableMap(),
                title = stringResource(MKMR.strings.pref_nav_fab_icon),
            ),
        )
        NavStyle.FLOATING_TOOLBAR -> listOf(
            Preference.PreferenceItem.ListPreference(
                preference = preferences.toolbarAnchor(),
                entries = NavToolbarAnchor.entries.associateWith { stringResource(it.titleRes) }.toImmutableMap(),
                title = stringResource(MKMR.strings.pref_nav_toolbar_anchor),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.toolbarShrinkOnScroll(),
                title = stringResource(MKMR.strings.pref_nav_toolbar_shrink),
                subtitle = talkBackSummary,
            ),
        )
        NavStyle.EDGE_TAB -> listOf(
            Preference.PreferenceItem.ListPreference(
                preference = preferences.edgeSide(),
                entries = NavEdgeSide.entries.associateWith { stringResource(it.titleRes) }.toImmutableMap(),
                title = stringResource(MKMR.strings.pref_nav_edge_side),
                subtitle = "%s · ${stringResource(MKMR.strings.pref_nav_edge_side_summary).escapeFormat()}",
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.edgeNudge(),
                title = stringResource(MKMR.strings.pref_nav_edge_nudge),
                subtitle = stringResource(MKMR.strings.pref_nav_edge_nudge_summary),
            ),
        )
        NavStyle.COLLAPSIBLE_RAIL -> listOf(
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.railLabels(),
                title = stringResource(MKMR.strings.pref_nav_rail_labels),
            ),
        )
        NavStyle.SHORT_BAR -> listOf(
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.shortBarHideOnScroll(),
                title = stringResource(MKMR.strings.pref_nav_short_bar_hide),
                subtitle = talkBackSummary,
            ),
        )
        NavStyle.CLASSIC -> emptyList()
    }

    return listOf(styleRow) + options
}

/** Text placed inside a `String.format` pattern keeps its own percent signs. */
private fun String.escapeFormat(): String = replace("%", "%%")
// MIKO <--
