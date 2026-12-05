package eu.kanade.domain.ui.model

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.miko.MKMR

// MIKO --> Annex request 2: how the navigation is drawn, independent of which tabs it holds.

/**
 * How the first-level destinations are drawn. The destinations and their order always come from
 * the navigation preset ([NavPreset] through [resolveNavTabs]); a style only changes the shape.
 *
 * The ids follow the annex ("2A" … "2E"); the enum names are stable stored values.
 */
enum class NavStyle(val titleRes: StringResource, val summaryRes: StringResource) {
    /** Today: the bottom bar on phones, the 80 dp rail on wide windows (`useNavigationRail`). */
    CLASSIC(MKMR.strings.nav_style_classic, MKMR.strings.nav_style_classic_summary),

    /** 2A: a 24 dp tab on the screen edge that opens the expanded rail as a modal layer. */
    EDGE_TAB(MKMR.strings.nav_style_edge_tab, MKMR.strings.nav_style_edge_tab_summary),

    /** 2B: a 56 dp icons-only rail with a menu button that opens the expanded rail with labels. */
    COLLAPSIBLE_RAIL(MKMR.strings.nav_style_collapsible_rail, MKMR.strings.nav_style_collapsible_rail_summary),

    /** 2C: a floating toolbar at the bottom that shrinks to a pill with the current section. */
    FLOATING_TOOLBAR(MKMR.strings.nav_style_floating_toolbar, MKMR.strings.nav_style_floating_toolbar_summary),

    /** 2D: the 64 dp short navigation bar that hides while scrolling down. */
    SHORT_BAR(MKMR.strings.nav_style_short_bar, MKMR.strings.nav_style_short_bar_summary),

    /** 2E: one round button (Miko mark, umbrella or the section's icon) that opens a menu of every destination. */
    FAB_MENU(MKMR.strings.nav_style_fab_menu, MKMR.strings.nav_style_fab_menu_summary),
}

/** Fresh installs start with the section button; upgrades are pinned to [NavStyle.CLASSIC]. */
val DEFAULT_NAV_STYLE = NavStyle.FAB_MENU

/** The value an upgrade writes: [NavStyle.CLASSIC] while the user never picked a style. */
fun navStyleToPinOnUpgrade(isSet: Boolean): NavStyle? = if (isSet) null else NavStyle.CLASSIC

/** Where the 2E section button sits. [FREE] is wherever the user dragged it (see `NavFabGeometry`). */
enum class NavFabPosition(val titleRes: StringResource) {
    CENTER(MKMR.strings.nav_position_center),
    BOTTOM_START(MKMR.strings.nav_position_bottom_start),
    BOTTOM_END(MKMR.strings.nav_position_bottom_end),
    FREE(MKMR.strings.nav_position_free),
}

/** What the collapsed 2E button shows. Only [SECTION] changes with the destination. */
enum class NavFabIcon(val titleRes: StringResource) {
    /** The Miko torii mark (the brand drawable `ic_komikku`). */
    MIKO(MKMR.strings.nav_fab_icon_miko),

    /** A wagasa: Material's umbrella glyph. */
    UMBRELLA(MKMR.strings.nav_fab_icon_umbrella),

    /** The current destination's own icon, with its badge number. */
    SECTION(MKMR.strings.nav_fab_icon_section),
}

/**
 * Whether the collapsed 2E button draws its small badge dot. With [NavFabIcon.SECTION] the
 * current destination's badge number sits on its icon, so only the other destinations count;
 * the Miko mark and the umbrella carry no number, so the current destination's badge joins them.
 */
fun showsFabBadgeDot(icon: NavFabIcon, currentHasBadge: Boolean, othersHaveBadges: Boolean): Boolean =
    othersHaveBadges || (currentHasBadge && icon != NavFabIcon.SECTION)

/** Where the 2C floating toolbar is anchored along the bottom edge. */
enum class NavToolbarAnchor(val titleRes: StringResource) {
    START(MKMR.strings.nav_anchor_start),
    CENTER(MKMR.strings.nav_position_center),
    END(MKMR.strings.nav_anchor_end),
}

/** Which edge holds the 2A tab. */
enum class NavEdgeSide(val titleRes: StringResource) {
    START(MKMR.strings.nav_anchor_start),
    END(MKMR.strings.nav_anchor_end),
}
// MIKO <--
