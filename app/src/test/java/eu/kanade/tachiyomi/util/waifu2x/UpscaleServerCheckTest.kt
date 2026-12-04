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
    fun `typing a colon in the address never splits nor clears the port`() {
        // Phone test: "192.168.1.43:" emptied the port field mid-typing.
        ServerAddress.applyHostEdit("192.168.1.43", "192.168.1.43:", "8282", commit = false) shouldBe
            HostFieldUpdate("192.168.1.43:", "8282", false)
        ServerAddress.applyHostEdit("192.168.1.43:", "192.168.1.43:8", "8282", commit = false) shouldBe
            HostFieldUpdate("192.168.1.43:8", "8282", false)
        ServerAddress.applyHostEdit("192.168.1.43:828", "192.168.1.43:8283", "8282", commit = false) shouldBe
            HostFieldUpdate("192.168.1.43:8283", "8282", false)
        // A keyboard or adb that commits "host:" at once is not a complete paste either.
        ServerAddress.applyHostEdit("", "192.168.1.43:", "8282", commit = false) shouldBe
            HostFieldUpdate("192.168.1.43:", "8282", false)
        ServerAddress.applyHostEdit("http:/", "http://", "8282", commit = false) shouldBe
            HostFieldUpdate("http://", "8282", false)
    }

    @Test
    fun `a complete paste is split at once`() {
        ServerAddress.applyHostEdit("", "http://192.168.1.20:8282/", "8283", commit = false) shouldBe
            HostFieldUpdate("192.168.1.20", "8282", true)
        ServerAddress.applyHostEdit("", "192.168.1.20:8283", "8282", commit = false) shouldBe
            HostFieldUpdate("192.168.1.20", "8283", true)
        // Pasted over a selected old address, so the text got shorter.
        ServerAddress.applyHostEdit("upscaler.example.home", "10.0.0.5:9000", "8282", commit = false) shouldBe
            HostFieldUpdate("10.0.0.5", "9000", true)
        // A URL without a port keeps the port the user typed.
        ServerAddress.applyHostEdit("", "https://pc.local/status", "8283", commit = false) shouldBe
            HostFieldUpdate("pc.local", "8283", true)
    }

    @Test
    fun `leaving the field or saving splits what typing left`() {
        ServerAddress.applyHostEdit("192.168.1.43:8283", "192.168.1.43:8283", "8282", commit = true) shouldBe
            HostFieldUpdate("192.168.1.43", "8283", true)
        // A bare trailing colon is dropped and the typed port stays.
        ServerAddress.applyHostEdit("192.168.1.43:", "192.168.1.43:", "8282", commit = true) shouldBe
            HostFieldUpdate("192.168.1.43", "8282", false)
        ServerAddress.applyHostEdit("192.168.1.43", "192.168.1.43", "8282", commit = true) shouldBe
            HostFieldUpdate("192.168.1.43", "8282", false)
        ServerAddress.applyHostEdit("[::1]:", "[::1]:", "8282", commit = true) shouldBe
            HostFieldUpdate("[::1]", "8282", false)
    }

    @Test
    fun `inserted length counts typed keys and pastes`() {
        ServerAddress.insertedLength("192.168.1.4", "192.168.1.43") shouldBe 1
        ServerAddress.insertedLength("192.168.1.43", "192.168.1.4") shouldBe 0
        ServerAddress.insertedLength("", "10.0.0.5:9000") shouldBe 13
        ServerAddress.insertedLength("abc", "aXYZc") shouldBe 3
        ServerAddress.insertedLength("aaa", "aaaa") shouldBe 1
    }

    @Test
    fun `an upscaler status answer connects with its model and latency`() {
        val status = mapOf("model_display_name" to "Real-ESRGAN Anime", "model" to "realesrgan-anime", "scale" to 2)
        // Batch K (mockup 11): the scale follows the name
        ServerTestRules.classify(200, status, 935) shouldBe ServerTestResult.Connected("Real-ESRGAN Anime ×2", 935)
        ServerTestRules.modelName(mapOf("model" to "anime-x4", "scale" to 4)) shouldBe "anime-x4"
        ServerTestRules.modelName(mapOf("model" to "plain", "scale" to 1)) shouldBe "plain"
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
        // A firewall that drops the port gives a timeout instead of a refusal.
        val timeout = ServerTestResult.Failed(FailCause.TIMEOUT)
        ServerTestRules.suggestsDefaultPort(timeout, 8283) shouldBe true
        ServerTestRules.suggestsDefaultPort(timeout, 8282) shouldBe false
        ServerTestRules.suggestsDefaultPort(ServerTestResult.Failed(FailCause.WRONG_SERVICE), 8283) shouldBe false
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
