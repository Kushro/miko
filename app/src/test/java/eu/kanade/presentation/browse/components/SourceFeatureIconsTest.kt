package eu.kanade.presentation.browse.components

import eu.kanade.domain.source.model.SourceFeature
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — F-23: three glyphs, then "+n". */
class SourceFeatureIconsTest {

    @Test
    fun `more than the limit shows the first ones and counts the rest`() {
        val features = listOf(SourceFeature.TAGS, SourceFeature.LATEST, SourceFeature.SEARCH, SourceFeature.LOGIN)
        val (shown, hidden) = splitInlineFeatures(features, max = 3)
        shown shouldContainExactly features.take(3)
        hidden shouldBe 1
    }

    @Test
    fun `up to the limit there is no count`() {
        val features = listOf(SourceFeature.TAGS, SourceFeature.LATEST)
        splitInlineFeatures(features, max = 3).second shouldBe 0
    }
}
