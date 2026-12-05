// MIKO --> Link: the event WebSocket — auth, backend events, heartbeat, revocation, scope, stopping.
package tachiyomi.link

import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test
import tachiyomi.link.api.LinkEvent
import tachiyomi.link.api.LinkScope
import tachiyomi.link.api.StopReason
import tachiyomi.link.internal.LinkJson

class LinkWebSocketTest {

    private fun ApplicationTestBuilder.wsClient(): HttpClient = createClient {
        install(WebSockets)
        defaultRequest { header(HttpHeaders.Host, TEST_HOST) }
    }

    private suspend fun DefaultClientWebSocketSession.nextEvent(skipHeartbeats: Boolean = true): JsonObject {
        while (true) {
            val frame = withTimeout(5_000) { incoming.receive() }
            if (frame !is Frame.Text) continue
            val event = LinkJson.parseToJsonElement(frame.readText()).jsonObject
            if (skipHeartbeats && event["type"]!!.jsonPrimitive.content == "heartbeat") continue
            return event
        }
    }

    private suspend fun LinkHarness.awaitConnected(deviceId: String) {
        withTimeout(5_000) {
            while (deviceId !in runtime.connectedDevices.value) delay(10)
        }
    }

    @Test
    fun `the upgrade needs the cookie and a same-origin Origin`() = linkTest { h ->
        val token = h.pairDevice()
        // Plain GETs without the upgrade see the same guard.
        client.get("/api/v1/ws") { header(HttpHeaders.Origin, TEST_ORIGIN) }.status shouldBe
            HttpStatusCode.Unauthorized
        client.get("/api/v1/ws") { session(token) }.status shouldBe HttpStatusCode.Forbidden
        client.get("/api/v1/ws") {
            session(token)
            header(HttpHeaders.Origin, "http://evil.example")
        }.status shouldBe HttpStatusCode.Forbidden
    }

    @Test
    fun `backend events reach the browser and connectedDevices tracks the socket`() = linkTest { h ->
        val token = h.pairDevice()
        wsClient().webSocket("/api/v1/ws", request = {
            session(token)
            sameOrigin()
        }) {
            h.awaitConnected("device-FULL")
            h.backend.eventFlow.emit(LinkEvent.LibraryChanged(listOf(1L, 2L)))
            val event = nextEvent()
            event["type"]!!.jsonPrimitive.content shouldBe "library.changed"
            event["mangaIds"].toString() shouldBe "[1,2]"

            h.backend.eventFlow.emit(LinkEvent.CategoriesChanged)
            nextEvent()["type"]!!.jsonPrimitive.content shouldBe "categories.changed"
        }
        withTimeout(5_000) {
            while (h.runtime.connectedDevices.value.isNotEmpty()) delay(10)
        }
    }

    @Test
    fun `a heartbeat arrives every heartbeatSeconds`() = linkTest(config = testConfig(heartbeatSeconds = 1)) { h ->
        val token = h.pairDevice()
        wsClient().webSocket("/api/v1/ws", request = {
            session(token)
            sameOrigin()
        }) {
            val first = nextEvent(skipHeartbeats = false)
            first["type"]!!.jsonPrimitive.content shouldBe "heartbeat"
            first["serverTime"]!!.jsonPrimitive.content.toLong() shouldBe h.clock.now
            nextEvent(skipHeartbeats = false)["type"]!!.jsonPrimitive.content shouldBe "heartbeat"
        }
    }

    @Test
    fun `scope changes are announced and revocation closes the socket with 4401`() = linkTest { h ->
        val token = h.pairDevice()
        wsClient().webSocket("/api/v1/ws", request = {
            session(token)
            sameOrigin()
        }) {
            h.awaitConnected("device-FULL")
            h.store.setScope("device-FULL", LinkScope.READ_ONLY)
            val scope = nextEvent()
            scope["type"]!!.jsonPrimitive.content shouldBe "scope.changed"
            scope["scope"]!!.jsonPrimitive.content shouldBe "read-only"

            h.store.revoke("device-FULL")
            nextEvent()["type"]!!.jsonPrimitive.content shouldBe "session.revoked"
            val reason = withTimeout(5_000) { closeReason.await() }
            reason?.code shouldBe 4401.toShort()
        }
    }

    @Test
    fun `stopping sends link_stopping and closes with 1001`() = linkTest { h ->
        val token = h.pairDevice()
        wsClient().webSocket("/api/v1/ws", request = {
            session(token)
            sameOrigin()
        }) {
            h.awaitConnected("device-FULL")
            h.runtime.stopping = true
            h.runtime.closeAllSockets(StopReason.IDLE)
            val event = nextEvent()
            event["type"]!!.jsonPrimitive.content shouldBe "link.stopping"
            event["reason"]!!.jsonPrimitive.content shouldBe "idle"
            val reason = withTimeout(5_000) { closeReason.await() }
            reason?.code shouldBe CloseReason.Codes.GOING_AWAY.code
        }
        h.runtime.connectedDevices.value shouldBe emptySet()
    }

    @Test
    fun `frames from the browser count as activity`() = linkTest { h ->
        val token = h.pairDevice()
        wsClient().webSocket("/api/v1/ws", request = {
            session(token)
            sameOrigin()
        }) {
            h.awaitConnected("device-FULL")
            h.clock.advanceSeconds(100)
            send(Frame.Text("ping"))
            withTimeout(5_000) {
                while (h.runtime.lastActivity.value != h.clock.now) delay(10)
            }
        }
    }
}
// MIKO <--
