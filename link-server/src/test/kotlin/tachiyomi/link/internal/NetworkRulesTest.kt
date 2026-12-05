// MIKO --> Link: private-peer, Host and Origin parsing.
package tachiyomi.link.internal

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class NetworkRulesTest {

    @Test
    fun `private, link-local, loopback and ULA peers are accepted`() {
        listOf(
            "10.0.0.5",
            "172.16.4.1",
            "172.31.255.255",
            "192.168.1.20",
            "169.254.10.10",
            "127.0.0.1",
            "/192.168.0.2",
            "::1",
            "fe80::1%wlan0",
            "fd12:3456::1",
            "::ffff:192.168.1.7",
            "localhost",
        ).forEach { NetworkRules.isPrivatePeer(it) shouldBe true }
    }

    @Test
    fun `public peers and names are refused`() {
        listOf(
            "8.8.8.8",
            "172.32.0.1",
            "100.64.0.1",
            "2001:4860:4860::8888",
            "example.com",
            "",
            null,
            "unknown",
        ).forEach { NetworkRules.isPrivatePeer(it) shouldBe false }
    }

    @Test
    fun `Host headers parse with default port and brackets`() {
        NetworkRules.parseHostHeader("192.168.1.20:4567") shouldBe ("192.168.1.20" to 4567)
        NetworkRules.parseHostHeader("LocalHost") shouldBe ("localhost" to 80)
        NetworkRules.parseHostHeader("[fe80::1]:4567") shouldBe ("fe80::1" to 4567)
        NetworkRules.parseHostHeader("fe80::1") shouldBe null
        NetworkRules.parseHostHeader("host:abc") shouldBe null
    }

    @Test
    fun `Origin must be http with the same authority`() {
        val host = NetworkRules.parseHostHeader("192.168.1.20:4567")!!
        NetworkRules.parseOrigin("http://192.168.1.20:4567")!!.let { NetworkRules.sameHost(it, host) } shouldBe true
        NetworkRules.parseOrigin("http://192.168.1.21:4567")!!.let { NetworkRules.sameHost(it, host) } shouldBe false
        NetworkRules.parseOrigin("https://192.168.1.20:4567") shouldBe null
        NetworkRules.parseOrigin("null") shouldBe null
        NetworkRules.parseOrigin("http://user@192.168.1.20:4567") shouldBe null
    }

    @Test
    fun `IPv6 bind addresses are bracketed in the expected Host`() {
        hostAuthority("fe80::1", 4567) shouldBe "[fe80::1]:4567"
        hostAuthority("192.168.1.20", 4567) shouldBe "192.168.1.20:4567"
    }
}
// MIKO <--
