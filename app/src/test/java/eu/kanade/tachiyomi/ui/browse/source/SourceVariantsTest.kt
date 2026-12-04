package eu.kanade.tachiyomi.ui.browse.source

import eu.kanade.domain.source.model.SourceKind
import eu.kanade.domain.source.model.SourcesGroupMode
import eu.kanade.domain.source.model.SourcesSortMode
import eu.kanade.presentation.browse.SourceUiModel
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.source.model.Source

/** MIKO — F-25: same-site variants share one row (see `SourceVariants.kt`). */
class SourceVariantsTest {

    private fun source(id: Long, name: String, lang: String) = Source(
        id = id,
        lang = lang,
        name = name,
        supportsLatest = true,
        isStub = false,
    )

    private val mangaDexEn = source(1, "MangaDex", "en")
    private val mangaDexEs = source(2, "MangaDex", "es")
    private val mangaDexEs419 = source(3, "MangaDex", "es-419")
    private val mangaDexAll = source(4, "MangaDex", "all")
    private val asura = source(5, "Asura Scans", "en")

    @Test
    fun `the device language wins, exact code before a regional one`() {
        pickSourceVariant(listOf(mangaDexEn, mangaDexEs419, mangaDexEs), listOf("es", "all", "en")) shouldBe mangaDexEs
        pickSourceVariant(listOf(mangaDexEn, mangaDexEs419), listOf("es", "all", "en")) shouldBe mangaDexEs419
    }

    @Test
    fun `then the multilingual variant, then English, then the first language`() {
        pickSourceVariant(listOf(mangaDexEn, mangaDexAll), listOf("fr", "all", "en")) shouldBe mangaDexAll
        pickSourceVariant(listOf(mangaDexEs, mangaDexEn), listOf("fr", "all", "en")) shouldBe mangaDexEn
        pickSourceVariant(listOf(mangaDexEs419, mangaDexEs), emptyList()) shouldBe mangaDexEs
    }

    @Test
    fun `variants merge into one row at the place of the first one`() {
        val rows = mergeSourceVariants(
            listOf(
                asura to SourceKind.EXTENSION,
                mangaDexEn to SourceKind.EXTENSION,
                mangaDexEs to SourceKind.EXTENSION,
            ),
            preferredLangs = listOf("es"),
        )

        rows.map { it.source.id } shouldBe listOf(5L, 2L)
        rows[0].variants shouldBe emptyList()
        rows[1].variants shouldBe listOf(mangaDexEn)
    }

    @Test
    fun `name case and spaces do not matter, kind does`() {
        val rows = mergeSourceVariants(
            listOf(
                mangaDexEn to SourceKind.EXTENSION,
                source(6, " mangadex ", "es") to SourceKind.EXTENSION,
                source(7, "MangaDex", "fr") to SourceKind.BUILT_IN,
            ),
            preferredLangs = listOf("en"),
        )

        rows.map { it.source.id } shouldBe listOf(1L, 7L)
        rows[0].variants.map { it.id } shouldBe listOf(6L)
    }

    @Test
    fun `same-name sources sharing a language stay apart`() {
        val rows = mergeSourceVariants(
            listOf(
                mangaDexEn to SourceKind.EXTENSION,
                source(8, "MangaDex", "en") to SourceKind.EXTENSION,
            ),
            preferredLangs = listOf("en"),
        )

        rows.map { it.source.id } shouldBe listOf(1L, 8L)
        rows.all { it.variants.isEmpty() } shouldBe true
    }

    @Test
    fun `grouping merges only when asked, and headers count every source`() {
        val sources = listOf(
            mangaDexEn to SourceKind.EXTENSION,
            mangaDexEs to SourceKind.EXTENSION,
            asura to SourceKind.EXTENSION,
        )
        fun group(merge: Boolean) = groupAndSortSources(
            sources = sources,
            features = emptyMap(),
            groupMode = SourcesGroupMode.KIND,
            sortMode = SourcesSortMode.NAME,
            descending = false,
            collapsedKeys = emptySet(),
            mergeVariants = merge,
            preferredLangs = listOf("es"),
        )

        group(merge = false).filterIsInstance<SourceUiModel.Item>().map { it.source.id } shouldBe listOf(5L, 1L, 2L)

        val merged = group(merge = true)
        merged.filterIsInstance<SourceUiModel.Item>().map { it.source.id } shouldBe listOf(5L, 2L)
        merged.filterIsInstance<SourceUiModel.Header>().single().count shouldBe 3
    }

    @Test
    fun `language groups keep one row per variant`() {
        val items = groupAndSortSources(
            sources = listOf(mangaDexEn to SourceKind.EXTENSION, mangaDexEs to SourceKind.EXTENSION),
            features = emptyMap(),
            groupMode = SourcesGroupMode.LANGUAGE,
            sortMode = SourcesSortMode.NAME,
            descending = false,
            collapsedKeys = emptySet(),
            mergeVariants = true,
            preferredLangs = listOf("es"),
        ).filterIsInstance<SourceUiModel.Item>()

        items.map { it.source.id } shouldBe listOf(1L, 2L)
        items.all { it.variants.isEmpty() } shouldBe true
    }
}
