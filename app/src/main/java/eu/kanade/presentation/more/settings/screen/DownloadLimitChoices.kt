package eu.kanade.presentation.more.settings.screen

import java.util.Locale

// MIKO --> C3-43: the download quota is picked from presets instead of typed in MiB.

/** One row of the quota dialog. [mb] is the stored value (0 = no quota). */
data class QuotaChoice(
    val mb: Int,
    /** A preset of [DownloadLimitChoices.QUOTA_PRESETS_GB] (null for no quota or a kept custom value). */
    val gb: Int?,
    /** False when the quota would be below what the downloads already use. */
    val allowed: Boolean,
)

object DownloadLimitChoices {
    private const val MB_PER_GB = 1024

    /** Quota presets, in GB. */
    val QUOTA_PRESETS_GB = listOf(1, 2, 5, 10, 20, 50, 100)

    /**
     * The quota dialog's rows: "No quota", then every preset, plus the saved value when it is not
     * a preset (a quota typed before the presets existed), so nobody loses their setting. A
     * preset below [usageBytes] is listed but not allowed; the saved value always is.
     */
    fun quotaChoices(currentMb: Int, usageBytes: Long?): List<QuotaChoice> {
        val usage = usageBytes ?: 0L
        val presets = QUOTA_PRESETS_GB.map { gb ->
            val mb = gb * MB_PER_GB
            QuotaChoice(mb = mb, gb = gb, allowed = mb == currentMb || mb.toLong() * BYTES_PER_MB >= usage)
        }
        val custom = if (currentMb > 0 && presets.none { it.mb == currentMb }) {
            QuotaChoice(mb = currentMb, gb = null, allowed = true)
        } else {
            null
        }
        val choices = listOf(QuotaChoice(mb = 0, gb = null, allowed = true)) + presets
        return if (custom == null) choices else (choices + custom).sortedBy { if (it.mb == 0) -1 else it.mb }
    }

    /** The preset in GB that [mb] stands for, or null. */
    fun presetGb(mb: Int): Int? = QUOTA_PRESETS_GB.firstOrNull { it * MB_PER_GB == mb }

    /** Speed limit in KB/s shown as "512 KB/s" or "2 MB/s": the value and its unit. */
    fun speedLimitParts(kbps: Int): Pair<String, SpeedUnit> =
        if (kbps >= 1024 && kbps % 1024 == 0) {
            (kbps / 1024).toString() to SpeedUnit.MB
        } else if (kbps >= 1024) {
            "%.1f".format(Locale.ROOT, kbps / 1024.0) to SpeedUnit.MB
        } else {
            kbps.toString() to SpeedUnit.KB
        }

    enum class SpeedUnit { KB, MB }

    const val BYTES_PER_MB = 1024L * 1024L
}
// MIKO <--
