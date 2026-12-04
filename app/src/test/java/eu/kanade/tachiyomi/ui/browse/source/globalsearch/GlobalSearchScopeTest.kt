package eu.kanade.tachiyomi.ui.browse.source.globalsearch

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R1.8: default scope of the global search and how a chip change re-scopes it. */
class GlobalSearchScopeTest {

    private val loading = SearchItemResult.Loading
    private val success = SearchItemResult.Success(emptyList())
    private val error = SearchItemResult.Error(RuntimeException("boom"))

    @Test
    fun `a saved filter always wins`() {
        resolveSourceFilter(
            saved = SourceFilter.All,
            activePreset = "Manga",
            presets = listOf("Manga"),
            hasPinnedSources = true,
        ) shouldBe SourceFilter.All
    }

    @Test
    fun `without a saved filter the active preset is the scope`() {
        resolveSourceFilter(
            saved = null,
            activePreset = "Manga",
            presets = listOf("Manga", "Webtoon"),
            hasPinnedSources = true,
        ) shouldBe SourceFilter.Preset("Manga")
    }

    @Test
    fun `an active preset that no longer exists falls back to pinned sources`() {
        resolveSourceFilter(
            saved = null,
            activePreset = "Gone",
            presets = listOf("Manga"),
            hasPinnedSources = true,
        ) shouldBe SourceFilter.PinnedOnly
    }

    @Test
    fun `without preset the pinned sources are the scope`() {
        resolveSourceFilter(
            saved = null,
            activePreset = "",
            presets = emptyList(),
            hasPinnedSources = true,
        ) shouldBe SourceFilter.PinnedOnly
    }

    @Test
    fun `all sources only when there is neither preset nor pinned source`() {
        resolveSourceFilter(
            saved = null,
            activePreset = "",
            presets = listOf("Manga"),
            hasPinnedSources = false,
        ) shouldBe SourceFilter.All
    }

    @Test
    fun `a new query cancels everything running and queries the whole scope`() {
        val plan = planSearchScope(
            scope = listOf(1L, 2L),
            previous = mapOf(1L to success, 3L to loading, 4L to loading),
            sameQuery = false,
        )
        plan.cancel shouldBe setOf(3L, 4L)
        plan.launch shouldBe listOf(1L, 2L)
    }

    @Test
    fun `narrowing the scope cancels only the sources that left it`() {
        val plan = planSearchScope(
            scope = listOf(1L, 2L),
            previous = mapOf(1L to loading, 2L to success, 3L to loading, 4L to error),
            sameQuery = true,
        )
        plan.cancel shouldBe setOf(3L)
        plan.launch shouldBe emptyList()
    }

    @Test
    fun `widening the scope queries only the sources that entered it`() {
        val plan = planSearchScope(
            scope = listOf(1L, 2L, 5L),
            previous = mapOf(1L to success, 2L to loading),
            sameQuery = true,
        )
        plan.cancel shouldBe emptySet()
        plan.launch shouldBe listOf(5L)
    }

    @Test
    fun `nothing outside the scope is ever launched`() {
        val scope = listOf(7L, 8L)
        listOf(true, false).forEach { sameQuery ->
            val plan = planSearchScope(scope, mapOf(9L to loading, 10L to error), sameQuery)
            plan.launch.all { it in scope } shouldBe true
        }
    }

    @Test
    fun `failed sources are the ones with an error`() {
        failedSourceIds(mapOf(1L to error, 2L to success, 3L to loading, 4L to error)) shouldBe listOf(1L, 4L)
    }
}
