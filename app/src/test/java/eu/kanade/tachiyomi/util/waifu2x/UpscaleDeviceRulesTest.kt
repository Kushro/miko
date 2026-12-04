package eu.kanade.tachiyomi.util.waifu2x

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
    fun `the first-run sheet shows once, and never to anyone who already chose`() {
        UpscaleDeviceRules.shouldShowFirstRun(
            firstRunShown = false,
            modeIsSet = false,
            lastModeIsSet = false,
            currentMode = EnhancementMode.NONE,
        ) shouldBe true
        UpscaleDeviceRules.shouldShowFirstRun(
            firstRunShown = true,
            modeIsSet = false,
            lastModeIsSet = false,
            currentMode = EnhancementMode.NONE,
        ) shouldBe false
        // Turned on or off before, from the settings or the button.
        UpscaleDeviceRules.shouldShowFirstRun(
            firstRunShown = false,
            modeIsSet = true,
            lastModeIsSet = false,
            currentMode = EnhancementMode.NONE,
        ) shouldBe false
        UpscaleDeviceRules.shouldShowFirstRun(
            firstRunShown = false,
            modeIsSet = false,
            lastModeIsSet = true,
            currentMode = EnhancementMode.NONE,
        ) shouldBe false
        // Already on (the button turns it off, no sheet).
        UpscaleDeviceRules.shouldShowFirstRun(
            firstRunShown = false,
            modeIsSet = false,
            lastModeIsSet = false,
            currentMode = EnhancementMode.LOCAL,
        ) shouldBe false
    }
}
