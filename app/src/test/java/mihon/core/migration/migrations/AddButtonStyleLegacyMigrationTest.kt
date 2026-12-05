package mihon.core.migration.migrations

import eu.kanade.domain.selection.AddButtonStyle
import eu.kanade.domain.selection.addButtonStyleToPinOnUpgrade
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — annex Request 1: upgraded installs keep the "Add" button they know unless they chose. */
class AddButtonStyleLegacyMigrationTest {

    @Test
    fun `an upgrade that never chose keeps Classic`() {
        addButtonStyleToPinOnUpgrade(isSet = false) shouldBe AddButtonStyle.CLASSIC
    }

    @Test
    fun `a saved choice is never rewritten`() {
        addButtonStyleToPinOnUpgrade(isSet = true) shouldBe null
    }

    @Test
    fun `it runs on the first upgrade past 1_3_0`() {
        AddButtonStyleLegacyMigration().version shouldBe 5f
        (AddButtonStyleLegacyMigration().version > NavPresetLegacyDefaultMigration().version) shouldBe true
    }
}
