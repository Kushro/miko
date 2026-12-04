package eu.kanade.tachiyomi.ui.home

import eu.kanade.domain.ui.model.TabletUiMode
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — F-33: which windows get the navigation rail (see `NavRailRule.kt`). */
class NavRailRuleTest {

    private fun rail(
        width: Int,
        height: Int,
        tabletUi: Boolean = false,
        mode: TabletUiMode = TabletUiMode.AUTOMATIC,
        tabs: Int = 5,
        fontScale: Float = 1f,
    ) = useNavigationRail(tabletUi, mode, width, height, tabs, fontScale)

    @Test
    fun `the tablet layout always keeps the rail`() {
        rail(width = 400, height = 300, tabletUi = true) shouldBe true
        rail(width = 400, height = 300, tabletUi = true, mode = TabletUiMode.NEVER) shouldBe true
    }

    @Test
    fun `a phone in portrait keeps the bottom bar`() {
        rail(width = 412, height = 915) shouldBe false
    }

    @Test
    fun `a compact landscape window gets the rail`() {
        // R4.7: 768 x 436 dp, the tablet in a compact-height window
        rail(width = 768, height = 436) shouldBe true
        rail(width = 768, height = 436, fontScale = 1.3f) shouldBe true
        // a phone in landscape
        rail(width = 915, height = 380) shouldBe true
    }

    @Test
    fun `only Automatic promotes a window to the rail`() {
        rail(width = 768, height = 436, mode = TabletUiMode.NEVER) shouldBe false
        rail(width = 768, height = 436, mode = TabletUiMode.ALWAYS) shouldBe false
        rail(width = 768, height = 436, mode = TabletUiMode.LANDSCAPE) shouldBe false
    }

    @Test
    fun `below 600 dp wide the bar stays`() {
        rail(width = NAV_RAIL_MIN_WINDOW_WIDTH_DP - 1, height = 500) shouldBe false
        rail(width = NAV_RAIL_MIN_WINDOW_WIDTH_DP, height = 500) shouldBe true
    }

    @Test
    fun `a window too short for every destination keeps the bar`() {
        val needed = navRailRequiredHeightDp(tabCount = 6, fontScale = 1.3f)
        rail(width = 800, height = needed.toInt() - 1, tabs = 6, fontScale = 1.3f) shouldBe false
        rail(width = 800, height = needed.toInt() + 1, tabs = 6, fontScale = 1.3f) shouldBe true
    }

    @Test
    fun `larger fonts need more height`() {
        (navRailRequiredHeightDp(5, 1.3f) > navRailRequiredHeightDp(5, 1f)) shouldBe true
        navRailRequiredHeightDp(5, 0.85f) shouldBe navRailRequiredHeightDp(5, 1f)
    }
}
