package eu.kanade.tachiyomi.ui.home

import eu.kanade.domain.ui.model.TabletUiMode

// MIKO --> F-33 (R4.7, DESIGN-target "Window size classes"): a window at least 600 dp wide is a
// Material "medium" window and gets the navigation rail, not the bottom bar. Upstream only switches
// to the rail on its tablet layout (smallest width 700/720 dp), so a phone or a split tablet in
// landscape (768 x 436 dp) kept an 80 dp bar under content that is already short. Only the
// navigation follows this rule: every other `isTabletUi()` layout (two panes, sheets) is unchanged.

/** Narrowest window, in dp, that gets the rail on [TabletUiMode.AUTOMATIC]. */
const val NAV_RAIL_MIN_WINDOW_WIDTH_DP = 600

/** Height of one rail destination at font scale 1.0 (icon, indicator, label and spacing). */
private const val NAV_RAIL_ITEM_HEIGHT_DP = 64f

/** Height of one label line at font scale 1.0; it is the only part that grows with the font. */
private const val NAV_RAIL_LABEL_LINE_DP = 20f

/** The rail's own vertical padding. */
private const val NAV_RAIL_VERTICAL_PADDING_DP = 16f

/**
 * Whether the home screen shows the navigation rail instead of the bottom bar.
 *
 * - The tablet layout ([tabletUi], which already honours the user's "Tablet UI" choice) keeps the
 *   rail.
 * - Otherwise only [TabletUiMode.AUTOMATIC] can promote a window to the rail: "Never" means the
 *   user asked for the phone layout.
 * - The window must be at least [NAV_RAIL_MIN_WINDOW_WIDTH_DP] wide and tall enough for every
 *   destination at the current [fontScale]; the rail does not scroll, so a destination that does
 *   not fit would be cut, and the bar is kept instead.
 */
fun useNavigationRail(
    tabletUi: Boolean,
    mode: TabletUiMode,
    windowWidthDp: Int,
    windowHeightDp: Int,
    tabCount: Int,
    fontScale: Float,
): Boolean {
    if (tabletUi) return true
    if (mode != TabletUiMode.AUTOMATIC) return false
    if (windowWidthDp < NAV_RAIL_MIN_WINDOW_WIDTH_DP) return false
    return windowHeightDp >= navRailRequiredHeightDp(tabCount, fontScale)
}

/** Height the rail needs for [tabCount] destinations at [fontScale]. */
fun navRailRequiredHeightDp(tabCount: Int, fontScale: Float): Float {
    val labelGrowth = NAV_RAIL_LABEL_LINE_DP * (fontScale - 1f).coerceAtLeast(0f)
    return tabCount * (NAV_RAIL_ITEM_HEIGHT_DP + labelGrowth) + NAV_RAIL_VERTICAL_PADDING_DP
}
// MIKO <--
