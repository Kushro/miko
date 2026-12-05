// MIKO --> Link: LinkServer on a real CIO socket — start/stop idempotence, port conflicts, pairing API.
package tachiyomi.link

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.link.api.StopReason
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URI

class LinkServerLifecycleTest {

    private fun newServer(port: Int) = LinkServer(
        backend = FakeBackend(),
        pairingStore = InMemoryPairingStore(),
        config = LinkServerConfig(port = port, bindAddress = "127.0.0.1"),
        assets = MapAssets(mapOf("index.html" to "<title>Miko Link</title>")),
    )

    private fun freePort(): Int = ServerSocket(0).use { it.localPort }

    @Test
    fun `start and stop are idempotent and the server answers in between`() = runBlocking<Unit> {
        val port = freePort()
        val server = newServer(port)
        server.state.value shouldBe LinkServerState.Stopped

        server.start()
        server.state.value shouldBe LinkServerState.Running("127.0.0.1", port)
        server.start()
        server.state.value shouldBe LinkServerState.Running("127.0.0.1", port)

        val connection = URI("http://127.0.0.1:$port/").toURL().openConnection() as HttpURLConnection
        connection.responseCode shouldBe 200
        connection.inputStream.bufferedReader().readText() shouldContain "Miko Link"

        server.stop(StopReason.USER)
        server.state.value shouldBe LinkServerState.Stopped
        server.stop(StopReason.USER)
        server.state.value shouldBe LinkServerState.Stopped

        // The port is released: it can be bound again.
        ServerSocket(port, 50, InetAddress.getByName("0.0.0.0")).use { it.localPort shouldBe port }

        // And the server can start again after a stop.
        server.start()
        server.state.value.shouldBeInstanceOf<LinkServerState.Running>()
        server.stop()
    }

    @Test
    fun `a taken port is an Error with portInUse`() = runBlocking<Unit> {
        ServerSocket(0, 50, InetAddress.getByName("0.0.0.0")).use { taken ->
            val server = newServer(taken.localPort)
            server.start()
            val state = server.state.value
            state.shouldBeInstanceOf<LinkServerState.Error>()
            state.portInUse shouldBe true
            state.message shouldContain taken.localPort.toString()
            server.stop()
            server.state.value shouldBe LinkServerState.Stopped
        }
    }

    @Test
    fun `openPairing issues a six-digit code that closePairing and stop invalidate`() = runBlocking<Unit> {
        val server = newServer(freePort())
        val code = server.openPairing()
        code.code.length shouldBe 6
        code.code.all { it.isDigit() } shouldBe true
        server.pairingCode.value shouldBe code

        val next = server.openPairing()
        server.pairingCode.value shouldBe next
        server.closePairing()
        server.pairingCode.value shouldBe null

        server.start()
        server.openPairing()
        server.pairingCode.value shouldNotBe null
        server.stop()
        server.pairingCode.value shouldBe null
    }
}
// MIKO <--
