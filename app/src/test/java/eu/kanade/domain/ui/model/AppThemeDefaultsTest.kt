package eu.kanade.domain.ui.model

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R4.1: new installs start in "Original"; installs that ran before keep what they saw. */
class AppThemeDefaultsTest {

    @Test
    fun `new installs start in Original`() {
        DEFAULT_APP_THEME shouldBe AppTheme.DEFAULT
        appThemeToPinAtStart(lastVersionCode = 0, themeIsSet = false) shouldBe AppTheme.DEFAULT
    }

    @Test
    fun `an install that ran before and never chose keeps Dynamic`() {
        appThemeToPinAtStart(lastVersionCode = 3, themeIsSet = false) shouldBe AppTheme.MONET
    }

    @Test
    fun `it does not need the version code to be bumped`() {
        // The phone test: a build with versionCode 3 installed over 1.2.0 (versionCode 3).
        appThemeToPinAtStart(lastVersionCode = 3, themeIsSet = false) shouldBe LEGACY_DEFAULT_APP_THEME
        appThemeToPinAtStart(lastVersionCode = 4, themeIsSet = false) shouldBe LEGACY_DEFAULT_APP_THEME
    }

    @Test
    fun `a saved choice is never rewritten`() {
        appThemeToPinAtStart(lastVersionCode = 0, themeIsSet = true) shouldBe null
        appThemeToPinAtStart(lastVersionCode = 3, themeIsSet = true) shouldBe null
    }
}
