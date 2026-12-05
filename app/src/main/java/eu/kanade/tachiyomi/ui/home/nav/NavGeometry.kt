package eu.kanade.tachiyomi.ui.home.nav

import eu.kanade.domain.ui.NavStylePreferences
import eu.kanade.domain.ui.model.NavFabPosition
import eu.kanade.domain.ui.model.NavStyle
import kotlin.math.roundToInt

// MIKO --> Annex request 2: the pure part of the navigation styles (positions, snapping, scroll),
// kept free of Compose so it is unit-tested (`NavGeometryTest`).

/** A position inside a free area, 0..1 on each axis: 0,0 is the top start corner. */
data class NavFraction(val x: Float, val y: Float) {

    /** Stored as "x,y" with a dot, whatever the locale. */
    fun encode(): String = "${round3(x)},${round3(y)}"

    companion object {
        /** Null for an empty, malformed or non-finite value; out-of-range values are clamped. */
        fun decode(raw: String): NavFraction? {
            val parts = raw.split(',')
            if (parts.size != 2) return null
            val x = parts[0].trim().toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
            val y = parts[1].trim().toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
            return NavFraction(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
        }

        private fun round3(value: Float): Float = (value * 1000f).roundToInt() / 1000f
    }
}

/**
 * The five places a dragged section button snaps to: the bottom corners, the bottom centre and the
 * middle of the side edges. Fractions are measured inside the free band ([freeFabArea]), the lower
 * part of the window, so the middle of a side edge sits in the lower half of the screen and no
 * zone reaches the top app bar or its tabs (r5: at the top right the button hid Explore's
 * "Migrate" tab and the end of the search field).
 */
enum class NavFabZone(val fraction: NavFraction) {
    MIDDLE_START(NavFraction(0f, 0.5f)),
    MIDDLE_END(NavFraction(1f, 0.5f)),
    BOTTOM_START(NavFraction(0f, 1f)),
    BOTTOM_CENTER(NavFraction(0.5f, 1f)),
    BOTTOM_END(NavFraction(1f, 1f)),
    ;

    val isBottom: Boolean get() = fraction.y == 1f

    /**
     * Where the zone sits on the whole screen (0..1 each way) for the settings sketch: the free
     * band is the lower half, so its middle is three quarters down.
     */
    val screenFraction: NavFraction get() = NavFraction(fraction.x, 0.5f + fraction.y / 2f)

    /** The same zone on the other side (TalkBack's "Move to the other side"); centres stay. */
    fun mirrored(): NavFabZone = entries.first {
        it.fraction == NavFraction(1f - fraction.x, fraction.y)
    }

    companion object {
        /**
         * The zone nearest to [fraction], measured in pixels of a [width] × [height] area so a
         * wide window does not pull everything to the top and bottom edges.
         */
        fun nearest(fraction: NavFraction, width: Float, height: Float): NavFabZone = entries.minBy { zone ->
            val dx = (zone.fraction.x - fraction.x) * width
            val dy = (zone.fraction.y - fraction.y) * height
            dx * dx + dy * dy
        }

        /**
         * A stored free position brought back into the allowed zones. Values saved before the band
         * existed (1.4.0 had top corners and a top centre) move down: a top corner to the middle
         * of its side edge, the top centre to the bottom centre; anything else snaps to the nearest.
         */
        fun clamp(stored: NavFraction): NavFabZone {
            entries.firstOrNull { it.fraction == stored }?.let { return it }
            if (stored.y >= 0.5f) return nearest(stored, 1f, 1f)
            return when {
                stored.x < 1f / 3f -> MIDDLE_START
                stored.x > 2f / 3f -> MIDDLE_END
                else -> BOTTOM_CENTER
            }
        }

        /** The zone the button uses for a [position]; [FREE] reads the stored [free] value. */
        fun of(position: NavFabPosition, free: String): NavFabZone = when (position) {
            NavFabPosition.CENTER -> BOTTOM_CENTER
            NavFabPosition.BOTTOM_START -> BOTTOM_START
            NavFabPosition.BOTTOM_END -> BOTTOM_END
            NavFabPosition.FREE -> NavFraction.decode(free)?.let(::clamp) ?: BOTTOM_CENTER
        }
    }
}

/** A rectangle in pixels; [right] and [bottom] are exclusive. */
data class NavRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
}

/** A point in pixels. */
data class NavPoint(val x: Int, val y: Int)

/** Top start corner of a [width] × [height] control at [fraction] of [area], never outside it. */
fun placeInArea(fraction: NavFraction, width: Int, height: Int, area: NavRect): NavPoint = NavPoint(
    x = area.left + ((area.width - width).coerceAtLeast(0) * fraction.x.coerceIn(0f, 1f)).roundToInt(),
    y = area.top + ((area.height - height).coerceAtLeast(0) * fraction.y.coerceIn(0f, 1f)).roundToInt(),
)

