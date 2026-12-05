package mihon.core.migration.migrations

import eu.kanade.domain.ui.model.DEFAULT_NAV_STYLE
import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.domain.ui.model.navStyleToPinOnUpgrade
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test

/** MIKO — annex request 2: upgrades keep the classic navigation, fresh installs get the button. */
class NavStyleLegacyDefaultMigrationTest {

    @Test
    fun `fresh installs start with the section button`() {
        DEFAULT_NAV_STYLE shouldBe NavStyle.FAB_MENU
    }

    @Test
    fun `an upgrade that never chose keeps the classic navigation`() {
        navStyleToPinOnUpgrade(isSet = false) shouldBe NavStyle.CLASSIC
    }

    @Test
    fun `a saved choice is never rewritten`() {
        navStyleToPinOnUpgrade(isSet = true) shouldBe null
    }

    @Test
    fun `it runs after 1_3_0, later than the earlier upgrade defaults`() {
        NavStyleLegacyDefaultMigration().version shouldBe 5f
        NavStyleLegacyDefaultMigration().version shouldNotBe NavPresetLegacyDefaultMigration().version
    }
}
