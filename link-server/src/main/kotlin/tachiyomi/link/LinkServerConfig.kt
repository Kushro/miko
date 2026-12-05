// MIKO --> Link: server settings, built by the app from LinkPreferences when Link starts.
package tachiyomi.link

import tachiyomi.link.api.LinkScope

/**
 * Settings the server enforces. A change to any of them takes effect on the next start; settings
 * the backend applies (hidden categories, progress, trackers) are read live by the backend instead.
 */
data class LinkServerConfig(
    /** TCP port; the app proposes the next free one when it is taken. */
    val port: Int = DEFAULT_PORT,
    /**
     * Phone Wi-Fi address that requests must name in Host and that the UI shows. The socket
     * listens on all interfaces and every peer is checked to be private. Null only in tests.
     */
    val bindAddress: String? = null,
    /** Lifetime of a pairing code. */
    val codeExpirySeconds: Int = 120,
    /** Wrong codes accepted before pairing locks. */
    val maxAttempts: Int = 5,
    /** First lockout; each further lockout in the same run doubles it. */
    val lockoutSeconds: Int = 60,
    /** Scope given to newly paired devices. */
    val defaultScope: LinkScope = LinkScope.FULL,
    /** Hidden categories are visible to the web (informative; the backend applies the live value). */
    val showHiddenCategories: Boolean = false,
    /** Interval of the WebSocket `heartbeat` event. */
    val heartbeatSeconds: Int = 15,
    /** Sources searched at once by `GET /search` (same as global search). */
    val searchConcurrency: Int = 5,
    // MIKO --> Link improvements
    /** Longest one source may take in `GET /search` before its line becomes an `error` with `timeout`. */
    val sourceTimeoutSeconds: Int = 20,
    // MIKO <--
) {
    companion object {
        /** Port decided in the design. */
        const val DEFAULT_PORT = 4567
    }
}
// MIKO <--
