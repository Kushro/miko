package tachiyomi.domain.journal

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.journal.interactor.composeDefaultChapterFlags
import tachiyomi.domain.journal.model.CategoryAssignment
import tachiyomi.domain.journal.model.CategoryRef
import tachiyomi.domain.journal.model.JournalCodec
import tachiyomi.domain.journal.model.MangaSnapshot
import tachiyomi.domain.manga.model.Manga

class JournalModelsTest {

    @Test
    fun `replace drops category 0 and duplicates`() {
        CategoryAssignment.Replace(listOf(0L, 3L, 3L, 1L)).resolve(listOf(2L)) shouldContainExactly listOf(3L, 1L)
    }

    @Test
    fun `delta removes, then adds, never keeping 0`() {
        CategoryAssignment.Delta(add = listOf(4L, 0L), remove = listOf(1L))
            .resolve(listOf(0L, 1L, 2L)) shouldContainExactly listOf(2L, 4L)
    }

    @Test
    fun `snapshots compare by value regardless of category order and the 0 sentinel`() {
        val a = MangaSnapshot(true, 1L, listOf(CategoryRef(2, "B"), CategoryRef(0, ""), CategoryRef(1, "A")), 5L)
        val b = MangaSnapshot(true, 1L, listOf(CategoryRef(1, "A"), CategoryRef(2, "B")), 5L)
        a.normalized() shouldBe b.normalized()
    }

    @Test
    fun `codec round trip and unreadable payloads`() {
        val snapshot = MangaSnapshot(false, 42L, listOf(CategoryRef(7, "Leyendo")), 0x100L)
        JournalCodec.decode(JournalCodec.encode(snapshot)) shouldBe snapshot
        JournalCodec.decode("""{"favorite":true,"dateAdded":1,"categories":[],"chapterFlags":0,"later":1}""") shouldBe
            MangaSnapshot(true, 1L, emptyList(), 0L)
        JournalCodec.decode("not json") shouldBe null
    }

    @Test
    fun `default chapter flags keep only the scanlator priority bit`() {
        val current = Manga.CHAPTER_SCANLATOR_PRIORITY_MASK or Manga.CHAPTER_SORTING_MASK or Manga.CHAPTER_UNREAD_MASK
        val flags = composeDefaultChapterFlags(
            currentFlags = current,
            unreadFilter = Manga.SHOW_ALL,
            downloadedFilter = Manga.SHOW_ALL,
            bookmarkedFilter = Manga.SHOW_ALL,
            sortingMode = Manga.CHAPTER_SORTING_SOURCE,
            sortingDirection = Manga.CHAPTER_SORT_DESC,
            displayMode = Manga.CHAPTER_DISPLAY_MASK,
        )
        flags shouldBe (Manga.CHAPTER_SCANLATOR_PRIORITY_MASK or Manga.CHAPTER_DISPLAY_MASK)
    }
}
