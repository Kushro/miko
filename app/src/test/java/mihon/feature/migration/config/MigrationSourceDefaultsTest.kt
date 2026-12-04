package mihon.feature.migration.config

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R1.9: initial selection of the migration source picker. */
class MigrationSourceDefaultsTest {

    private fun selected(
        ids: List<Long>,
        saved: List<Long> = emptyList(),
        preset: Set<Long> = emptySet(),
        pinned: List<Long> = emptyList(),
    ) = ids.filter { isInitiallySelectedForMigration(it, saved, preset, pinned) }

    @Test
    fun `a saved selection is kept as is`() {
        selected(listOf(1, 2, 3), saved = listOf(3), preset = setOf(1), pinned = listOf(2)) shouldBe listOf(3L)
    }

    @Test
    fun `the active preset comes before pinned sources`() {
        selected(listOf(1, 2, 3), preset = setOf(1, 3), pinned = listOf(2)) shouldBe listOf(1L, 3L)
    }

    @Test
    fun `pinned sources are used without a preset`() {
        selected(listOf(1, 2, 3), pinned = listOf(2)) shouldBe listOf(2L)
    }

    @Test
    fun `nothing is preselected without saved, preset or pinned sources`() {
        selected(listOf(1, 2, 3)) shouldBe emptyList()
    }
}
