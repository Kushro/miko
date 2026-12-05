// MIKO --> Link: domain → API DTO mapping. Pure functions, unit-tested in LinkMappersTest.
package eu.kanade.tachiyomi.link.backend

import eu.kanade.domain.source.model.SourceKind
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.source.model.SManga
import tachiyomi.core.common.util.lang.compareToWithCollator
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.link.api.CategoryDto
import tachiyomi.link.api.ChapterDto
import tachiyomi.link.api.DownloadStateDto
import tachiyomi.link.api.LibraryMangaDto
import tachiyomi.link.api.MangaStatusDto
import tachiyomi.link.api.SourceGroupKind
import tachiyomi.link.api.SourceKindDto
import kotlin.random.Random

/** `/img/cover/{id}?v={coverLastModified}`: the query busts the browser cache when the cover changes. */
fun coverUrlOf(mangaId: Long, coverLastModified: Long): String = "/img/cover/$mangaId?v=$coverLastModified"

fun pageUrlOf(chapterId: Long, index: Int): String = "/img/page/$chapterId/$index"

fun sourceIconUrlOf(sourceId: Long): String = "/img/source/$sourceId"

fun mangaStatusOf(status: Long): MangaStatusDto = when (status.toInt()) {
    SManga.ONGOING -> MangaStatusDto.ONGOING
    SManga.COMPLETED -> MangaStatusDto.COMPLETED
    SManga.LICENSED -> MangaStatusDto.LICENSED
    SManga.PUBLISHING_FINISHED -> MangaStatusDto.PUBLISHING_FINISHED
    SManga.CANCELLED -> MangaStatusDto.CANCELLED
    SManga.ON_HIATUS -> MangaStatusDto.ON_HIATUS
    else -> MangaStatusDto.UNKNOWN
}

/** `LOCAL` and `NOT_INSTALLED` never reach the web: null. */
fun sourceKindDtoOf(kind: SourceKind): SourceKindDto? = when (kind) {
    SourceKind.BUILT_IN -> SourceKindDto.BUILT_IN
    SourceKind.BUILT_IN_DEDICATED -> SourceKindDto.BUILT_IN_DEDICATED
    SourceKind.EXTENSION -> SourceKindDto.EXTENSION
    SourceKind.EXTENSION_ENHANCED -> SourceKindDto.EXTENSION_ENHANCED
    SourceKind.LOCAL, SourceKind.NOT_INSTALLED -> null
}

fun sourceGroupOf(kind: SourceKindDto): SourceGroupKind = when (kind) {
    SourceKindDto.BUILT_IN, SourceKindDto.BUILT_IN_DEDICATED -> SourceGroupKind.BUILT_IN
    SourceKindDto.EXTENSION, SourceKindDto.EXTENSION_ENHANCED -> SourceGroupKind.EXTENSIONS
}

fun downloadStateOf(state: Download.State): DownloadStateDto = when (state) {
    Download.State.NOT_DOWNLOADED -> DownloadStateDto.NONE
    Download.State.QUEUE -> DownloadStateDto.QUEUED
    Download.State.DOWNLOADING -> DownloadStateDto.DOWNLOADING
    Download.State.DOWNLOADED -> DownloadStateDto.DOWNLOADED
    Download.State.ERROR -> DownloadStateDto.ERROR
}

fun Category.toLinkDto(mangaCount: Int): CategoryDto = CategoryDto(
    id = id,
    name = name,
    order = order,
    hidden = hidden,
    system = isSystemCategory,
    mangaCount = mangaCount,
)

/**
 * One library title. [visibleCategoryIds] is already filtered by the hidden-categories rule.
 * Title, author, artist and status are the custom ones when the user edited them.
 */
