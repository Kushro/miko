package mihon.core.migration.migrations

import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.DEFAULT_APP_THEME
import eu.kanade.domain.ui.model.appThemeToPinOnUpgrade
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R4.1: new installs start in "Original"; upgraded installs keep what they saw. */
class AppThemeLegacyDefaultMigrationTest {

    @Test
    fun `new installs start in Original`() {
        DEFAULT_APP_THEME shouldBe AppTheme.DEFAULT
    }

    @Test
    fun `an upgrade that never chose keeps Dynamic`() {
        appThemeToPinOnUpgrade(themeIsSet = false) shouldBe AppTheme.MONET
    }

    @Test
    fun `a saved choice is never rewritten`() {
        appThemeToPinOnUpgrade(themeIsSet = true) shouldBe null
    }

    @Test
    fun `it runs with the other upgrade defaults`() {
        AppThemeLegacyDefaultMigration().version shouldBe NavPresetLegacyDefaultMigration().version
    }
}
