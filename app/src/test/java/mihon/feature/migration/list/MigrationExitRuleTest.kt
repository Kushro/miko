package mihon.feature.migration.list

import io.kotest.matchers.shouldBe
import mihon.feature.migration.list.models.MigratingManga.SearchResult
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga

/** MIKO — R1.9: when leaving the migration list asks "Stop migrating?". */
class MigrationExitRuleTest {

    private val match = SearchResult.Success(
        manga = Manga.create(),
        chapterCount = 3,
        latestChapter = 3.0,
        source = "Source",
    )

    @Test
    fun `an empty list can be left`() {
        hasPendingMigrationWork(emptyList()) shouldBe false
    }

    @Test
    fun `only unmatched titles can be left`() {
        hasPendingMigrationWork(listOf(SearchResult.NotFound, SearchResult.NotFound)) shouldBe false
    }

    @Test
    fun `a running search is pending work`() {
        hasPendingMigrationWork(listOf(SearchResult.NotFound, SearchResult.Searching)) shouldBe true
    }

    @Test
    fun `a match waiting to be migrated is pending work`() {
        hasPendingMigrationWork(listOf(SearchResult.NotFound, match)) shouldBe true
    }
}
