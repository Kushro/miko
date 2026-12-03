package mihon.core.migration.migrations

import eu.kanade.domain.source.service.SourcePreferences
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R1.4: upgraded installs keep the one-gesture add unless they already chose. */
class CatalogLongPressLegacyDefaultMigrationTest {

    @Test
    fun `an upgrade that never chose keeps quick add`() {
        catalogLongPressToPinOnUpgrade(isSet = false) shouldBe SourcePreferences.CatalogLongPress.QUICK_ADD
    }

    @Test
    fun `a saved choice is never rewritten`() {
        catalogLongPressToPinOnUpgrade(isSet = true) shouldBe null
    }

    @Test
    fun `it runs with the other upgrade defaults`() {
        CatalogLongPressLegacyDefaultMigration().version shouldBe NavPresetLegacyDefaultMigration().version
    }
}