/** The inverse of [placeInArea]: the fraction of a control whose top start corner is at [point]. */
fun fractionInArea(point: NavPoint, width: Int, height: Int, area: NavRect): NavFraction {
    val freeX = area.width - width
    val freeY = area.height - height
    return NavFraction(
        x = if (freeX <= 0) 0.5f else ((point.x - area.left).toFloat() / freeX).coerceIn(0f, 1f),
        y = if (freeY <= 0) 0.5f else ((point.y - area.top).toFloat() / freeY).coerceIn(0f, 1f),
    )
}

/**
 * The band the 2E button may be dragged in: [window] (already inside the safe and gesture insets
 * and the screen margin) from its vertical middle down, and never higher than [topReserve] below
 * its top (top app bar plus a tab row), so it cannot cover screen controls. The band always keeps
 * room for a [buttonHeight] tall button.
 */
fun freeFabArea(window: NavRect, topReserve: Int, buttonHeight: Int): NavRect {
    val top = maxOf(window.top + topReserve, window.top + window.height / 2)
        .coerceAtMost(window.bottom - buttonHeight)
        .coerceAtLeast(window.top)
    return NavRect(window.left, top, window.right, window.bottom)
}

/** Which way the destinations of the 2E menu unfold from the button. */
enum class NavMenuDirection { UP, DOWN }

/** How the menu lines up with the button: from its start edge, its centre or its end edge. */
enum class NavMenuAlign { START, CENTER, END }

/** Every zone sits in the lower band, so the menu opens upwards; downwards stays for a band at the top. */
fun menuDirection(zone: NavFabZone): NavMenuDirection =
    if (zone.fraction.y >= 0.5f) NavMenuDirection.UP else NavMenuDirection.DOWN

fun menuAlign(zone: NavFabZone): NavMenuAlign = when (zone.fraction.x) {
    0f -> NavMenuAlign.START
    1f -> NavMenuAlign.END
    else -> NavMenuAlign.CENTER
}

/**
 * Top start corner of a menu of [menuWidth] × [menuHeight] that contains the button at [button]
 * (its bottom edge when it opens [NavMenuDirection.UP], its top edge otherwise), clamped into
 * [area] so no destination is ever off-screen.
 */
fun placeMenu(
    button: NavRect,
    menuWidth: Int,
    menuHeight: Int,
    direction: NavMenuDirection,
    align: NavMenuAlign,
    area: NavRect,
): NavPoint {
    val x = when (align) {
        NavMenuAlign.START -> button.left
        NavMenuAlign.CENTER -> button.left + (button.width - menuWidth) / 2
        NavMenuAlign.END -> button.right - menuWidth
    }
    val y = when (direction) {
        NavMenuDirection.UP -> button.bottom - menuHeight
        NavMenuDirection.DOWN -> button.top
    }
    return NavPoint(
        x = x.coerceIn(area.left, (area.right - menuWidth).coerceAtLeast(area.left)),
        y = y.coerceIn(area.top, (area.bottom - menuHeight).coerceAtLeast(area.top)),
    )
}

/** The tallest the menu may grow from the button without leaving [area]. */
fun menuMaxHeight(button: NavRect, direction: NavMenuDirection, area: NavRect): Int = when (direction) {
    NavMenuDirection.UP -> button.bottom - area.top
    NavMenuDirection.DOWN -> area.bottom - button.top
}.coerceAtLeast(0)

/** Which third of the width a screen's own floating action button sits in. */
enum class NavSide { START, CENTER, END }

/** [centerX] is the FAB's centre from the start edge of a [width] wide window. */
fun sideOf(centerX: Float, width: Float): NavSide = when {
    width <= 0f -> NavSide.END
    centerX < width / 3f -> NavSide.START
    centerX > width * 2f / 3f -> NavSide.END
    else -> NavSide.CENTER
}

/**
 * Moves the section button to the other bottom corner while the screen shows its own FAB on the
 * same side, so the two never overlap. FABs live at the bottom, so other zones are left alone.
 */
fun avoidOwnFab(zone: NavFabZone, ownFabSide: NavSide?): NavFabZone = when {
    ownFabSide == null || !zone.isBottom -> zone
    zone == NavFabZone.BOTTOM_END && ownFabSide == NavSide.END -> NavFabZone.BOTTOM_START
    zone == NavFabZone.BOTTOM_START && ownFabSide == NavSide.START -> NavFabZone.BOTTOM_END
    zone == NavFabZone.BOTTOM_CENTER && ownFabSide == NavSide.CENTER -> NavFabZone.BOTTOM_START
    else -> zone
}

