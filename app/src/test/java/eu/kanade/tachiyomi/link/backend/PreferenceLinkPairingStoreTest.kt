// MIKO --> Link: paired devices persisted as JSON, and the asset path guard.
package eu.kanade.tachiyomi.link.backend

import eu.kanade.domain.link.LinkPreferences
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.link.LinkPairedDevice
import tachiyomi.link.api.LinkScope

class PreferenceLinkPairingStoreTest {

    private val preference = FakePreference("link_paired_devices", "[]")
    private val store = PreferenceLinkPairingStore(
        mockk<LinkPreferences> { every { pairedDevices() } returns preference },
    )

    private fun device(id: String, hash: String = "hash-$id") = LinkPairedDevice(
        id = id,
        name = "Chrome on Linux",
        tokenHash = hash,
        scope = LinkScope.FULL,
        pairedAt = 1,
        lastSeen = 1,
    )

    @Test
    fun `add, find, scope, touch and revoke round-trip through the preference`() = runTest {
        store.add(device("a"))
        store.add(device("b"))

        store.findByTokenHash("hash-a")?.id shouldBe "a"
        store.findByTokenHash("nope") shouldBe null

        store.setScope("a", LinkScope.READ_ONLY)
        store.touch("a", 50)
        store.touch("a", 10)
        store.findByTokenHash("hash-a")?.scope shouldBe LinkScope.READ_ONLY
        store.findByTokenHash("hash-a")?.lastSeen shouldBe 50

        store.revoke("a")
        store.devices.first().map { it.id } shouldBe listOf("b")
        PreferenceLinkPairingStore.decode(preference.get()).map { it.id } shouldBe listOf("b")
    }

    @Test
    fun `re-adding a device or a token hash replaces the old entry`() = runTest {
        store.add(device("a", hash = "x"))
        store.add(device("b", hash = "x"))

        store.devices.first().map { it.id } shouldBe listOf("b")
    }

    @Test
    fun `a corrupt value reads as no devices`() {
        PreferenceLinkPairingStore.decode("{not json") shouldBe emptyList()
        PreferenceLinkPairingStore.decode("") shouldBe emptyList()
    }

    @Test
    fun `asset paths cannot leave the link folder`() {
        AndroidLinkAssetSource.sanitizeAssetPath("index.html") shouldBe "index.html"
        AndroidLinkAssetSource.sanitizeAssetPath("/assets/app.js") shouldBe "assets/app.js"
        AndroidLinkAssetSource.sanitizeAssetPath("../secret") shouldBe null
        AndroidLinkAssetSource.sanitizeAssetPath("assets/../../x") shouldBe null
        AndroidLinkAssetSource.sanitizeAssetPath("a//b") shouldBe null
        AndroidLinkAssetSource.sanitizeAssetPath("a\\b") shouldBe null
        AndroidLinkAssetSource.sanitizeAssetPath("") shouldBe null
    }
}
// MIKO <--