fun LibraryManga.toLinkDto(
    sourceName: String,
    visibleCategoryIds: List<Long>,
    downloadedCount: Int,
    nextChapterId: Long?,
): LibraryMangaDto = LibraryMangaDto(
    id = manga.id,
    title = manga.title,
    author = manga.author?.takeIf { it.isNotBlank() },
    artist = manga.artist?.takeIf { it.isNotBlank() },
    sourceId = manga.source.toString(),
    sourceName = sourceName,
    coverUrl = coverUrlOf(manga.id, manga.coverLastModified),
    status = mangaStatusOf(manga.status),
    categoryIds = visibleCategoryIds,
    unreadCount = unreadCount.toInt().coerceAtLeast(0),
    readCount = readCount.toInt(),
    chapterCount = totalChapters.toInt(),
    downloadedCount = downloadedCount,
    dateAdded = manga.dateAdded,
    lastReadAt = lastRead.takeIf { it > 0 },
    latestUploadAt = latestUpload.takeIf { it > 0 },
    nextChapterId = nextChapterId,
)

fun Chapter.toLinkDto(download: DownloadStateDto, downloadProgress: Int?): ChapterDto = ChapterDto(
    id = id,
    mangaId = mangaId,
    name = name,
    number = chapterNumber,
    scanlator = scanlator?.takeIf { it.isNotBlank() },
    uploadDate = dateUpload.takeIf { it > 0 },
    read = read,
    bookmark = bookmark,
    lastPageRead = lastPageRead.toInt(),
    download = download,
    downloadProgress = downloadProgress,
)

/** The page the reader opens at: the saved page, or 0 for a read chapter (it is read again from the start). */
fun startPageOf(chapter: Chapter): Int = if (chapter.read) 0 else chapter.lastPageRead.toInt().coerceAtLeast(0)

/**
 * Sorts library titles like `LibraryScreenModel.applySort` for one category: the sort's direction
 * applies to the key, ties fall back to the title. The tracker-mean, tag-list and rating sorts
 * need data the phone keeps per screen (tracks, tag order, ratings); Link falls back to the title
 * for those instead of guessing.
 */
fun sortLibrary(
    items: List<LibraryManga>,
    sort: LibrarySort,
    titleOf: (LibraryManga) -> String,
    randomSeed: Int,
): List<LibraryManga> {
    if (sort.type == LibrarySort.Type.Random) return items.shuffled(Random(randomSeed))

    val byTitle = Comparator<LibraryManga> { a, b ->
        titleOf(a).lowercase().compareToWithCollator(titleOf(b).lowercase())
    }
    val byKey: Comparator<LibraryManga> = when (sort.type) {
        LibrarySort.Type.LastRead -> compareBy<LibraryManga> { it.lastRead }
        LibrarySort.Type.LastUpdate -> compareBy<LibraryManga> { it.manga.lastUpdate }
        LibrarySort.Type.UnreadCount -> Comparator { a, b ->
            when {
                // Unread content first, whatever the direction (as the phone does).
                a.unreadCount == b.unreadCount -> 0
                a.unreadCount == 0L -> if (sort.isAscending) 1 else -1
                b.unreadCount == 0L -> if (sort.isAscending) -1 else 1
                else -> a.unreadCount.compareTo(b.unreadCount)
            }
        }
        LibrarySort.Type.TotalChapters -> compareBy<LibraryManga> { it.totalChapters }
        LibrarySort.Type.LatestChapter -> compareBy<LibraryManga> { it.latestUpload }
        LibrarySort.Type.ChapterFetchDate -> compareBy<LibraryManga> { it.chapterFetchedAt }
        LibrarySort.Type.DateAdded -> compareBy<LibraryManga> { it.manga.dateAdded }
        else -> byTitle
    }
    val directed = if (sort.isAscending) byKey else byKey.reversed()
    return items.sortedWith(directed.then(byTitle))
}

/** The first unread chapter in reading order (ascending), or null when everything is read. */
fun nextUnreadChapterId(chaptersInReadingOrder: List<Chapter>): Long? =
    chaptersInReadingOrder.firstOrNull { !it.read }?.id
// MIKO <--
