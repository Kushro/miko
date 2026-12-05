package eu.kanade.tachiyomi.ui.home.nav

import eu.kanade.domain.ui.NavStylePreferences
import eu.kanade.domain.ui.model.NavFabPosition
import eu.kanade.domain.ui.model.NavStyle
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — annex request 2: positions, snapping, menu placement and hide-on-scroll. */
class NavGeometryTest {

    private val area = NavRect(left = 0, top = 100, right = 1000, bottom = 2100)

    @Test
    fun `a fraction survives a round trip and ignores the locale`() {
        val fraction = NavFraction(0.25f, 1f)
        NavFraction.decode(fraction.encode()) shouldBe fraction
        fraction.encode() shouldBe "0.25,1.0"
    }

    @Test
    fun `bad stored values decode to nothing and out-of-range ones are clamped`() {
        NavFraction.decode("") shouldBe null
        NavFraction.decode("0.5") shouldBe null
        NavFraction.decode("a,b") shouldBe null
        NavFraction.decode("NaN,0.5") shouldBe null
        NavFraction.decode("-1,2") shouldBe NavFraction(0f, 1f)
    }

    @Test
    fun `a drag snaps to the nearest bottom corner, bottom centre or side middle`() {
        NavFabZone.nearest(NavFraction(0.1f, 0.9f), 1000f, 2000f) shouldBe NavFabZone.BOTTOM_START
        NavFabZone.nearest(NavFraction(0.55f, 0.95f), 1000f, 2000f) shouldBe NavFabZone.BOTTOM_CENTER
        NavFabZone.nearest(NavFraction(0.9f, 0.45f), 1000f, 2000f) shouldBe NavFabZone.MIDDLE_END
        // The top of the band has no zone of its own: it goes to the nearer side.
        NavFabZone.nearest(NavFraction(0.6f, 0.1f), 1000f, 2000f) shouldBe NavFabZone.MIDDLE_END
    }

    @Test
    fun `the screen centre never stays in the centre`() {
        NavFabZone.nearest(NavFraction(0.5f, 0.5f), 1000f, 2000f).fraction shouldBe NavFraction(0f, 0.5f)
    }

    @Test
    fun `snapping is measured in pixels, so a wide window prefers the side edges`() {
        // 30 % across and 70 % down: on a 2000 × 800 band the left edge is 600 px away and the
        // bottom centre 400 × 240 px away, so it snaps down; on a tall phone it snaps to the side.
        NavFabZone.nearest(NavFraction(0.3f, 0.7f), 2000f, 800f) shouldBe NavFabZone.BOTTOM_CENTER
        NavFabZone.nearest(NavFraction(0.3f, 0.7f), 400f, 2000f) shouldBe NavFabZone.MIDDLE_START
    }

    @Test
    fun `fixed positions map to bottom zones and free reads the stored value`() {
        NavFabZone.of(NavFabPosition.CENTER, "") shouldBe NavFabZone.BOTTOM_CENTER
        NavFabZone.of(NavFabPosition.BOTTOM_START, "1,0") shouldBe NavFabZone.BOTTOM_START
        NavFabZone.of(NavFabPosition.FREE, "") shouldBe NavFabZone.BOTTOM_CENTER
        NavFabZone.of(NavFabPosition.FREE, "0.1,0.6") shouldBe NavFabZone.MIDDLE_START
    }

    @Test
    fun `free positions saved at the top move down into the band`() {
        NavFabZone.of(NavFabPosition.FREE, "1.0,0.0") shouldBe NavFabZone.MIDDLE_END
        NavFabZone.of(NavFabPosition.FREE, "0,0") shouldBe NavFabZone.MIDDLE_START
        NavFabZone.of(NavFabPosition.FREE, "0.5,0") shouldBe NavFabZone.BOTTOM_CENTER
        NavFabZone.of(NavFabPosition.FREE, "0.5,0.2") shouldBe NavFabZone.BOTTOM_CENTER
        NavFabZone.of(NavFabPosition.FREE, "1,0.5") shouldBe NavFabZone.MIDDLE_END
        NavFabZone.of(NavFabPosition.FREE, "0.9,0.95") shouldBe NavFabZone.BOTTOM_END
        NavFabZone.entries.forEach { NavFabZone.clamp(it.fraction) shouldBe it }
    }

    @Test
    fun `the free band is the lower half, below the top bar and tabs`() {
        val window = NavRect(left = 0, top = 100, right = 1000, bottom = 2100)
        val band = freeFabArea(window, topReserve = 168, buttonHeight = 84)
        band shouldBe NavRect(left = 0, top = 1100, right = 1000, bottom = 2100)
        NavFabZone.entries.forEach { zone ->
            placeInArea(zone.fraction, 225, 84, band).y shouldBeGreaterThanOrEqual window.top + 168
        }
    }

