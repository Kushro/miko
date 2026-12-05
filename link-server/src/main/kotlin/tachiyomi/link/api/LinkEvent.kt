// MIKO --> Link API contract (docs/features/link/api.md). WebSocket events, server to browser.
package tachiyomi.link.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A WebSocket frame `{"type": …, …}`; events only say what changed, the web refetches. */
@Serializable
sealed interface LinkEvent {

    /** Library membership or counters changed; empty `mangaIds` means "refetch everything". */
    @Serializable
    @SerialName("library.changed")
    data class LibraryChanged(val mangaIds: List<Long> = emptyList()) : LinkEvent

    /** Categories were created, renamed, reordered, hidden or deleted. */
    @Serializable
    @SerialName("categories.changed")
    data object CategoriesChanged : LinkEvent

    /** Details or chapter list of one title changed. */
    @Serializable
    @SerialName("manga.changed")
    data class MangaChanged(val mangaId: Long) : LinkEvent

    /** Someone saved progress; `deviceId` is null when it came from the phone's own reader. */
    @Serializable
    @SerialName("chapter.progress")
    data class ChapterProgress(
        val mangaId: Long,
        val chapterId: Long,
        val page: Int,
        val read: Boolean,
        val deviceId: String? = null,
    ) : LinkEvent

    /** A queued chapter moved forward or changed state. */
    @Serializable
    @SerialName("download.progress")
    data class DownloadProgress(
        val mangaId: Long,
        val chapterId: Long,
        val state: DownloadStateDto,
        val progress: Int,
    ) : LinkEvent

    /** The queue was added to, paused, resumed or emptied. */
    @Serializable
    @SerialName("download.queue")
    data class DownloadQueueChanged(val running: Boolean) : LinkEvent

    /** A Link or reader setting the web honours changed; refetch `GET /settings` (and the library). */
    @Serializable
    @SerialName("settings.changed")
    data object SettingsChanged : LinkEvent

    // MIKO --> Link improvements
    /** Sources, pins, presets or the active preset changed; refetch `GET /sources`. */
    @Serializable
    @SerialName("sources.changed")
    data object SourcesChanged : LinkEvent
    // MIKO <--

    /** This browser was revoked on the phone; the server closes the socket right after. */
    @Serializable
    @SerialName("session.revoked")
    data object SessionRevoked : LinkEvent

    /** This browser's permission changed on the phone. */
    @Serializable
    @SerialName("scope.changed")
    data class ScopeChanged(val scope: LinkScope) : LinkEvent

    /** Link is about to stop; the socket closes right after. */
    @Serializable
    @SerialName("link.stopping")
    data class LinkStopping(val reason: StopReason) : LinkEvent

    /** Sent every 15 s; two missed beats mean the phone is gone. */
    @Serializable
    @SerialName("heartbeat")
    data class Heartbeat(val serverTime: Long) : LinkEvent
}

/** Why Link stopped. */
@Serializable
enum class StopReason {
    @SerialName("user")
    USER,

    @SerialName("idle")
    IDLE,

    @SerialName("wifi_lost")
    WIFI_LOST,

    @SerialName("time_limit")
    TIME_LIMIT,

    @SerialName("error")
    ERROR,
}
// MIKO <--
