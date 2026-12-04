package eu.kanade.domain.source.catalog

import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga

/** MIKO — R1.7: the catalog reads "in library" from the screen-level set, not the page snapshot. */
class CatalogLibraryStateTest {

    private fun manga(id: Long, favorite: Boolean) = Manga.create().copy(id = id, favorite = favorite)

    @Test
    fun `the set wins over a stale snapshot in both directions`() {
        isInLibrary(mangaId = 1L, snapshotFavorite = false, favoriteIds = setOf(1L)) shouldBe true
        isInLibrary(mangaId = 1L, snapshotFavorite = true, favoriteIds = emptySet()) shouldBe false
    }

    @Test
    fun `the snapshot is used only until the set has been read`() {
        isInLibrary(mangaId = 1L, snapshotFavorite = true, favoriteIds = null) shouldBe true
        isInLibrary(mangaId = 1L, snapshotFavorite = false, favoriteIds = null) shouldBe false
    }

    @Test
    fun `toggle regression - a title added after its page loaded offers removal, not adding`() {
        // Page loaded while the title was not in the library; then it was added.
        val snapshot = manga(id = 7L, favorite = false)
        snapshot.withLibraryState(favoriteIds = setOf(7L)).favorite shouldBe true
    }

    @Test
    fun `a title removed after its page loaded offers adding, not removal`() {
        val snapshot = manga(id = 7L, favorite = true)
        snapshot.withLibraryState(favoriteIds = setOf(8L)).favorite shouldBe false
    }

    @Test
    fun `an agreeing snapshot is returned as is`() {
        val snapshot = manga(id = 3L, favorite = true)
        snapshot.withLibraryState(setOf(3L)) shouldBeSameInstanceAs snapshot
        snapshot.withLibraryState(null) shouldBeSameInstanceAs snapshot
    }

    @Test
    fun `a list is copied only when an entry changed`() {
        val list = listOf(manga(1L, favorite = true), manga(2L, favorite = false))
        list.withLibraryState(setOf(1L)) shouldBeSameInstanceAs list
        list.withLibraryState(null) shouldBeSameInstanceAs list

        val updated = list.withLibraryState(setOf(2L))
        updated.map { it.id to it.favorite } shouldBe listOf(1L to false, 2L to true)
    }

    @Test
    fun `favorite ids from several sources merge into one set`() {
        mergeFavoriteIds(listOf(listOf(1L, 2L), emptyList(), setOf(2L, 3L))) shouldBe setOf(1L, 2L, 3L)
        mergeFavoriteIds(emptyList()) shouldBe emptySet()
    }
}