    @Test
    fun `on a short window the band starts under the tabs and still fits the button`() {
        // Landscape phone: the middle (190) is above the top bar and tabs (208), so they win.
        freeFabArea(NavRect(0, 40, 800, 340), topReserve = 168, buttonHeight = 84).top shouldBe 208
        // Too short for both: the button keeps its height, flush with the bottom.
        freeFabArea(NavRect(0, 40, 800, 140), topReserve = 168, buttonHeight = 84).top shouldBe 56
    }

    @Test
    fun `the settings sketch puts the band in the lower half of the screen`() {
        NavFabZone.MIDDLE_START.screenFraction shouldBe NavFraction(0f, 0.75f)
        NavFabZone.BOTTOM_END.screenFraction shouldBe NavFraction(1f, 1f)
    }

    @Test
    fun `a control is placed inside its area at any fraction`() {
        placeInArea(NavFraction(0f, 0f), 200, 100, area) shouldBe NavPoint(0, 100)
        placeInArea(NavFraction(1f, 1f), 200, 100, area) shouldBe NavPoint(800, 2000)
        placeInArea(NavFraction(0.5f, 1f), 200, 100, area) shouldBe NavPoint(400, 2000)
        // Wider than the area: pinned to its start instead of going off-screen.
        placeInArea(NavFraction(1f, 0f), 1200, 100, area) shouldBe NavPoint(0, 100)
    }

    @Test
    fun `placing and measuring a fraction are inverse`() {
        val fraction = NavFraction(0.25f, 0.75f)
        val point = placeInArea(fraction, 200, 100, area)
        fractionInArea(point, 200, 100, area) shouldBe fraction
        fractionInArea(NavPoint(-500, 9000), 200, 100, area) shouldBe NavFraction(0f, 1f)
    }

    @Test
    fun `the menu opens away from the edge the button sits on`() {
        menuDirection(NavFabZone.BOTTOM_CENTER) shouldBe NavMenuDirection.UP
        menuDirection(NavFabZone.MIDDLE_START) shouldBe NavMenuDirection.UP
        NavFabZone.entries.all { menuDirection(it) == NavMenuDirection.UP } shouldBe true
        menuAlign(NavFabZone.MIDDLE_END) shouldBe NavMenuAlign.END
        menuAlign(NavFabZone.BOTTOM_START) shouldBe NavMenuAlign.START
        menuAlign(NavFabZone.BOTTOM_CENTER) shouldBe NavMenuAlign.CENTER
    }

    @Test
    fun `the menu stays on screen`() {
        val button = NavRect(left = 850, top = 1950, right = 1000, bottom = 2006)
        // Opening upwards from the bottom end corner: its end edge follows the button.
        placeMenu(button, 300, 500, NavMenuDirection.UP, NavMenuAlign.END, area) shouldBe NavPoint(700, 1506)
        // Centred on a button near the edge: pushed back inside.
        placeMenu(button, 300, 500, NavMenuDirection.UP, NavMenuAlign.CENTER, area) shouldBe NavPoint(700, 1506)
        // Taller than the room above: clamped to the top of the area.
        placeMenu(button, 300, 5000, NavMenuDirection.UP, NavMenuAlign.END, area).y shouldBe 100
        val top = NavRect(left = 0, top = 100, right = 150, bottom = 156)
        placeMenu(top, 300, 500, NavMenuDirection.DOWN, NavMenuAlign.START, area) shouldBe NavPoint(0, 100)
        menuMaxHeight(top, NavMenuDirection.DOWN, area) shouldBe 2000
        menuMaxHeight(button, NavMenuDirection.UP, area) shouldBe 1906
    }

    @Test
    fun `the section button moves away from a screen's own FAB`() {
        sideOf(centerX = 950f, width = 1000f) shouldBe NavSide.END
        sideOf(centerX = 50f, width = 1000f) shouldBe NavSide.START
        avoidOwnFab(NavFabZone.BOTTOM_END, NavSide.END) shouldBe NavFabZone.BOTTOM_START
        avoidOwnFab(NavFabZone.BOTTOM_START, NavSide.START) shouldBe NavFabZone.BOTTOM_END
        avoidOwnFab(NavFabZone.BOTTOM_CENTER, NavSide.CENTER) shouldBe NavFabZone.BOTTOM_START
        avoidOwnFab(NavFabZone.BOTTOM_CENTER, NavSide.END) shouldBe NavFabZone.BOTTOM_CENTER
        avoidOwnFab(NavFabZone.MIDDLE_END, NavSide.END) shouldBe NavFabZone.MIDDLE_END
        avoidOwnFab(NavFabZone.BOTTOM_END, null) shouldBe NavFabZone.BOTTOM_END
    }

    @Test
    fun `the edge tab offset is clamped and the nudge stops after five openings`() {
        clampEdgeOffset(1.4f) shouldBe 1f
        clampEdgeOffset(Float.NaN) shouldBe NavStylePreferences.DEFAULT_EDGE_OFFSET
        shouldNudgeEdgeTab(enabled = true, openCount = 4, reducedMotion = false) shouldBe true
        shouldNudgeEdgeTab(enabled = true, openCount = 5, reducedMotion = false) shouldBe false
        shouldNudgeEdgeTab(enabled = true, openCount = 0, reducedMotion = true) shouldBe false
        shouldNudgeEdgeTab(enabled = false, openCount = 0, reducedMotion = false) shouldBe false
    }

