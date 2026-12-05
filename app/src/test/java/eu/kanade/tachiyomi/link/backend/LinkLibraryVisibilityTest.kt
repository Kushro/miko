// MIKO --> Link: the hidden-categories rule of api.md.
package eu.kanade.tachiyomi.link.backend

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode

@Execution(ExecutionMode.CONCURRENT)
class LinkLibraryVisibilityTest {

    private val categories = listOf(
        testCategory(0),
        testCategory(1),
        testCategory(2, hidden = true),
        testCategory(3),
    )

    @Test
    fun `with the setting off a title only in hidden categories is hidden`() {
        val visibility = LinkLibraryVisibility(showHidden = false, categories = categories)

        visibility.isMangaVisible(favorite = true, categoryIds = listOf(2L)) shouldBe false
        visibility.isMangaVisible(favorite = true, categoryIds = listOf(2L, 3L)) shouldBe true
        visibility.isMangaVisible(favorite = true, categoryIds = listOf(1L)) shouldBe true
    }

    @Test
    fun `a title in Default is visible unless Default itself is hidden`() {
        LinkLibraryVisibility(false, categories).isMangaVisible(true, emptyList()) shouldBe true
        LinkLibraryVisibility(false, categories).isMangaVisible(true, listOf(0L)) shouldBe true
        val hiddenDefault = listOf(testCategory(0, hidden = true), testCategory(1))
        LinkLibraryVisibility(false, hiddenDefault).isMangaVisible(true, listOf(0L)) shouldBe false
    }

    @Test
    fun `titles outside the library are always visible`() {
        val visibility = LinkLibraryVisibility(false, categories)
        visibility.isMangaVisible(favorite = false, categoryIds = listOf(2L)) shouldBe true
    }

    @Test
    fun `with the setting on everything is visible`() {
        val visibility = LinkLibraryVisibility(showHidden = true, categories = categories)

        visibility.isMangaVisible(true, listOf(2L)) shouldBe true
        visibility.hiddenCategoryIds shouldBe emptySet()
        visibility.visibleUserCategoryIds shouldBe setOf(1L, 2L, 3L)
        visibility.areRequestCategoriesValid(listOf(2L)) shouldBe true
    }

    @Test
    fun `hidden memberships are split from visible ones`() {
        val visibility = LinkLibraryVisibility(false, categories)

        visibility.visibleCategoryIds(listOf(1L, 2L, 3L)) shouldBe listOf(1L, 3L)
        visibility.hiddenCategoryIdsOf(listOf(1L, 2L, 3L)) shouldBe listOf(2L)
        visibility.visibleUserCategoryIds shouldBe setOf(1L, 3L)
    }

    @Test
    fun `hidden and unknown category ids in a request are refused, Default is accepted`() {
        val visibility = LinkLibraryVisibility(false, categories)

        visibility.areRequestCategoriesValid(listOf(1L, 3L)) shouldBe true
        visibility.areRequestCategoriesValid(listOf(0L)) shouldBe true
        visibility.areRequestCategoriesValid(listOf(2L)) shouldBe false
        visibility.areRequestCategoriesValid(listOf(99L)) shouldBe false
    }
}
// MIKO <--
