// MIKO --> Link: the pairing state machine without HTTP, plus token hashing.
package tachiyomi.link.internal

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.link.LinkApiException
import tachiyomi.link.LinkServerConfig
import tachiyomi.link.api.LinkErrorCode

class PairingGateTest {

    private var now = 0L
    private val gate = PairingGate(LinkServerConfig(maxAttempts = 2, lockoutSeconds = 10), { now }) { "424242" }

    private fun failure(code: String): LinkApiException = shouldThrow { gate.consume(code) }

    @Test
    fun `lockouts double within a run and reset with a new run`() {
        gate.open()
        failure("000000").body.error shouldBe LinkErrorCode.INVALID_CODE
        failure("000000").body.retryAfterSeconds shouldBe 10
        now += 10_000
        failure("000000")
        failure("000000").body.retryAfterSeconds shouldBe 20
        now += 20_000
        failure("000000")
        failure("000000").body.retryAfterSeconds shouldBe 40

        gate.resetRun()
        gate.open()
        failure("000000")
        failure("000000").body.retryAfterSeconds shouldBe 10
    }

    @Test
    fun `lockedUntilFlow exposes the lockout end and clears once it has passed`() {
        gate.open()
        gate.lockedUntilFlow.value shouldBe null
        failure("000000")
        gate.lockedUntilFlow.value shouldBe null
        failure("000000").body.error shouldBe LinkErrorCode.TOO_MANY_ATTEMPTS
        gate.lockedUntilFlow.value shouldBe 10_000L

        now += 5_000
        failure("424242").body.error shouldBe LinkErrorCode.PAIRING_LOCKED
        gate.lockedUntilFlow.value shouldBe 10_000L

        now += 5_000
        gate.consume("424242")
        gate.lockedUntilFlow.value shouldBe null

        gate.open()
        failure("000000")
        failure("000000")
        gate.lockedUntilFlow.value shouldBe now + 20_000L
        now += 20_000
        gate.open()
        gate.lockedUntilFlow.value shouldBe null

        failure("000000")
        failure("000000")
        gate.resetRun()
        gate.lockedUntilFlow.value shouldBe null
    }

    @Test
    fun `a success resets the attempt counter and consumes the code`() {
        gate.open()
        failure("000000").body.attemptsLeft shouldBe 1
        gate.consume("424242")
        gate.code.value shouldBe null
        gate.open()
        failure("000000").body.attemptsLeft shouldBe 1
    }

    @Test
    fun `tokens are 256-bit base64url and hash to lower-case sha256 hex`() {
        val token = LinkTokens.newToken()
        token.length shouldBe 43
        LinkTokens.isWellFormed(token) shouldBe true
        LinkTokens.hash("abc") shouldBe "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    }
}
// MIKO <--
