package eu.kanade.tachiyomi.util.waifu2x

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences

// MIKO --> R2.7: what this device can do before it is offered on-device enhancement (proposal
// 2.4.5 "Capacidad del dispositivo"). Reading is Android; the rules below are pure.

/**
 * @property hasVulkan the GPU path the on-device models (NCNN) run on.
 * @property memoryClassMb heap the system gives this app (`ActivityManager.memoryClass`).
 * @property thermalSevere the device is already at `THERMAL_STATUS_SEVERE` or hotter, the same
 * threshold [eu.kanade.tachiyomi.util.waifu2x.schedule.UpscaleProtection] pauses on.
 */
data class UpscaleDeviceCapabilities(
    val hasVulkan: Boolean,
    val isLowRamDevice: Boolean,
    val memoryClassMb: Int,
    val thermalSevere: Boolean,
) {
    companion object {
        /** Vulkan 1.0, the version NCNN needs (`VK_MAKE_VERSION(1, 0, 0)`). */
        private const val VULKAN_1_0 = 0x400000

        fun read(context: Context): UpscaleDeviceCapabilities {
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null) {
                powerManager.currentThermalStatus >= PowerManager.THERMAL_STATUS_SEVERE
            } else {
                false
            }
            return UpscaleDeviceCapabilities(
                hasVulkan = context.packageManager
                    .hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, VULKAN_1_0),
                isLowRamDevice = activityManager?.isLowRamDevice == true,
                memoryClassMb = activityManager?.memoryClass ?: 0,
                thermalSevere = thermal,
            )
        }
    }
}

object UpscaleDeviceRules {

    /** `realCuganPerformanceMode` values (see the GPU use chips). */
    const val PERFORMANCE_HIGH = 0
    const val PERFORMANCE_BALANCED = 1
    const val PERFORMANCE_POWER_SAVING = 2

    /** Below this heap an on-device model plus the reader's pages leave little room. */
    const val LOW_MEMORY_CLASS_MB = 256

    fun localAvailable(caps: UpscaleDeviceCapabilities): Boolean = caps.hasVulkan

    /**
     * Batch F: server mode chosen but no address yet (first-run "Set up" before the server form is
     * filled). The reader waits for the setup instead of queueing pages that can only fail.
     */
    fun remoteWaitsForSetup(mode: Int, host: String): Boolean =
        mode == EnhancementMode.REMOTE && host.isBlank()

    fun isLowMemory(caps: UpscaleDeviceCapabilities): Boolean =
        caps.isLowRamDevice || (caps.memoryClassMb in 1 until LOW_MEMORY_CLASS_MB)

    /** "Balanced" for new activations, "Battery saver" on low-memory devices. Never "High". */
    fun recommendedPerformance(caps: UpscaleDeviceCapabilities): Int =
        if (isLowMemory(caps)) PERFORMANCE_POWER_SAVING else PERFORMANCE_BALANCED

    /**
     * The performance mode to write when on-device enhancement is turned on, or null to leave the
     * saved one alone. Only a first activation with a value the user never chose gets the
     * recommendation: existing users, who may be reading at the old "High" default, keep it.
     */
    fun performanceToApply(
        performanceIsSet: Boolean,
        everActivated: Boolean,
        caps: UpscaleDeviceCapabilities,
    ): Int? = if (performanceIsSet || everActivated) null else recommendedPerformance(caps)

    /** Enhancement was turned on or off before (by the button, the sheet or the settings). */
    fun everActivated(preferences: ReaderPreferences): Boolean =
        preferences.enhancementMode().isSet() || preferences.lastEnhancementMode().isSet()

    /** Writes the recommended performance on a first on-device activation; see [performanceToApply]. */
    fun applyFirstActivationDefaults(preferences: ReaderPreferences, caps: UpscaleDeviceCapabilities) {
        performanceToApply(
            performanceIsSet = preferences.realCuganPerformanceMode().isSet(),
            everActivated = everActivated(preferences),
            caps = caps,
        )?.let(preferences.realCuganPerformanceMode()::set)
    }

    /**
     * Whether the reader's enhancement button opens the first-run sheet instead of toggling.
     *
     * The button turns enhancement back on with the remembered last mode, whose default is
     * on-device: with no mode remembered, a toggle would start the GPU without a choice (F-01,
     * acceptance 2.4.5 (6)). So while enhancement is off and no mode was ever remembered, the
     * button keeps opening the sheet, also after "Not now". Whether the sheet was shown before
     * no longer matters; choosing a mode on the sheet, the quick sheet or the screen ends it,
     * because turning it off from there or from the button remembers that mode.
     */
    fun shouldShowFirstRun(lastModeIsSet: Boolean, currentMode: Int): Boolean =
        !lastModeIsSet && currentMode == EnhancementMode.NONE

    fun shouldShowFirstRun(preferences: ReaderPreferences): Boolean = shouldShowFirstRun(
        lastModeIsSet = preferences.lastEnhancementMode().isSet(),
        currentMode = preferences.enhancementMode().get(),
    )

    /**
     * Turns enhancement off from a mode control (the quick sheet's connected buttons) and
     * remembers [previous], as the bar button does, so the next tap on the button restores it.
     */
    fun rememberModeBeforeOff(preferences: ReaderPreferences, previous: Int) {
        if (previous != EnhancementMode.NONE) preferences.lastEnhancementMode().set(previous)
    }
}
// MIKO <--
