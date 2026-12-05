// MIKO --> Link: POST /pair — success, wrong codes, lockout growth, expiry, single use, closed.
package tachiyomi.link

import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldStartWith
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test
import tachiyomi.link.api.LinkScope
import tachiyomi.link.internal.LinkTokens

class LinkPairingTest {

    private suspend fun HttpClient.pair(code: String, name: String = "Firefox on Linux"): HttpResponse =
        post("/api/v1/pair") {
            sameOrigin()
            jsonBody("""{"code":"$code","deviceName":"$name"}""")
        }

    private fun wrongCodeFor(code: String) = if (code == "000000") "111111" else "000000"

    @Test
    fun `the right code pairs, sets the session cookie and stores only the token hash`() = linkTest { h ->
        val code = h.runtime.pairing.open().code
        val response = client.pair(code)

        response.status shouldBe HttpStatusCode.OK
        val body = response.json()
        body["deviceName"]!!.jsonPrimitive.content shouldBe "Firefox on Linux"
        body["scope"]!!.jsonPrimitive.content shouldBe "full"
        body["phone"]!!.toString() shouldContain "Pixel Test"

        val cookie = response.headers[HttpHeaders.SetCookie]!!
        cookie shouldStartWith "miko_link="
        cookie shouldContain "HttpOnly"
        cookie shouldContain "SameSite=Strict"
        cookie shouldContain "Path=/"
        (cookie.contains("Max-Age", ignoreCase = true)) shouldBe false
        val token = cookie.removePrefix("miko_link=").substringBefore(';')

        val stored = h.store.state.value.single()
        stored.tokenHash shouldBe LinkTokens.hash(token)
        (stored.tokenHash == token) shouldBe false
        stored.scope shouldBe LinkScope.FULL

        val session = client.get("/api/v1/session") { session(token) }
        session.status shouldBe HttpStatusCode.OK
        session.json()["deviceId"]!!.jsonPrimitive.content shouldBe stored.id
    }

    @Test
    fun `a code works once, then pairing is closed`() = linkTest { h ->
        val code = h.runtime.pairing.open().code
        client.pair(code).status shouldBe HttpStatusCode.OK
        h.runtime.pairing.code.value shouldBe null

        val again = client.pair(code)
        again.status shouldBe HttpStatusCode.Locked
        again.json()["error"]!!.jsonPrimitive.content shouldBe "pairing_closed"
    }

    @Test
    fun `pairing is closed when no code is on screen`() = linkTest { h ->
        val response = client.pair("123456")
        response.status shouldBe HttpStatusCode.Locked
        response.json()["error"]!!.jsonPrimitive.content shouldBe "pairing_closed"

        h.runtime.pairing.open()
        h.runtime.pairing.close()
        client.pair("123456").json()["error"]!!.jsonPrimitive.content shouldBe "pairing_closed"
    }

    @Test
    fun `a wrong code answers invalid_code with the attempts left`() = linkTest { h ->
        val code = h.runtime.pairing.open().code
        val response = client.pair(wrongCodeFor(code))
        response.status shouldBe HttpStatusCode.Unauthorized
        val body = response.json()
        body["error"]!!.jsonPrimitive.content shouldBe "invalid_code"
        body["attemptsLeft"]!!.jsonPrimitive.int shouldBe 4
        h.store.state.value.isEmpty() shouldBe true
    }

    @Test
    fun `the last attempt answers 429, then 423 until the lockout ends, and lockouts double`() =
        linkTest(clock = FakeClock()) { h ->
            val code = h.runtime.pairing.open().code
            val wrong = wrongCodeFor(code)
            repeat(4) { client.pair(wrong).status shouldBe HttpStatusCode.Unauthorized }

            val fifth = client.pair(wrong)
            fifth.status shouldBe HttpStatusCode.TooManyRequests
            val fifthBody = fifth.json()
            fifthBody["error"]!!.jsonPrimitive.content shouldBe "too_many_attempts"
            fifthBody["retryAfterSeconds"]!!.jsonPrimitive.int shouldBe 60

            // Even the right code is refused during the lockout.
            val locked = client.pair(code)
            locked.status shouldBe HttpStatusCode.Locked
            val lockedBody = locked.json()
            lockedBody["error"]!!.jsonPrimitive.content shouldBe "pairing_locked"
            lockedBody["retryAfterSeconds"]!!.jsonPrimitive.int shouldBe 60

            h.clock.advanceSeconds(30)
            client.pair(code).json()["retryAfterSeconds"]!!.jsonPrimitive.int shouldBe 30

            h.clock.advanceSeconds(31)
            // The code is still valid (120 s); the second lockout doubles.
            repeat(4) { client.pair(wrong).status shouldBe HttpStatusCode.Unauthorized }
            val second = client.pair(wrong)
            second.status shouldBe HttpStatusCode.TooManyRequests
            second.json()["retryAfterSeconds"]!!.jsonPrimitive.int shouldBe 120
        }

    @Test
    fun `an expired code is invalid_code and does not cost an attempt`() = linkTest { h ->
        val code = h.runtime.pairing.open().code
        h.clock.advanceSeconds(121)
        val response = client.pair(code)
        response.status shouldBe HttpStatusCode.Unauthorized
        val body = response.json()
        body["error"]!!.jsonPrimitive.content shouldBe "invalid_code"
        body["attemptsLeft"]!!.jsonPrimitive.int shouldBe 5
        h.store.state.value.isEmpty() shouldBe true
    }

    @Test
    fun `a malformed code or body is bad_request`() = linkTest { h ->
        h.runtime.pairing.open()
        client.pair("12ab").status shouldBe HttpStatusCode.BadRequest
        val broken = client.post("/api/v1/pair") {
            sameOrigin()
            jsonBody("""{"code":""")
        }
        broken.status shouldBe HttpStatusCode.BadRequest
        broken.json()["error"]!!.jsonPrimitive.content shouldBe "bad_request"
    }

    @Test
    fun `pairing without a same-origin Origin is bad_origin`() = linkTest { h ->
        val code = h.runtime.pairing.open().code
        val response = client.post("/api/v1/pair") { jsonBody("""{"code":"$code","deviceName":"x"}""") }
        response.status shouldBe HttpStatusCode.Forbidden
        response.json()["error"]!!.jsonPrimitive.content shouldBe "bad_origin"
        // The code survives a refused request.
        h.runtime.pairing.code.value?.code shouldBe code
    }

    @Test
    fun `new devices get the configured default scope and a trimmed name`() =
        linkTest(config = testConfig().copy(defaultScope = LinkScope.READ_ONLY)) { h ->
            val code = h.runtime.pairing.open().code
            val longName = "x".repeat(100)
            client.pair(code, longName).status shouldBe HttpStatusCode.OK
            val stored = h.store.state.value.single()
            stored.scope shouldBe LinkScope.READ_ONLY
            stored.name.length shouldBe 64
        }
}
// MIKO <--
