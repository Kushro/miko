// MIKO --> Link: domain → DTO mapping, library sort and the small pure helpers of the backend.
package eu.kanade.tachiyomi.link.backend

import eu.kanade.domain.source.model.SourceKind
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.source.model.SManga
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.link.api.DownloadStateDto
import tachiyomi.link.api.MangaStatusDto
import tachiyomi.link.api.SourceGroupKind
import tachiyomi.link.api.SourceKindDto

@Execution(ExecutionMode.CONCURRENT)
class LinkMappersTest {

    @Test
    fun `urls follow api md`() {
        coverUrlOf(12, 345) shouldBe "/img/cover/12?v=345"
        pageUrlOf(7, 3) shouldBe "/img/page/7/3"
        sourceIconUrlOf(-4242424242424242L) shouldBe "/img/source/-4242424242424242"
    }

    @Test
    fun `every SManga status maps, unknown values fall back`() {
        mangaStatusOf(SManga.ONGOING.toLong()) shouldBe MangaStatusDto.ONGOING
        mangaStatusOf(SManga.COMPLETED.toLong()) shouldBe MangaStatusDto.COMPLETED
        mangaStatusOf(SManga.LICENSED.toLong()) shouldBe MangaStatusDto.LICENSED
        mangaStatusOf(SManga.PUBLISHING_FINISHED.toLong()) shouldBe MangaStatusDto.PUBLISHING_FINISHED
        mangaStatusOf(SManga.CANCELLED.toLong()) shouldBe MangaStatusDto.CANCELLED
        mangaStatusOf(SManga.ON_HIATUS.toLong()) shouldBe MangaStatusDto.ON_HIATUS
        mangaStatusOf(SManga.UNKNOWN.toLong()) shouldBe MangaStatusDto.UNKNOWN
        mangaStatusOf(99) shouldBe MangaStatusDto.UNKNOWN
    }

    @Test
    fun `local and not installed sources never reach the web, the rest are grouped`() {
        sourceKindDtoOf(SourceKind.LOCAL) shouldBe null
        sourceKindDtoOf(SourceKind.NOT_INSTALLED) shouldBe null
        sourceKindDtoOf(SourceKind.BUILT_IN) shouldBe SourceKindDto.BUILT_IN
        sourceKindDtoOf(SourceKind.EXTENSION_ENHANCED) shouldBe SourceKindDto.EXTENSION_ENHANCED
        sourceGroupOf(SourceKindDto.BUILT_IN_DEDICATED) shouldBe SourceGroupKind.BUILT_IN
        sourceGroupOf(SourceKindDto.EXTENSION) shouldBe SourceGroupKind.EXTENSIONS
    }

    @Test
    fun `download states map one to one`() {
        downloadStateOf(Download.State.NOT_DOWNLOADED) shouldBe DownloadStateDto.NONE
        downloadStateOf(Download.State.QUEUE) shouldBe DownloadStateDto.QUEUED
        downloadStateOf(Download.State.DOWNLOADING) shouldBe DownloadStateDto.DOWNLOADING
        downloadStateOf(Download.State.DOWNLOADED) shouldBe DownloadStateDto.DOWNLOADED
        downloadStateOf(Download.State.ERROR) shouldBe DownloadStateDto.ERROR
    }

    @Test
    fun `library titles map with visible categories only and clamped counters`() {
        val item = testLibraryManga(id = 5, categories = listOf(1L, 2L), total = 10, read = 4, lastRead = 0)

        val dto = item.toLinkDto(
            sourceName = "Source",
            visibleCategoryIds = listOf(1L),
            downloadedCount = 3,
            nextChapterId = 77,
        )

        dto.id shouldBe 5
        dto.title shouldBe "Title 5"
        dto.sourceId shouldBe "1"
        dto.categoryIds shouldBe listOf(1L)
        dto.unreadCount shouldBe 6
        dto.readCount shouldBe 4
        dto.chapterCount shouldBe 10
        dto.downloadedCount shouldBe 3
        dto.lastReadAt shouldBe null
        dto.nextChapterId shouldBe 77
        dto.coverUrl shouldBe "/img/cover/5?v=0"
    }

