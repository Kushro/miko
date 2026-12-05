// MIKO --> Link API contract (docs/features/link/api.md). Sources, search, add and migrate.
package tachiyomi.link.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The two groups of the web's source list. */
@Serializable
enum class SourceGroupKind {
    @SerialName("built-in")
    BUILT_IN,

    @SerialName("extensions")
    EXTENSIONS,
}

/** `SourceKind` of the app, minus `LOCAL` and `NOT_INSTALLED`, which never reach the web. */
@Serializable
enum class SourceKindDto {
    @SerialName("built-in")
    BUILT_IN,

    @SerialName("built-in-dedicated")
    BUILT_IN_DEDICATED,

    @SerialName("extension")
    EXTENSION,

    @SerialName("extension-enhanced")
    EXTENSION_ENHANCED,
}

/** A searchable source. `id` is a string because source ids are 64-bit and overflow JS numbers. */
@Serializable
data class SourceDto(
    val id: String,
    val name: String,
    val lang: String,
    val kind: SourceKindDto,
    val nsfw: Boolean,
    val pinned: Boolean,
    val supportsLatest: Boolean,
    val iconUrl: String? = null,
)

/** One group of sources, in the phone's order. */
@Serializable
data class SourceGroupDto(
    val kind: SourceGroupKind,
    val sources: List<SourceDto>,
)

/** `GET /api/v1/sources`. */
@Serializable
data class SourcesResponse(
    val groups: List<SourceGroupDto>,
    val languages: List<String>,
    // MIKO --> Link improvements: the phone's source groups (SY source categories).
    val presets: List<SourcePresetDto> = emptyList(),
    // MIKO <--
)

// MIKO --> Link improvements: source presets.
/**
 * A group of sources the phone keeps (a SY source category). [sourceIds] lists only sources visible
 * to the web; [active] is the preset that filters the phone's Sources tab and global search.
 */
@Serializable
data class SourcePresetDto(
    val name: String,
    val sourceIds: List<String>,
    val active: Boolean,
)

/** `POST /api/v1/presets` and `PUT /api/v1/presets/{name}`: the preset's (new) name and members. */
@Serializable
data class PresetRequest(
    val name: String,
    val sourceIds: List<String>,
)
// MIKO <--

/** A search hit, already stored locally (like the app's browse), so it has a manga id. */
@Serializable
data class SearchMangaDto(
    val mangaId: Long,
    val sourceId: String,
    val title: String,
    val coverUrl: String,
    val author: String? = null,
    val inLibrary: Boolean,
)

/** Outcome of searching one source. */
@Serializable
enum class SearchStatus {
    @SerialName("ok")
    OK,

    @SerialName("error")
    ERROR,

    @SerialName("challenge")
    CHALLENGE,
}

/** Results of one source for one query page; one NDJSON line of `GET /search`. */
@Serializable
data class SourceSearchResultDto(
    val sourceId: String,
    val sourceName: String,
    val page: Int,
    val status: SearchStatus,
    val manga: List<SearchMangaDto> = emptyList(),
    val hasNextPage: Boolean = false,
    val error: String? = null,
    // MIKO --> Link improvements: how long this source took, so the web can show slow sources.
    val elapsedMs: Long? = null,
    // MIKO <--
)

/** Exact title match (`GetDuplicateLibraryManga`) or a similar title (`PossibleDuplicates`). */
@Serializable
enum class DuplicateKind {
    @SerialName("exact")
    EXACT,

    @SerialName("possible")
    POSSIBLE,
}

/** A library title that may be the same work as the one being added. */
@Serializable
data class DuplicateDto(
    val manga: LibraryMangaDto,
    val kind: DuplicateKind,
)

/** `POST /api/v1/manga/check`: run the add checks without adding. */
@Serializable
data class DuplicateCheckRequest(val mangaId: Long)

/** What the web must show before adding: already in library, duplicates, preselected categories. */
@Serializable
data class DuplicateCheckResponse(
    val inLibrary: Boolean,
    val duplicates: List<DuplicateDto>,
    val defaultCategoryIds: List<Long>,
)

/** `POST /api/v1/manga`: add a search hit to the library. `categoryIds = null` uses the phone default. */
@Serializable
data class AddMangaRequest(
    val mangaId: Long,
    val categoryIds: List<Long>? = null,
    val force: Boolean = false,
)

/** The added title and the categories it ended up in. */
@Serializable
data class AddMangaResponse(
    val mangaId: Long,
    val categoryIds: List<Long>,
    // MIKO --> Link improvements: details, chapters and trackers still loading; `manga.changed` follows.
    val detailsPending: Boolean = false,
    // MIKO <--
)

/** What a migration carries over, mirroring `MigrationFlag`. */
@Serializable
enum class MigrationFlagDto {
    @SerialName("chapters")
    CHAPTERS,

    @SerialName("categories")
    CATEGORIES,

    @SerialName("tracks")
    TRACKS,

    @SerialName("custom-cover")
    CUSTOM_COVER,

    @SerialName("notes")
    NOTES,

    @SerialName("remove-download")
    REMOVE_DOWNLOAD,
}

/** `POST /api/v1/manga/migrate`: move a library title to the hit the duplicate dialog offered. */
@Serializable
data class MigrateMangaRequest(
    val fromMangaId: Long,
    val toMangaId: Long,
    val replace: Boolean = true,
    val flags: List<MigrationFlagDto>? = null,
)

/** The library title after migrating. */
@Serializable
data class MigrateMangaResponse(val mangaId: Long)
// MIKO <--
