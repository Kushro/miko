// MIKO --> Link API contract (docs/features/link/api.md). Shared, error and session types.
package tachiyomi.link.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What a paired browser may do: everything, or read and save its own reading progress. */
@Serializable
enum class LinkScope {
    @SerialName("full")
    FULL,

    @SerialName("read-only")
    READ_ONLY,
}

/** Machine-readable `error` field of every non-2xx JSON response. */
@Serializable
enum class LinkErrorCode {
    @SerialName("bad_request")
    BAD_REQUEST,

    @SerialName("not_paired")
    NOT_PAIRED,

    @SerialName("invalid_code")
    INVALID_CODE,

    @SerialName("read_only")
    READ_ONLY,

    @SerialName("bad_origin")
    BAD_ORIGIN,

    @SerialName("not_found")
    NOT_FOUND,

    @SerialName("duplicate")
    DUPLICATE,

    @SerialName("already_in_library")
    ALREADY_IN_LIBRARY,

    @SerialName("pairing_locked")
    PAIRING_LOCKED,

    @SerialName("pairing_closed")
    PAIRING_CLOSED,

    @SerialName("too_many_attempts")
    TOO_MANY_ATTEMPTS,

    @SerialName("challenge_required")
    CHALLENGE_REQUIRED,

    @SerialName("source_error")
    SOURCE_ERROR,

    @SerialName("internal")
    INTERNAL,

    // MIKO --> Link improvements: a source preset with that name already exists.
    @SerialName("preset_exists")
    PRESET_EXISTS,
    // MIKO <--
}

/** Body of every error response; the optional fields are set only by the errors that need them. */
@Serializable
data class ErrorResponse(
    val error: LinkErrorCode,
    val message: String,
    val duplicates: List<DuplicateDto>? = null,
    val mangaId: Long? = null,
    val retryAfterSeconds: Int? = null,
    val attemptsLeft: Int? = null,
    val sourceName: String? = null,
)

/** Body of writes that have nothing else to return. */
@Serializable
data class OkResponse(val ok: Boolean = true)

/** `POST /api/v1/pair`: the six-digit code shown on the phone plus a label for the device list. */
@Serializable
data class PairRequest(
    val code: String,
    val deviceName: String,
)

/** `POST /pair` and `GET /session`: who this browser is and what the phone looks like. */
@Serializable
data class SessionResponse(
    val deviceId: String,
    val deviceName: String,
    val scope: LinkScope,
    val pairedAt: Long,
    val phone: PhoneInfoDto,
)

/** Status of the phone shown in the web's side panel. */
@Serializable
data class PhoneInfoDto(
    val model: String,
    val appVersion: String,
    val batteryPercent: Int? = null,
    val charging: Boolean? = null,
    val wifiName: String? = null,
    val incognito: Boolean,
)

/** Reading mode the web reader opens in. */
@Serializable
enum class ReaderModeDto {
    @SerialName("webtoon")
    WEBTOON,

    @SerialName("paged")
    PAGED,
}

/** `GET /api/v1/settings`: phone settings the web must honour; read-only from the web. */
@Serializable
data class WebSettingsDto(
    val showHiddenCategories: Boolean,
    val saveProgress: Boolean,
    val updateTrackers: Boolean,
    val incognito: Boolean,
    val defaultCategoryId: Long?,
    val readerMode: ReaderModeDto,
    val preloadPages: Int,
    val showNsfwSources: Boolean,
    val autoStopMinutes: Int,
)
// MIKO <--
