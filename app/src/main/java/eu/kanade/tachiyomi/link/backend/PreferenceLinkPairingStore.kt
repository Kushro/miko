// MIKO --> Link: paired browsers, as JSON in a backup-excluded preference.
package eu.kanade.tachiyomi.link.backend

import eu.kanade.domain.link.LinkPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.link.LinkPairedDevice
import tachiyomi.link.LinkPairingStore
import tachiyomi.link.api.LinkScope

/**
 * [LinkPairingStore] on top of `LinkPreferences.pairedDevices()` (an app-state key: never backed up,
 * so a restored backup never brings a browser's token hash back). Writes are serialised so two
 * concurrent pairings cannot lose each other. A corrupt value reads as "no devices".
 */
class PreferenceLinkPairingStore(
    private val linkPreferences: LinkPreferences,
) : LinkPairingStore {

    private val mutex = Mutex()
    private val preference get() = linkPreferences.pairedDevices()

    override val devices: Flow<List<LinkPairedDevice>> = preference.changes()
        .map(::decode)
        .distinctUntilChanged()

    override suspend fun findByTokenHash(tokenHash: String): LinkPairedDevice? =
        read().firstOrNull { it.tokenHash == tokenHash }

    override suspend fun add(device: LinkPairedDevice) = update { list ->
        list.filterNot { it.id == device.id || it.tokenHash == device.tokenHash } + device
    }

    override suspend fun revoke(deviceId: String) = update { list -> list.filterNot { it.id == deviceId } }

    override suspend fun setScope(deviceId: String, scope: LinkScope) = update { list ->
        list.map { if (it.id == deviceId) it.copy(scope = scope) else it }
    }

    override suspend fun touch(deviceId: String, lastSeen: Long) = update { list ->
        list.map { if (it.id == deviceId && lastSeen > it.lastSeen) it.copy(lastSeen = lastSeen) else it }
    }

    private fun read(): List<LinkPairedDevice> = decode(preference.get())

    private suspend fun update(transform: (List<LinkPairedDevice>) -> List<LinkPairedDevice>) {
        mutex.withLock {
            val before = read()
            val after = transform(before)
            if (after != before) preference.set(encode(after))
        }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun encode(devices: List<LinkPairedDevice>): String = json.encodeToString(devices)

        fun decode(value: String): List<LinkPairedDevice> = try {
            if (value.isBlank()) emptyList() else json.decodeFromString<List<LinkPairedDevice>>(value)
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Link: unreadable paired devices; treating as none" }
            emptyList()
        }
    }
}
// MIKO <--
