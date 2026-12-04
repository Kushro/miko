package eu.kanade.tachiyomi.util.waifu2x

import eu.kanade.presentation.reader.settings.MapPreferenceStore
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R2.7: first activation and what the device can do. */
class UpscaleDeviceRulesTest {

    private fun caps(
        vulkan: Boolean = true,
        lowRam: Boolean = false,
        memoryClassMb: Int = 512,
        hot: Boolean = false,
    ) = UpscaleDeviceCapabilities(vulkan, lowRam, memoryClassMb, hot)

    @Test
    fun `on-device enhancement needs Vulkan`() {
        UpscaleDeviceRules.localAvailable(caps(vulkan = true)) shouldBe true
        UpscaleDeviceRules.localAvailable(caps(vulkan = false)) shouldBe false
    }

    @Test
    fun `balanced is recommended, battery saver on low-memory devices, never high`() {
        UpscaleDeviceRules.recommendedPerformance(caps()) shouldBe UpscaleDeviceRules.PERFORMANCE_BALANCED
        UpscaleDeviceRules.recommendedPerformance(caps(lowRam = true)) shouldBe
            UpscaleDeviceRules.PERFORMANCE_POWER_SAVING
        UpscaleDeviceRules.recommendedPerformance(caps(memoryClassMb = 192)) shouldBe
            UpscaleDeviceRules.PERFORMANCE_POWER_SAVING
        // An unknown memory class (0) is not taken as low memory.
        UpscaleDeviceRules.recommendedPerformance(caps(memoryClassMb = 0)) shouldBe
            UpscaleDeviceRules.PERFORMANCE_BALANCED
    }

    @Test
    fun `the recommendation is written only on a first activation with nothing chosen`() {
        UpscaleDeviceRules.performanceToApply(performanceIsSet = false, everActivated = false, caps = caps()) shouldBe
            UpscaleDeviceRules.PERFORMANCE_BALANCED
        // Existing users keep what they have: their choice, or the old default they read with.
        UpscaleDeviceRules.performanceToApply(performanceIsSet = true, everActivated = false, caps = caps()) shouldBe
            null
        UpscaleDeviceRules.performanceToApply(performanceIsSet = false, everActivated = true, caps = caps()) shouldBe
            null
    }

    @Test
    fun `the first-run sheet shows while no mode was ever chosen`() {
        UpscaleDeviceRules.shouldShowFirstRun(lastModeIsSet = false, currentMode = EnhancementMode.NONE) shouldBe true
        // Turned off before by the button or the quick sheet: the button restores that mode.
        UpscaleDeviceRules.shouldShowFirstRun(lastModeIsSet = true, currentMode = EnhancementMode.NONE) shouldBe false
        // Already on (the button turns it off, no sheet).
        UpscaleDeviceRules.shouldShowFirstRun(lastModeIsSet = false, currentMode = EnhancementMode.LOCAL) shouldBe false
        UpscaleDeviceRules.shouldShowFirstRun(lastModeIsSet = false, currentMode = EnhancementMode.REMOTE) shouldBe
            false
    }

    @Test
    fun `after Not now the next tap opens the sheet again instead of starting on-device enhancement`() {
        val store = MapPreferenceStore()
        val preferences = ReaderPreferences(store)
        // The sheet was shown once and dismissed with "Not now": nothing else was written.
        preferences.upscaleFirstRunShown().set(true)
        UpscaleDeviceRules.shouldShowFirstRun(preferences) shouldBe true
        UpscaleDeviceRules.shouldShowFirstRun(preferences) shouldBe true
        preferences.enhancementMode().get() shouldBe EnhancementMode.NONE
    }

    @Test
    fun `a mode chosen and turned off from the quick sheet is remembered for the button`() {
        val preferences = ReaderPreferences(MapPreferenceStore())
        preferences.enhancementMode().set(EnhancementMode.REMOTE)
        UpscaleDeviceRules.rememberModeBeforeOff(preferences, previous = EnhancementMode.REMOTE)
        preferences.enhancementMode().set(EnhancementMode.NONE)

        UpscaleDeviceRules.shouldShowFirstRun(preferences) shouldBe false
        preferences.lastEnhancementMode().get() shouldBe EnhancementMode.REMOTE
    }

    @Test
    fun `turning off from off remembers nothing`() {
        val preferences = ReaderPreferences(MapPreferenceStore())
        UpscaleDeviceRules.rememberModeBeforeOff(preferences, previous = EnhancementMode.NONE)
        preferences.lastEnhancementMode().isSet() shouldBe false
    }

    @Test
    fun `batch F server mode with no address waits for the setup`() {
        UpscaleDeviceRules.remoteWaitsForSetup(EnhancementMode.REMOTE, "") shouldBe true
        UpscaleDeviceRules.remoteWaitsForSetup(EnhancementMode.REMOTE, "  ") shouldBe true
        UpscaleDeviceRules.remoteWaitsForSetup(EnhancementMode.REMOTE, "192.168.1.43") shouldBe false
        UpscaleDeviceRules.remoteWaitsForSetup(EnhancementMode.LOCAL, "") shouldBe false
    }
}
