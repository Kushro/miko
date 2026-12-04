package eu.kanade.tachiyomi.ui.library

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.library.model.LibraryGroupType

/** MIKO — R4.5: tab counts by default, badges that tell covers apart, the grouping short list. */
class LibrarySheetRulesTest {

    @Test
    fun `a never-set item count is on whatever the number of categories`() {
        LibrarySheetRules.effectiveShowItemCount(isSet = false, stored = false, categoryCount = 2) shouldBe true
        LibrarySheetRules.effectiveShowItemCount(isSet = false, stored = false, categoryCount = 6) shouldBe true
    }

    @Test
    fun `a stored choice always wins`() {
        LibrarySheetRules.effectiveShowItemCount(isSet = true, stored = false, categoryCount = 30) shouldBe false
        LibrarySheetRules.effectiveShowItemCount(isSet = true, stored = true, categoryCount = 0) shouldBe true
    }

    @Test
    fun `one source and one language on the page hide both badges`() {
        val visibility = LibrarySheetRules.badgeVisibility(listOf(1L, 1L, 1L), listOf("en", "en", "en"))
        visibility.source shouldBe false
        visibility.language shouldBe false
    }

    @Test
    fun `two sources with one language keep only the source badge`() {
        val visibility = LibrarySheetRules.badgeVisibility(listOf(1L, 2L), listOf("en", "en"))
        visibility.source shouldBe true
        visibility.language shouldBe false
    }

    @Test
    fun `empty languages (badge off) don't count as a language`() {
        LibrarySheetRules.badgeVisibility(listOf(1L, 2L), listOf("", "es")).language shouldBe false
        LibrarySheetRules.badgeVisibility(listOf(1L, 2L), listOf("en", "es")).language shouldBe true
    }

    @Test
    fun `the short list keeps the declared order and folds the rest`() {
        val available = LibraryGroupType.entries.toList()
        val choices = LibrarySheetRules.splitGroupTypes(available, selected = null)
        choices.primary shouldContainExactly available.filter { it in LibrarySheetRules.PRIMARY_GROUP_TYPES }
        (choices.primary + choices.more).toSet() shouldBe available.toSet()
        choices.primary.size + choices.more.size shouldBe available.size
    }

    @Test
    fun `a folded choice that is selected moves to the short list`() {
        val choices = LibrarySheetRules.splitGroupTypes(LibraryGroupType.entries.toList(), LibraryGroupType.AUTHOR)
        (LibraryGroupType.AUTHOR in choices.primary) shouldBe true
        (LibraryGroupType.AUTHOR in choices.more) shouldBe false
    }

    @Test
    fun `criteria that are not available are not offered`() {
        val available = listOf(LibraryGroupType.SOURCE, LibraryGroupType.GENRE)
        val choices = LibrarySheetRules.splitGroupTypes(available, selected = null)
        choices.primary shouldContainExactly listOf(LibraryGroupType.SOURCE)
        choices.more shouldContainExactly listOf(LibraryGroupType.GENRE)
    }
}
