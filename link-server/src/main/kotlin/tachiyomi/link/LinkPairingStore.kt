// MIKO --> Link: persisted paired browsers.
package tachiyomi.link

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import tachiyomi.link.api.LinkScope

/** A paired browser; only the SHA-256 hex of its token is ever stored. */
@Serializable
data class LinkPairedDevice(
    val id: String,
    val name: String,
    val tokenHash: String,
    val scope: LinkScope,
    val pairedAt: Long,
    val lastSeen: Long,
)

/** Storage of paired browsers; the app keeps them in a backup-excluded preference. */
interface LinkPairingStore {

    /** Every paired device, re-emitted on each change (the server closes revoked sessions from it). */
    val devices: Flow<List<LinkPairedDevice>>

    /** The device whose token hashes to [tokenHash], or null. */
    suspend fun findByTokenHash(tokenHash: String): LinkPairedDevice?

    /** Stores a newly paired device. */
    suspend fun add(device: LinkPairedDevice)

    /** Forgets a device; its cookie stops working at once. */
    suspend fun revoke(deviceId: String)

    /** Changes what a device may do, without re-pairing. */
    suspend fun setScope(deviceId: String, scope: LinkScope)

    /** Records activity; the server calls it at most once a minute per device. */
    suspend fun touch(deviceId: String, lastSeen: Long)
}
// MIKO <--
