// MIKO --> Link API contract (docs/features/link/api.md). Details, chapters, reader and downloads.
package tachiyomi.link.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `GET /api/v1/manga/{id}`: the details panel; works for library titles and search hits. */
@Serializable
data class MangaDetailDto(
    val id: Long,
    val title: String,
    val author: String? = null,
    val artist: String? = null,
    val description: String? = null,
    val genres: List<String> = emptyList(),
    val status: MangaStatusDto,
    val sourceId: String,
    val sourceName: String,
    val sourceKind: SourceKindDto? = null,
    val coverUrl: String,
    val webUrl: String? = null,
    val inLibrary: Boolean,
    val categoryIds: List<Long>,
    val dateAdded: Long? = null,
    val lastUpdatedAt: Long? = null,
    val chapterCount: Int,
    val unreadCount: Int,
)

/** Where a chapter is in the phone's download pipeline. */
@Serializable
enum class DownloadStateDto {
    @SerialName("none")
    NONE,

    @SerialName("queued")
    QUEUED,

    @SerialName("downloading")
    DOWNLOADING,

    @SerialName("downloaded")
    DOWNLOADED,

    @SerialName("error")
    ERROR,
}

/** One chapter row. */
@Serializable
data class ChapterDto(
    val id: Long,
    val mangaId: Long,
    val name: String,
    val number: Double,
    val scanlator: String? = null,
    val uploadDate: Long? = null,
    val read: Boolean,
    val bookmark: Boolean,
    val lastPageRead: Int,
    val download: DownloadStateDto,
    val downloadProgress: Int? = null,
)

/** `GET /api/v1/manga/{id}/chapters`, in the phone's chapter order for that title. */
@Serializable
data class ChaptersResponse(
    val mangaId: Long,
    val chapters: List<ChapterDto>,
)

/** `POST /api/v1/chapters/read`: mark chapters, or every chapter of whole titles, read or unread. */
@Serializable
data class SetReadRequest(
    val read: Boolean,
    val chapterIds: List<Long> = emptyList(),
    val mangaIds: List<Long> = emptyList(),
)

/** Read state of one chapter, as returned before a change and accepted by the restore call. */
@Serializable
data class ChapterReadStateDto(
    val chapterId: Long,
    val read: Boolean,
    val lastPageRead: Int,
)

/** State of the touched chapters before a read/unread change. */
@Serializable
data class ReadStateChangeResponse(val previous: List<ChapterReadStateDto>)

/** `POST /api/v1/chapters/read/restore`: undo of a read/unread change. */
@Serializable
data class RestoreReadStateRequest(val entries: List<ChapterReadStateDto>)

/** One page of a chapter; `url` points at the image proxy. */
@Serializable
data class PageDto(
    val index: Int,
    val url: String,
)

/** `GET /api/v1/chapters/{id}/pages`: everything the web reader needs to open a chapter. */
@Serializable
data class PagesResponse(
    val chapterId: Long,
    val mangaId: Long,
    val chapterName: String,
    val pages: List<PageDto>,
    val startPage: Int,
    val prevChapterId: Long? = null,
    val nextChapterId: Long? = null,
    val incognito: Boolean,
)

/** `PUT /api/v1/chapters/{id}/progress`: the page on screen (0-based) and whether the end was reached. */
@Serializable
data class ProgressRequest(
    val page: Int,
    val totalPages: Int,
    val finished: Boolean = false,
    val readDurationMs: Long = 0,
)

/** What the phone actually did with a progress report. */
@Serializable
data class ProgressResponse(
    val saved: Boolean,
    val read: Boolean,
    val trackersUpdated: Boolean,
)

/** One entry of the phone's download queue. */
@Serializable
data class DownloadItemDto(
    val chapterId: Long,
    val mangaId: Long,
    val mangaTitle: String,
    val chapterName: String,
    val state: DownloadStateDto,
    val progress: Int,
    val pagesDownloaded: Int? = null,
    val totalPages: Int? = null,
)

/** `GET /api/v1/downloads`. `waitingReason` is set while a Miko restriction holds the queue. */
@Serializable
data class DownloadQueueResponse(
    val running: Boolean,
    val waitingReason: String? = null,
    val items: List<DownloadItemDto>,
)

/** `POST /api/v1/downloads` and `POST /api/v1/downloads/cancel`. */
@Serializable
data class ChapterIdsRequest(val chapterIds: List<Long>)
// MIKO <--