/** A stored edge-tab offset, or the default when it is not a usable number. */
fun clampEdgeOffset(offset: Float): Float =
    if (offset.isFinite()) offset.coerceIn(0f, 1f) else NavStylePreferences.DEFAULT_EDGE_OFFSET

/** The 2A tab nudges only while it is on, motion is allowed and it was opened fewer than 5 times. */
fun shouldNudgeEdgeTab(enabled: Boolean, openCount: Int, reducedMotion: Boolean): Boolean =
    enabled && !reducedMotion && openCount < NavStylePreferences.EDGE_NUDGE_MAX_OPENINGS

/**
 * Width in dp of the 2A tab before the nudge: a 12 dp sliver at rest, which stays inside the 16 dp
 * start padding of list rows, and the annex's 24 dp tab (with its arrow) while it is touched or
 * dragged, or always while TalkBack is on.
 */
fun edgeTabWidthDp(active: Boolean, touchExploration: Boolean): Float =
    if (active || touchExploration) 24f else 12f

/** 2C and 2D collapse on scroll only when the user allows it and TalkBack is off. */
fun canCollapseOnScroll(enabled: Boolean, touchExploration: Boolean): Boolean = enabled && !touchExploration

/**
 * One step of hide-on-scroll. [delta] is the vertical scroll the content consumed or offered
 * (negative while the list moves up, i.e. the user scrolls down). Movement in one direction is
 * summed and must pass [threshold] before the state flips; a change of direction starts over.
 *
 * @return the new collapsed state and the new running sum.
 */
fun nextCollapsed(collapsed: Boolean, accumulated: Float, delta: Float, threshold: Float): Pair<Boolean, Float> {
    if (delta == 0f) return collapsed to accumulated
    val sum = if (accumulated == 0f || (accumulated < 0f) == (delta < 0f)) accumulated + delta else delta
    return when {
        sum <= -threshold -> true to 0f
        sum >= threshold -> false to 0f
        else -> collapsed to sum
    }
}

/**
 * Bottom space, in dp, the lists under a floating style add so their last row is never covered:
 * the 2C toolbar (64 dp, 16 dp above the system bar, 16 dp of air: the annex's 96 dp) and the 2E
 * button when it sits on the bottom edge (56 + 16 + 16). The other styles take room in the
 * layout, or float on a side edge, and need none.
 */
fun floatingNavBottomInsetDp(style: NavStyle, fabZone: NavFabZone, visible: Boolean): Float = when {
    !visible -> 0f
    style == NavStyle.FLOATING_TOOLBAR -> 96f
    style == NavStyle.FAB_MENU && fabZone.isBottom -> 88f
    else -> 0f
}

/**
 * The 2C toolbar shows the current destination in the middle and the others around it, so the
 * pill it shrinks to is the current one. Returns the destinations before and after [current].
 */
fun <T> splitAroundCurrent(items: List<T>, current: T): Pair<List<T>, List<T>> {
    val index = items.indexOf(current)
    if (index < 0) return items to emptyList()
    return items.subList(0, index) to items.subList(index + 1, items.size)
}

/**
 * Vertical offset in dp of one of the 2E button's "…" dots at [cycle] (0..1) of a wave, after the
 * annex keyframes: still until 60 %, up 4 dp at 72 %, down 1 dp at 84 %, back at rest.
 */
fun dotWaveOffsetDp(cycle: Float): Float = when {
    cycle <= 0.6f -> 0f
    cycle <= 0.72f -> lerp(0f, -4f, (cycle - 0.6f) / 0.12f)
    cycle <= 0.84f -> lerp(-4f, 1f, (cycle - 0.72f) / 0.12f)
    cycle < 1f -> lerp(1f, 0f, (cycle - 0.84f) / 0.16f)
    else -> 0f
}

private fun lerp(from: Float, to: Float, fraction: Float): Float = from + (to - from) * fraction

/** What TalkBack reads for a destination: its name, then its badge ("Updates, 3 new chapters"). */
fun navItemDescription(title: String, badge: String?): String =
    if (badge.isNullOrBlank()) title else "$title, $badge"

/**
 * What TalkBack reads for a collapsed control that names only the [current] destination (the 2E
 * button, the shrunk 2C pill): that, then each other destination with a badge, as the small dot
 * on the control shows ("Navigation, Library. Updates, 3 new chapters").
 */
fun navSummaryDescription(current: String, others: List<String>): String =
    (listOf(current) + others).filter { it.isNotBlank() }.joinToString(". ")
// MIKO <--
