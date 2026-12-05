package eu.kanade.domain.ui

import eu.kanade.domain.ui.model.DEFAULT_NAV_STYLE
import eu.kanade.domain.ui.model.NavEdgeSide
import eu.kanade.domain.ui.model.NavFabIcon
import eu.kanade.domain.ui.model.NavFabPosition
import eu.kanade.domain.ui.model.NavToolbarAnchor
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum

// MIKO --> Annex request 2: navigation style and its per-style options.

/**
 * Settings › Appearance › Buttons and navigation › Navigation. Kept apart from [UiPreferences] so
 * the upstream class stays untouched. Positions are stored as fractions of the free area, one per
 * orientation, so they survive rotation and other screen sizes (see `NavFabGeometry`).
 */
class NavStylePreferences(private val preferenceStore: PreferenceStore) {

    /** New installs get [DEFAULT_NAV_STYLE]; `NavStyleLegacyDefaultMigration` pins upgrades to classic. */
    fun navStyle() = preferenceStore.getEnum("pref_nav_style", DEFAULT_NAV_STYLE)

    // 2E: section button
    fun fabPosition() = preferenceStore.getEnum("pref_nav_fab_position", NavFabPosition.CENTER)

    /** "x,y" fractions of the dragged button, or empty before the first drag. */
    fun fabFreePosition(landscape: Boolean) = preferenceStore.getString(
        if (landscape) "pref_nav_fab_free_landscape" else "pref_nav_fab_free_portrait",
        "",
    )

    fun fabIcon() = preferenceStore.getEnum("pref_nav_fab_icon", NavFabIcon.MIKO)

    // 2C: floating toolbar
    fun toolbarAnchor() = preferenceStore.getEnum("pref_nav_toolbar_anchor", NavToolbarAnchor.CENTER)

    fun toolbarShrinkOnScroll() = preferenceStore.getBoolean("pref_nav_toolbar_shrink", true)

    // 2A: edge tab
    fun edgeSide() = preferenceStore.getEnum("pref_nav_edge_side", NavEdgeSide.START)

    /** Vertical centre of the tab as a fraction of the free height (0 top, 1 bottom). */
    fun edgeOffset(landscape: Boolean) = preferenceStore.getFloat(
        if (landscape) "pref_nav_edge_offset_landscape" else "pref_nav_edge_offset_portrait",
        DEFAULT_EDGE_OFFSET,
    )

    fun edgeNudge() = preferenceStore.getBoolean("pref_nav_edge_nudge", true)

    /** How many times the edge tab was opened; the nudge stops at [EDGE_NUDGE_MAX_OPENINGS]. */
    fun edgeOpenCount() = preferenceStore.getInt(Preference.appStateKey("nav_edge_open_count"), 0)

    // 2B: collapsible rail
    fun railLabels() = preferenceStore.getBoolean("pref_nav_rail_labels", false)

    // 2D: short bar
    fun shortBarHideOnScroll() = preferenceStore.getBoolean("pref_nav_short_bar_hide", true)

    companion object {
        /** The annex mock: the tab sits at 56 % of the height, under the left thumb. */
        const val DEFAULT_EDGE_OFFSET = 0.56f
        const val EDGE_NUDGE_MAX_OPENINGS = 5
    }
}
// MIKO <--
