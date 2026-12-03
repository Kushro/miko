package mihon.core.migration.migrations

import eu.kanade.tachiyomi.util.waifu2x.EnhancementOverlayType
import eu.kanade.tachiyomi.util.waifu2x.UpscaleIndicatorStyle
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R2.3: upgraded installs get one indicator mapped from their old overlay variant. */
class UpscaleIndicatorLegacyMigrationTest {

    @Test
    fun `the detailed panel becomes the detailed indicator`() {
        upscaleIndicatorToPinOnUpgrade(isSet = false, legacyOverlayType = EnhancementOverlayType.DETAILED) shouldBe
            UpscaleIndicatorStyle.DETAILED
    }

    @Test
    fun `bar, counter and ring become the compact indicator`() {
        listOf(EnhancementOverlayType.BAR, EnhancementOverlayType.COUNTER, EnhancementOverlayType.RING).forEach {
            upscaleIndicatorToPinOnUpgrade(isSet = false, legacyOverlayType = it) shouldBe UpscaleIndicatorStyle.COMPACT
        }
    }

    @Test
    fun `a saved off and a never-migrated value both turn the compact indicator on once`() {
        upscaleIndicatorToPinOnUpgrade(isSet = false, legacyOverlayType = EnhancementOverlayType.OFF) shouldBe
            UpscaleIndicatorStyle.COMPACT
        upscaleIndicatorToPinOnUpgrade(isSet = false, legacyOverlayType = -1) shouldBe UpscaleIndicatorStyle.COMPACT
    }

    @Test
    fun `a style the user already picked is never rewritten`() {
        upscaleIndicatorToPinOnUpgrade(isSet = true, legacyOverlayType = EnhancementOverlayType.DETAILED) shouldBe null
    }

    @Test
    fun `it runs with the other upgrade defaults`() {
        UpscaleIndicatorLegacyMigration().version shouldBe NavPresetLegacyDefaultMigration().version
    }
}
