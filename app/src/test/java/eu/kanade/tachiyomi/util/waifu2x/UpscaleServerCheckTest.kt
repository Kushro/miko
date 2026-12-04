package eu.kanade.tachiyomi.util.waifu2x

import eu.kanade.tachiyomi.util.waifu2x.progress.FailCause
import eu.kanade.tachiyomi.util.waifu2x.progress.ServerState
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R2.6: server fields are validated before saving and every test result is classified. */
class UpscaleServerCheckTest {

    @Test
    fun `valid addresses pass`() {
        ServerAddress.check("192.168.1.20", "8282").isValid shouldBe true
        ServerAddress.check("upscaler.local", "8282").isValid shouldBe true
        ServerAddress.check("my-pc", "1").isValid shouldBe true
        ServerAddress.check("[fe80::1]", "65535").isValid shouldBe true
        ServerAddress.check(" 192.168.1.20 ", " 8282 ").port shouldBe 8282
    }

    @Test
    fun `an empty address says so, it is not reported as unreachable`() {
        val check = ServerAddress.check("", "8282")
        check.isValid shouldBe false
        check.hostProblem shouldBe HostProblem.EMPTY
        check.portProblem shouldBe null
    }

    @Test
    fun `addresses with spaces or invalid shapes are rejected`() {
        ServerAddress.hostProblem("192.168 .1.20") shouldBe HostProblem.SPACES
        ServerAddress.hostProblem("192.168.1.300") shouldBe HostProblem.INVALID
        ServerAddress.hostProblem("192.168.1") shouldBe HostProblem.INVALID
        ServerAddress.hostProblem("-pc") shouldBe HostProblem.INVALID
        ServerAddress.hostProblem("fe80::1") shouldBe HostProblem.INVALID
        ServerAddress.hostProblem("[fe80::1") shouldBe HostProblem.INVALID
        ServerAddress.hostProblem("http://pc") shouldBe HostProblem.INVALID
    }

    @Test
    fun `ports outside 1-65535 or empty are rejected`() {
        ServerAddress.portProblem("") shouldBe PortProblem.EMPTY
        ServerAddress.portProblem("0") shouldBe PortProblem.OUT_OF_RANGE
        ServerAddress.portProblem("65536") shouldBe PortProblem.OUT_OF_RANGE
        ServerAddress.portProblem("99999999999") shouldBe PortProblem.OUT_OF_RANGE
        ServerAddress.portProblem("8283") shouldBe null
        ServerAddress.check("192.168.1.20", "70000").port shouldBe null
    }

    @Test
    fun `a pasted URL is split into address and port`() {
        ServerAddress.splitHostInput("http://192.168.1.20:8282/") shouldBe HostInput("192.168.1.20", "8282", true)
        ServerAddress.splitHostInput("https://pc.local/status?x=1") shouldBe HostInput("pc.local", null, true)
        ServerAddress.splitHostInput("192.168.1.20:8283") shouldBe HostInput("192.168.1.20", "8283", true)
        ServerAddress.splitHostInput("[::1]:8282") shouldBe HostInput("[::1]", "8282", true)
        ServerAddress.splitHostInput("192.168.1.20") shouldBe HostInput("192.168.1.20", null, false)
        // An unbracketed IPv6 address is left alone (the validator then explains the brackets).
        ServerAddress.splitHostInput("fe80::1") shouldBe HostInput("fe80::1", null, false)
    }

    @Test
    fun `an upscaler status answer connects with its model and latency`() {
        val status = mapOf("model_display_name" to "Real-ESRGAN Anime", "model" to "realesrgan-anime", "scale" to 2)
        ServerTestRules.classify(200, status, 935) shouldBe ServerTestResult.Connected("Real-ESRGAN Anime", 935)
        ServerTestRules.classify(200, mapOf("model" to "realesrgan-anime"), 10) shouldBe
            ServerTestResult.Connected("realesrgan-anime", 10)
        ServerTestRules.classify(200, mapOf("uptime_seconds" to 5), 10) shouldBe ServerTestResult.Connected(null, 10)
    }

    @Test
    fun `an upscaler that is not ready is told apart`() {
        ServerTestRules.classify(200, mapOf("upscaler_ready" to false), 20) shouldBe ServerTestResult.NotReady(20)
        ServerTestRules.classify(200, mapOf("binaries_ready" to false, "model" to "x"), 20) shouldBe
            ServerTestResult.NotReady(20)
    }

    @Test
    fun `another service on the port is not an upscaler`() {
        ServerTestRules.classify(200, null, 5) shouldBe ServerTestResult.Failed(FailCause.WRONG_SERVICE, 200)
        ServerTestRules.classify(200, mapOf("status" to "ok"), 5) shouldBe
            ServerTestResult.Failed(FailCause.WRONG_SERVICE, 200)
        ServerTestRules.classify(404, null, 5) shouldBe ServerTestResult.Failed(FailCause.WRONG_SERVICE, 404)
    }

    @Test
    fun `server errors keep their code`() {
        ServerTestRules.classify(500, null, 5) shouldBe ServerTestResult.Failed(FailCause.SERVER_ERROR, 500)
    }

    @Test
    fun `the usual port is suggested only when nobody answers on another one`() {
        val refused = ServerTestResult.Failed(FailCause.CONNECTION_REFUSED)
        ServerTestRules.suggestsDefaultPort(refused, 8283) shouldBe true
        ServerTestRules.suggestsDefaultPort(refused, 8282) shouldBe false
        ServerTestRules.suggestsDefaultPort(ServerTestResult.Failed(FailCause.TIMEOUT), 8283) shouldBe false
    }

    @Test
    fun `the result reaches the progress store as a server state`() {
        ServerTestRules.toServerState(ServerTestResult.Connected(null, 1), "h:1") shouldBe ServerState.Ok
        ServerTestRules.toServerState(ServerTestResult.Failed(FailCause.CONNECTION_REFUSED), "h:1") shouldBe
            ServerState.Offline("h:1", FailCause.CONNECTION_REFUSED)
        ServerTestRules.toServerState(ServerTestResult.Failed(FailCause.NOT_CONFIGURED), "h:1") shouldBe
            ServerState.NotConfigured
        ServerTestRules.toServerState(ServerTestResult.Failed(FailCause.WRONG_SERVICE), "h:1") shouldBe null
    }

    @Test
    fun `the two sending questions map onto the four stored strategies`() {
        for (strategy in 0..3) {
            RemoteStrategyChoice.strategy(
                sendLink = RemoteStrategyChoice.sendsLink(strategy),
                batch = RemoteStrategyChoice.batched(strategy),
            ) shouldBe strategy
        }
        RemoteStrategyChoice.strategy(sendLink = true, batch = false) shouldBe RemoteUpscaleStrategy.URL
        RemoteStrategyChoice.strategy(sendLink = false, batch = true) shouldBe RemoteUpscaleStrategy.BATCH_IMAGE
    }
}