    @Test
    fun `the edge tab is a sliver at rest and full width when touched or with TalkBack`() {
        edgeTabWidthDp(active = false, touchExploration = false) shouldBe 12f
        edgeTabWidthDp(active = true, touchExploration = false) shouldBe 24f
        edgeTabWidthDp(active = false, touchExploration = true) shouldBe 24f
    }

    @Test
    fun `nothing collapses while TalkBack is on`() {
        canCollapseOnScroll(enabled = true, touchExploration = true) shouldBe false
        canCollapseOnScroll(enabled = true, touchExploration = false) shouldBe true
        canCollapseOnScroll(enabled = false, touchExploration = false) shouldBe false
    }

    @Test
    fun `scrolling down past the threshold collapses and scrolling up brings it back`() {
        var state = false to 0f
        state = nextCollapsed(state.first, state.second, -10f, 24f)
        state shouldBe (false to -10f)
        state = nextCollapsed(state.first, state.second, -20f, 24f)
        state shouldBe (true to 0f)
        // A small move back up is not enough; a change of direction starts a new sum.
        state = nextCollapsed(state.first, state.second, 10f, 24f)
        state shouldBe (true to 10f)
        state = nextCollapsed(state.first, state.second, -5f, 24f)
        state shouldBe (true to -5f)
        state = nextCollapsed(state.first, state.second, 30f, 24f)
        state shouldBe (false to 0f)
    }

    @Test
    fun `only bottom floating styles reserve space under the lists`() {
        floatingNavBottomInsetDp(NavStyle.FLOATING_TOOLBAR, NavFabZone.MIDDLE_END, visible = true) shouldBe 96f
        floatingNavBottomInsetDp(NavStyle.FAB_MENU, NavFabZone.BOTTOM_START, visible = true) shouldBe 88f
        floatingNavBottomInsetDp(NavStyle.FAB_MENU, NavFabZone.MIDDLE_END, visible = true) shouldBe 0f
        floatingNavBottomInsetDp(NavStyle.FLOATING_TOOLBAR, NavFabZone.BOTTOM_CENTER, visible = false) shouldBe 0f
        floatingNavBottomInsetDp(NavStyle.CLASSIC, NavFabZone.BOTTOM_CENTER, visible = true) shouldBe 0f
        floatingNavBottomInsetDp(NavStyle.EDGE_TAB, NavFabZone.BOTTOM_CENTER, visible = true) shouldBe 0f
    }

    @Test
    fun `the toolbar keeps the preset order around the current destination`() {
        val tabs = listOf("library", "updates", "history", "browse", "more")
        splitAroundCurrent(tabs, "history") shouldBe (listOf("library", "updates") to listOf("browse", "more"))
        splitAroundCurrent(tabs, "library") shouldBe
            (emptyList<String>() to listOf("updates", "history", "browse", "more"))
        splitAroundCurrent(tabs, "missing") shouldBe (tabs to emptyList())
    }

    @Test
    fun `moving to the other side mirrors the zone and keeps centres`() {
        NavFabZone.BOTTOM_START.mirrored() shouldBe NavFabZone.BOTTOM_END
        NavFabZone.MIDDLE_END.mirrored() shouldBe NavFabZone.MIDDLE_START
        NavFabZone.BOTTOM_CENTER.mirrored() shouldBe NavFabZone.BOTTOM_CENTER
    }

    @Test
    fun `the dots rest, rise 4 dp, dip 1 dp and settle`() {
        dotWaveOffsetDp(0f) shouldBe 0f
        dotWaveOffsetDp(0.5f) shouldBe 0f
        dotWaveOffsetDp(0.72f) shouldBe (-4f plusOrMinus 0.001f)
        dotWaveOffsetDp(0.84f) shouldBe (1f plusOrMinus 0.001f)
        dotWaveOffsetDp(1f) shouldBe 0f
        dotWaveOffsetDp(1.5f) shouldBe 0f
    }

    @Test
    fun `a badge is read after the destination name`() {
        navItemDescription("Updates", "3 new chapters") shouldBe "Updates, 3 new chapters"
        navItemDescription("Library", null) shouldBe "Library"
        navItemDescription("Library", " ") shouldBe "Library"
    }

    @Test
    fun `a collapsed control reads the other destinations' badges after its own name`() {
        navSummaryDescription("Navigation, Library", listOf("Updates, 3 new chapters")) shouldBe
            "Navigation, Library. Updates, 3 new chapters"
        navSummaryDescription("Navigation, Library", emptyList()) shouldBe "Navigation, Library"
        navSummaryDescription("Library", listOf("", "Browse, 2 extension updates")) shouldBe
            "Library. Browse, 2 extension updates"
    }
}
