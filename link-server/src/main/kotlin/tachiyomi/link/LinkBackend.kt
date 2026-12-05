// MIKO --> Link: the seam between the server (this module) and the app's interactors.
package tachiyomi.link

import kotlinx.coroutines.flow.Flow
import tachiyomi.link.api.AddMangaRequest
import tachiyomi.link.api.AddMangaResponse
import tachiyomi.link.api.CategoriesChangeResponse
import tachiyomi.link.api.CategoriesResponse
import tachiyomi.link.api.ChaptersResponse
import tachiyomi.link.api.DownloadQueueResponse
import tachiyomi.link.api.DuplicateCheckResponse
import tachiyomi.link.api.LibraryResponse
import tachiyomi.link.api.LinkEvent
import tachiyomi.link.api.MangaDetailDto
import tachiyomi.link.api.MigrateMangaRequest
import tachiyomi.link.api.MigrateMangaResponse
import tachiyomi.link.api.MoveMangaRequest
import tachiyomi.link.api.PagesResponse
import tachiyomi.link.api.PhoneInfoDto
import tachiyomi.link.api.PresetRequest
import tachiyomi.link.api.ProgressRequest
import tachiyomi.link.api.ProgressResponse
import tachiyomi.link.api.ReadStateChangeResponse
import tachiyomi.link.api.RemoveFromLibraryResponse
import tachiyomi.link.api.ReorderCategoriesResponse
import tachiyomi.link.api.RestoreCategoriesRequest
import tachiyomi.link.api.RestoreReadStateRequest
import tachiyomi.link.api.RestoreToLibraryRequest
import tachiyomi.link.api.SetCategoriesRequest
import tachiyomi.link.api.SetReadRequest
import tachiyomi.link.api.SourcePresetDto
import tachiyomi.link.api.SourceSearchResultDto
import tachiyomi.link.api.SourcesResponse
import tachiyomi.link.api.WebSettingsDto

/**
 * Everything Link can do to the phone, one suspend function per API operation (see api.md).
 * Implemented in the app on top of the existing interactors; it applies the hidden-categories,
 * save-progress and update-trackers settings itself and reports failures as [LinkApiException].
 * Scope checks, pairing, Host/Origin checks and per-device events are the server's job, not this.
 */
interface LinkBackend {

    /** Library/category/manga/progress/download/settings changes; per-device events come from the server. */
    val events: Flow<LinkEvent>

    /** Phone status for `GET /session`. */
    suspend fun phoneInfo(): PhoneInfoDto

    /** `GET /settings`. */
    suspend fun settings(): WebSettingsDto

    /** `GET /library`. */
    suspend fun library(): LibraryResponse

    /** `GET /categories`. */
    suspend fun categories(): CategoriesResponse

    /** `PUT /categories/order`; [categoryIds] are the visible categories in their new order. */
    suspend fun reorderCategories(categoryIds: List<Long>): ReorderCategoriesResponse

    /** `GET /sources`, filtered like global search. */
    suspend fun sources(): SourcesResponse

    /** `GET /search`: page 1 of each of [sourceIds] (null = all visible), one item per source as it finishes. */
    fun search(query: String, sourceIds: List<String>?): Flow<SourceSearchResultDto>

    // MIKO --> Link improvements
    /**
     * [search] with at most [perSourceLimit] hits per source. The server calls this one (with one
     * source id at a time) and also truncates what comes back, so the default, which ignores the
     * limit, is correct. Override it to cut the source's hits *before* storing them with
     * `NetworkToLocalManga`, which is where the time goes.
     */
    fun search(query: String, sourceIds: List<String>?, perSourceLimit: Int): Flow<SourceSearchResultDto> =
        search(query, sourceIds)

    /** `POST /presets`; throws [LinkApiException] `preset_exists` (409) or `bad_request` (400, unknown sources). */
    suspend fun createPreset(request: PresetRequest): SourcePresetDto

    /** `PUT /presets/{name}`, renaming when `request.name` differs; `not_found` (404) or `preset_exists` (409). */
    suspend fun updatePreset(name: String, request: PresetRequest): SourcePresetDto

    /**
     * `DELETE /presets/{name}`; `not_found` (404). Deleting the active preset leaves no preset active.
     * All three preset calls emit [LinkEvent.SourcesChanged] through [events] (the server does not).
     */
    suspend fun deletePreset(name: String)
    // MIKO <--

    /** `GET /sources/{id}/search`: one page of one source (retry or "more"). */
    suspend fun searchSource(sourceId: String, query: String, page: Int): SourceSearchResultDto

    /** `POST /manga/check`. */
    suspend fun checkDuplicates(mangaId: Long): DuplicateCheckResponse

    /** `POST /manga`; throws [LinkApiException] with `duplicate` or `already_in_library`. */
    suspend fun addToLibrary(request: AddMangaRequest): AddMangaResponse

    /** `POST /manga/migrate`. */
    suspend fun migrateManga(request: MigrateMangaRequest): MigrateMangaResponse

    /** `PUT /library/categories`. */
    suspend fun setCategories(request: SetCategoriesRequest): CategoriesChangeResponse

    /** `POST /library/move`. */
    suspend fun moveManga(request: MoveMangaRequest): CategoriesChangeResponse

    /** `PUT /library/categories/restore`. */
    suspend fun restoreCategories(request: RestoreCategoriesRequest): CategoriesChangeResponse

    /** `POST /library/remove`. */
    suspend fun removeFromLibrary(mangaIds: List<Long>): RemoveFromLibraryResponse

    /** `POST /library/restore`. */
    suspend fun restoreToLibrary(request: RestoreToLibraryRequest)

    /** `GET /manga/{id}`; [refresh] fetches details from the source first. */
    suspend fun mangaDetail(mangaId: Long, refresh: Boolean): MangaDetailDto

    /** `GET /manga/{id}/chapters`; [refresh] syncs chapters with the source first. */
    suspend fun chapters(mangaId: Long, refresh: Boolean): ChaptersResponse

    /** `POST /chapters/read`. */
    suspend fun setRead(request: SetReadRequest): ReadStateChangeResponse

    /** `POST /chapters/read/restore`. */
    suspend fun restoreReadState(request: RestoreReadStateRequest): ReadStateChangeResponse

    /** `GET /chapters/{id}/pages`; may hit the network to fetch the page list. */
    suspend fun pages(chapterId: Long): PagesResponse

    /** `PUT /chapters/{id}/progress` from device [deviceId] (echoed in `chapter.progress`). */
    suspend fun saveProgress(chapterId: Long, request: ProgressRequest, deviceId: String): ProgressResponse

    /** `GET /img/…`: downloaded file, then chapter/cover cache, then the source; null when it does not exist. */
    suspend fun openImage(request: LinkImageRequest): LinkImage?

    /** `GET /downloads`. */
    suspend fun downloadQueue(): DownloadQueueResponse

    /** `POST /downloads`. */
    suspend fun enqueueDownloads(chapterIds: List<Long>)

    /** `POST /downloads/pause`. */
    suspend fun pauseDownloads()

    /** `POST /downloads/resume`. */
    suspend fun resumeDownloads()

    /** `POST /downloads/cancel`. */
    suspend fun cancelDownloads(chapterIds: List<Long>)
}
// MIKO <--
