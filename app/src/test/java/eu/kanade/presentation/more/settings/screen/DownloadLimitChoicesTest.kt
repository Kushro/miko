package eu.kanade.presentation.more.settings.screen

import eu.kanade.presentation.more.settings.screen.DownloadLimitChoices.SpeedUnit
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — C3-43: quota presets in GB and speed limits in KB/s or MB/s. */
class DownloadLimitChoicesTest {

    private val gb = 1024L * 1024L * 1024L

    @Test
    fun `no quota comes first, then the presets`() {
        val choices = DownloadLimitChoices.quotaChoices(currentMb = 0, usageBytes = 0L)
        choices.first() shouldBe QuotaChoice(mb = 0, gb = null, allowed = true)
        choices.drop(1).map { it.gb } shouldBe DownloadLimitChoices.QUOTA_PRESETS_GB
        choices.all { it.allowed } shouldBe true
    }

    @Test
    fun `a preset below what downloads use is not allowed`() {
        val choices = DownloadLimitChoices.quotaChoices(currentMb = 0, usageBytes = 3 * gb)
        choices.filter { !it.allowed }.map { it.gb } shouldBe listOf(1, 2)
    }

    @Test
    fun `a quota typed before the presets is kept and listed in order`() {
        val choices = DownloadLimitChoices.quotaChoices(currentMb = 3000, usageBytes = null)
        choices.map { it.mb } shouldBe listOf(0, 1024, 2048, 3000, 5120, 10240, 20480, 51200, 102400)
        choices.single { it.mb == 3000 } shouldBe QuotaChoice(mb = 3000, gb = null, allowed = true)
    }

    @Test
    fun `the saved quota stays allowed even below the usage`() {
        val choices = DownloadLimitChoices.quotaChoices(currentMb = 1024, usageBytes = 4 * gb)
        choices.single { it.mb == 1024 }.allowed shouldBe true
    }

    @Test
    fun `a preset is recognised by its stored value`() {
        DownloadLimitChoices.presetGb(5120) shouldBe 5
        DownloadLimitChoices.presetGb(3000) shouldBe null
    }

    @Test
    fun `speed limits read in KB per second below one MB`() {
        DownloadLimitChoices.speedLimitParts(256) shouldBe ("256" to SpeedUnit.KB)
        DownloadLimitChoices.speedLimitParts(2048) shouldBe ("2" to SpeedUnit.MB)
        DownloadLimitChoices.speedLimitParts(1536) shouldBe ("1.5" to SpeedUnit.MB)
    }
}
