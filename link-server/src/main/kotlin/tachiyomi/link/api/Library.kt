// MIKO --> Link API contract (docs/features/link/api.md). Library, categories and bulk edits.
package tachiyomi.link.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Publication status, mirroring `SManga.status`. */
@Serializable
enum class MangaStatusDto {
    @SerialName("unknown")
    UNKNOWN,

    @SerialName("ongoing")
    ONGOING,

    @SerialName("completed")
    COMPLETED,

    @SerialName("licensed")
    LICENSED,

    @SerialName("publishing_finished")
    PUBLISHING_FINISHED,

    @SerialName("cancelled")
    CANCELLED,

    @SerialName("on_hiatus")
    ON_HIATUS,
}

/** A library category as the web may see it (hidden ones only when the Link setting allows). */
@Serializable
data class CategoryDto(
    val id: Long,
    val name: String,
    val order: Long,
    val hidden: Boolean,
    val system: Boolean,
    val mangaCount: Int,
)

/** `GET /api/v1/categories`. */
@Serializable
data class CategoriesResponse(val categories: List<CategoryDto>)

/** One library title for the grid. */
@Serializable
data class LibraryMangaDto(
    val id: Long,
    val title: String,
    val author: String? = null,
    val artist: String? = null,
    val sourceId: String,
    val sourceName: String,
    val coverUrl: String,
    val status: MangaStatusDto,
    val categoryIds: List<Long>,
    val unreadCount: Int,
    val readCount: Int,
    val chapterCount: Int,
    val downloadedCount: Int,
    val dateAdded: Long,
    val lastReadAt: Long? = null,
    val latestUploadAt: Long? = null,
    val nextChapterId: Long? = null,
)

/** Titles of one category in the phone's sort order for that category. */
@Serializable
data class CategoryOrderDto(
    val categoryId: Long,
    val mangaIds: List<Long>,
)

/** `GET /api/v1/library`: the visible library in one round trip. */
@Serializable
data class LibraryResponse(
    val categories: List<CategoryDto>,
    val manga: List<LibraryMangaDto>,
    val order: List<CategoryOrderDto>,
    val allOrder: List<Long>,
)

/** `PUT /api/v1/categories/order`: every visible category id, in the new order. */
@Serializable
data class ReorderCategoriesRequest(val categoryIds: List<Long>)

/** Visible category order before a reorder; sending it back as a reorder undoes it. */
@Serializable
data class ReorderCategoriesResponse(val previous: List<Long>)

/** The visible categories one title belongs to. */
@Serializable
data class MangaCategoriesDto(
    val mangaId: Long,
    val categoryIds: List<Long>,
)

/** `PUT /api/v1/library/categories`: give every listed title exactly these categories. */
@Serializable
data class SetCategoriesRequest(
    val mangaIds: List<Long>,
    val categoryIds: List<Long>,
)

/** `POST /api/v1/library/move`: add and remove categories on several titles at once. */
@Serializable
data class MoveMangaRequest(
    val mangaIds: List<Long>,
    val addCategoryIds: List<Long> = emptyList(),
    val removeCategoryIds: List<Long> = emptyList(),
)

/** `PUT /api/v1/library/categories/restore`: put back per-title category lists (undo). */
@Serializable
data class RestoreCategoriesRequest(val entries: List<MangaCategoriesDto>)

/** Category lists of the touched titles before the change, ready for the restore call. */
@Serializable
data class CategoriesChangeResponse(val previous: List<MangaCategoriesDto>)

/** `POST /api/v1/library/remove`: take titles out of the library (downloads are kept). */
@Serializable
data class RemoveFromLibraryRequest(val mangaIds: List<Long>)

/** What a removed title had, so `POST /library/restore` can put it back unchanged. */
@Serializable
data class RemovedMangaDto(
    val mangaId: Long,
    val categoryIds: List<Long>,
    val dateAdded: Long,
)

/** Response of a removal: the state needed to undo it. */
@Serializable
data class RemoveFromLibraryResponse(val previous: List<RemovedMangaDto>)

/** `POST /api/v1/library/restore`: undo of a removal. */
@Serializable
data class RestoreToLibraryRequest(val entries: List<RemovedMangaDto>)
// MIKO <--