    @Test
    fun `chapters map and a read chapter reopens at the first page`() {
        val chapter = testChapter(id = 3, read = true, lastPageRead = 12)
        val dto = chapter.toLinkDto(DownloadStateDto.DOWNLOADED, null)

        dto.read shouldBe true
        dto.lastPageRead shouldBe 12
        dto.uploadDate shouldBe null
        startPageOf(chapter) shouldBe 0
        startPageOf(chapter.copy(read = false)) shouldBe 12
    }

    @Test
    fun `next chapter is the first unread one in reading order`() {
        val chapters = listOf(testChapter(1, read = true), testChapter(2), testChapter(3))
        nextUnreadChapterId(chapters) shouldBe 2
        nextUnreadChapterId(chapters.map { it.copy(read = true) }) shouldBe null
    }

    @Test
    fun `library sort applies direction and breaks ties by title`() {
        val items = listOf(
            testLibraryManga(1, title = "Bravo", dateAdded = 10),
            testLibraryManga(2, title = "alpha", dateAdded = 10),
            testLibraryManga(3, title = "Charlie", dateAdded = 30),
        )
        fun sorted(type: LibrarySort.Type, direction: LibrarySort.Direction) = sortLibrary(
            items,
            LibrarySort(type, direction),
            titleOf = { it.manga.ogTitle },
            randomSeed = 0,
        ).map { it.id }

        sorted(LibrarySort.Type.Alphabetical, LibrarySort.Direction.Ascending) shouldBe listOf(2L, 1L, 3L)
        sorted(LibrarySort.Type.DateAdded, LibrarySort.Direction.Ascending) shouldBe listOf(2L, 1L, 3L)
        sorted(LibrarySort.Type.DateAdded, LibrarySort.Direction.Descending) shouldBe listOf(3L, 2L, 1L)
    }

    @Test
    fun `unread sort keeps titles with unread chapters first in both directions`() {
        val items = listOf(
            testLibraryManga(1, total = 10, read = 10),
            testLibraryManga(2, total = 10, read = 5),
            testLibraryManga(3, total = 10, read = 8),
        )
        fun sorted(direction: LibrarySort.Direction) = sortLibrary(
            items,
            LibrarySort(LibrarySort.Type.UnreadCount, direction),
            titleOf = { it.manga.ogTitle },
            randomSeed = 0,
        ).map { it.id }

        sorted(LibrarySort.Direction.Ascending) shouldBe listOf(3L, 2L, 1L)
        sorted(LibrarySort.Direction.Descending) shouldBe listOf(2L, 3L, 1L)
    }

    @Test
    fun `random sort is stable for one seed`() {
        val items = (1L..20L).map { testLibraryManga(it) }
        val sort = LibrarySort(LibrarySort.Type.Random, LibrarySort.Direction.Ascending)
        val first = sortLibrary(items, sort, { it.manga.ogTitle }, randomSeed = 7).map { it.id }
        val second = sortLibrary(items, sort, { it.manga.ogTitle }, randomSeed = 7).map { it.id }
        first shouldBe second
    }

    @Test
    fun `a reorder from the web keeps hidden categories in their place`() {
        mergeCategoryOrder(
            current = listOf(1L, 2L, 3L, 4L),
            visibleInNewOrder = listOf(4L, 3L, 1L),
            visible = setOf(1L, 3L, 4L),
        ) shouldBe listOf(4L, 2L, 3L, 1L)
    }

    @Test
    fun `changed ids include added, removed and modified titles`() {
        val before = listOf(testLibraryManga(1), testLibraryManga(2), testLibraryManga(3)).associateBy { it.id }
        val after = listOf(testLibraryManga(1), testLibraryManga(2, read = 1), testLibraryManga(4))
            .associateBy { it.id }
        changedIds(before, after).toSet() shouldBe setOf(2L, 3L, 4L)
    }
}
// MIKO <--
