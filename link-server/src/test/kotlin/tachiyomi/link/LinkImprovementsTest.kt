// MIKO --> Link improvements: presets, perSourceLimit, elapsedMs, timeouts, early streaming, ETags.
package tachiyomi.link

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.longs.shouldBeGreaterThanOrEqual
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldStartWith
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test
import tachiyomi.link.api.AddMangaResponse
import tachiyomi.link.api.LinkEvent
import tachiyomi.link.api.LinkScope
import tachiyomi.link.api.SearchMangaDto
import tachiyomi.link.api.SearchStatus
import tachiyomi.link.api.SourceSearchResultDto
import tachiyomi.link.internal.LinkJson
import tachiyomi.link.internal.LinkTokens
import tachiyomi.link.internal.etagMatches
import tachiyomi.link.internal.weakEtag
import java.net.ServerSocket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

class LinkImprovementsTest {

    private fun parseLines(text: String): List<SourceSearchResultDto> =
        text.lines()
            .filter { it.isNotBlank() }
            .map { LinkJson.decodeFromString(SourceSearchResultDto.serializer(), it) }

    private fun hits(sourceId: String, count: Int) = (1..count).map {
        SearchMangaDto(mangaId = it.toLong(), sourceId = sourceId, title = "Hit $it", coverUrl = "", inLibrary = false)
    }

    // ---- Presets ----------------------------------------------------------------------------

    @Test
    fun `presets are created, renamed and deleted, and listed by GET sources`() = linkTest { h ->
        val token = h.pairDevice()
        val created = client.post("/api/v1/presets") {
            session(token)
            sameOrigin()
            jsonBody("""{"name":"  Daily  ","sourceIds":["1","2","2"," "]}""")
        }
        created.status shouldBe HttpStatusCode.Created
        val body = created.json()
        body["name"]!!.jsonPrimitive.content shouldBe "Daily"
        body["sourceIds"].toString() shouldBe """["1","2"]"""
        body["active"]!!.jsonPrimitive.content shouldBe "false"

        val sources = client.get("/api/v1/sources") { session(token) }.json()
        sources["presets"]!!.jsonArray.single().jsonObject["name"]!!.jsonPrimitive.content shouldBe "Daily"

        val renamed = client.put("/api/v1/presets/Daily") {
            session(token)
            sameOrigin()
            jsonBody("""{"name":"Weekly","sourceIds":["3"]}""")
        }
        renamed.status shouldBe HttpStatusCode.OK
        renamed.json()["name"]!!.jsonPrimitive.content shouldBe "Weekly"

        // Names with spaces and non-ASCII travel URL-encoded in the path.
        client.post("/api/v1/presets") {
            session(token)
            sameOrigin()
            jsonBody("""{"name":"Manga en español","sourceIds":["1"]}""")
        }.status shouldBe HttpStatusCode.Created
        client.delete("/api/v1/presets/Manga%20en%20espa%C3%B1ol") {
            session(token)
            sameOrigin()
        }.status shouldBe HttpStatusCode.NoContent

        val deleted = client.delete("/api/v1/presets/Weekly") {
            session(token)
            sameOrigin()
        }
        deleted.status shouldBe HttpStatusCode.NoContent
        deleted.bodyAsText() shouldBe ""
        h.backend.presets.isEmpty() shouldBe true
    }

    @Test
    fun `preset errors - blank name, empty list, taken name, unknown preset`() = linkTest { h ->
        val token = h.pairDevice()
        suspend fun create(json: String) = client.post("/api/v1/presets") {
            session(token)
            sameOrigin()
            jsonBody(json)
        }
        create("""{"name":"   ","sourceIds":["1"]}""").status shouldBe HttpStatusCode.BadRequest
        create("""{"name":"A","sourceIds":[]}""").status shouldBe HttpStatusCode.BadRequest
        create("""{"name":"A","sourceIds":[" "]}""").status shouldBe HttpStatusCode.BadRequest
        create("""{"name":"${"x".repeat(65)}","sourceIds":["1"]}""").status shouldBe HttpStatusCode.BadRequest
        create("""{"name":"A"}""").status shouldBe HttpStatusCode.BadRequest

        create("""{"name":"A","sourceIds":["1"]}""").status shouldBe HttpStatusCode.Created
        create("""{"name":"B","sourceIds":["1"]}""").status shouldBe HttpStatusCode.Created
        val taken = create("""{"name":"A","sourceIds":["2"]}""")
        taken.status shouldBe HttpStatusCode.Conflict
        taken.json()["error"]!!.jsonPrimitive.content shouldBe "preset_exists"

        val renameToTaken = client.put("/api/v1/presets/B") {
            session(token)
            sameOrigin()
            jsonBody("""{"name":"A","sourceIds":["2"]}""")
        }
        renameToTaken.status shouldBe HttpStatusCode.Conflict
        renameToTaken.json()["error"]!!.jsonPrimitive.content shouldBe "preset_exists"

        val missing = client.put("/api/v1/presets/Nope") {
            session(token)
            sameOrigin()
            jsonBody("""{"name":"Nope","sourceIds":["2"]}""")
        }
        missing.status shouldBe HttpStatusCode.NotFound
        missing.json()["error"]!!.jsonPrimitive.content shouldBe "not_found"
        client.delete("/api/v1/presets/Nope") {
            session(token)
            sameOrigin()
        }.status shouldBe HttpStatusCode.NotFound
    }

    @Test
    fun `preset writes are Full only and need a same-origin Origin`() = linkTest { h ->
        val reader = h.pairDevice(LinkScope.READ_ONLY, id = "reader")
        val full = h.pairDevice(LinkScope.FULL, id = "full")
        val readOnly = listOf(
            client.post("/api/v1/presets") {
                session(reader)
                sameOrigin()
                jsonBody("""{"name":"A","sourceIds":["1"]}""")
            },
            client.put("/api/v1/presets/A") {
                session(reader)
                sameOrigin()
                jsonBody("""{"name":"A","sourceIds":["1"]}""")
            },
            client.delete("/api/v1/presets/A") {
                session(reader)
                sameOrigin()
            },
        )
        readOnly.forEach {
            it.status shouldBe HttpStatusCode.Forbidden
            it.json()["error"]!!.jsonPrimitive.content shouldBe "read_only"
        }
        client.delete("/api/v1/presets/A") { session(full) }.status shouldBe HttpStatusCode.Forbidden
        h.backend.calls.isEmpty() shouldBe true
    }

    @Test
    fun `sources changed reaches the browser`() = linkTest { h ->
        val token = h.pairDevice()
        val ws = createClient {
            install(WebSockets)
            defaultRequest { header(HttpHeaders.Host, TEST_HOST) }
        }
        ws.webSocket("/api/v1/ws", request = {
            session(token)
            sameOrigin()
        }) {
            withTimeout(5_000) {
                while ("device-FULL" !in h.runtime.connectedDevices.value) delay(10)
            }
            h.backend.eventFlow.emit(LinkEvent.SourcesChanged)
            val frame = withTimeout(5_000) { incoming.receive() } as Frame.Text
            LinkJson.parseToJsonElement(frame.readText()).jsonObject["type"]!!.jsonPrimitive.content shouldBe
                "sources.changed"
        }
    }

    // ---- Search -----------------------------------------------------------------------------

    @Test
    fun `perSourceLimit caps the hits per source and reaches the backend`() = linkTest { h ->
        val token = h.pairDevice()
        h.backend.searchHandler = { _, id ->
            flow { emit(FakeBackend.okResult(id).copy(manga = hits(id, 30), hasNextPage = false)) }
        }
        val defaults = parseLines(client.get("/api/v1/search?q=a&sources=1") { session(token) }.bodyAsText())
        defaults.single().manga.size shouldBe 20
        defaults.single().hasNextPage shouldBe true

        val five = parseLines(
            client.get("/api/v1/search?q=a&sources=1,2&perSourceLimit=5") { session(token) }.bodyAsText(),
        )
        five.map { it.manga.size } shouldBe listOf(5, 5)
        h.backend.searchLimits shouldContainExactly listOf(20, 5, 5)

        val fifty = parseLines(
            client.get("/api/v1/search?q=a&sources=1&perSourceLimit=50") { session(token) }.bodyAsText(),
        )
        fifty.single().manga.size shouldBe 30
        fifty.single().hasNextPage shouldBe false

        listOf("0", "51", "x", "-1").forEach { bad ->
            client.get("/api/v1/search?q=a&perSourceLimit=$bad") { session(token) }.status shouldBe
                HttpStatusCode.BadRequest
        }
    }

    @Test
    fun `every line carries elapsedMs, failures included`() = linkTest { h ->
        val token = h.pairDevice()
        h.backend.searchHandler = { _, id ->
            flow {
                delay(if (id == "1") 150L else 0L)
                if (id == "2") error("boom")
                emit(FakeBackend.okResult(id))
            }
        }
        val byId = parseLines(client.get("/api/v1/search?q=a&sources=1,2") { session(token) }.bodyAsText())
            .associateBy { it.sourceId }
        byId.getValue("1").elapsedMs!! shouldBeGreaterThanOrEqual 150L
        byId.getValue("2").elapsedMs shouldNotBe null
        byId.getValue("2").status shouldBe SearchStatus.ERROR
    }

    @Test
    fun `a source slower than the timeout becomes a timeout line without holding the stream`() =
        linkTest(config = testConfig().copy(sourceTimeoutSeconds = 1)) { h ->
            val token = h.pairDevice()
            h.backend.searchHandler = { _, id ->
                flow {
                    if (id == "slow") delay(60_000)
                    emit(FakeBackend.okResult(id))
                }
            }
            val started = System.currentTimeMillis()
            val lines = parseLines(client.get("/api/v1/search?q=a&sources=fast,slow") { session(token) }.bodyAsText())
            (System.currentTimeMillis() - started) shouldBeLessThan 10_000L
            val slow = lines.single { it.sourceId == "slow" }
            slow.status shouldBe SearchStatus.ERROR
            slow.error shouldBe "timeout"
            slow.elapsedMs!! shouldBeGreaterThanOrEqual 1_000L
            lines.single { it.sourceId == "fast" }.status shouldBe SearchStatus.OK
        }

    @Test
    fun `on a real socket the stream starts at once and each line arrives as its source finishes`() =
        runBlocking<Unit> {
            // The in-memory test engine buffers whole bodies, so this runs on CIO.
            val backend = FakeBackend()
            backend.searchHandler = { _, id ->
                flow {
                    delay(if (id == "fast") 0L else 3_000L)
                    emit(FakeBackend.okResult(id))
                }
            }
            val store = InMemoryPairingStore()
            val port = ServerSocket(0).use { it.localPort }
            val server = LinkServer(
                backend = backend,
                pairingStore = store,
                config = LinkServerConfig(port = port, bindAddress = "127.0.0.1"),
                assets = MapAssets(emptyMap()),
            )
            val token = LinkTokens.newToken()
            store.add(LinkPairedDevice("d", "Test", LinkTokens.hash(token), LinkScope.FULL, 0, 0))
            server.start()
            try {
                val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/api/v1/search?q=a&sources=fast,slow"))
                    .header("Cookie", "miko_link=$token")
                    .build()
                val started = System.currentTimeMillis()
                val response = withContext(Dispatchers.IO) {
                    HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofLines())
                }
                val headersAt = System.currentTimeMillis() - started
                response.statusCode() shouldBe 200
                headersAt shouldBeLessThan 1_500L
                val arrivals = withContext(Dispatchers.IO) {
                    response.body().iterator().asSequence()
                        .filter { it.isNotBlank() }
                        .map {
                            LinkJson.decodeFromString(SourceSearchResultDto.serializer(), it).sourceId to
                                System.currentTimeMillis() - started
                        }
                        .toList()
                }
                arrivals.map { it.first } shouldBe listOf("fast", "slow")
                arrivals[0].second shouldBeLessThan 1_500L
                arrivals[1].second shouldBeGreaterThanOrEqual 2_900L
            } finally {
                server.stop()
            }
        }

    // ---- Conditional GETs -------------------------------------------------------------------

    @Test
    fun `listed GETs send a weak ETag and answer If-None-Match with 304`() = linkTest { h ->
        val token = h.pairDevice()
        listOf(
            "/api/v1/library",
            "/api/v1/categories",
            "/api/v1/sources",
            "/api/v1/manga/5",
            "/api/v1/manga/5/chapters",
        ).forEach { path ->
            val first = client.get(path) { session(token) }
            first.status shouldBe HttpStatusCode.OK
            val etag = first.headers[HttpHeaders.ETag]!!
            etag shouldStartWith "W/\""
            first.headers[HttpHeaders.CacheControl] shouldBe "private, no-cache"

            val again = client.get(path) {
                session(token)
                header(HttpHeaders.IfNoneMatch, etag)
            }
            again.status shouldBe HttpStatusCode.NotModified
            again.bodyAsText() shouldBe ""
            again.headers[HttpHeaders.ETag] shouldBe etag

            val stale = client.get(path) {
                session(token)
                header(HttpHeaders.IfNoneMatch, "W/\"something-else\"")
            }
            stale.status shouldBe HttpStatusCode.OK
        }

        // A change in the body changes the tag.
        val before = client.get("/api/v1/manga/5") { session(token) }.headers[HttpHeaders.ETag]!!
        h.backend.detailVersion++
        val changed = client.get("/api/v1/manga/5") {
            session(token)
            header(HttpHeaders.IfNoneMatch, before)
        }
        changed.status shouldBe HttpStatusCode.OK
        changed.headers[HttpHeaders.ETag] shouldNotBe before

        // A 304 still needs the cookie.
        client.get("/api/v1/library") { header(HttpHeaders.IfNoneMatch, "*") }.status shouldBe
            HttpStatusCode.Unauthorized
    }

    @Test
    fun `etag matching is weak and accepts lists and the wildcard`() {
        val tag = weakEtag("{\"a\":1}")
        etagMatches(null, tag) shouldBe false
        etagMatches(tag, tag) shouldBe true
        etagMatches(tag.removePrefix("W/"), tag) shouldBe true
        etagMatches("W/\"x\", $tag", tag) shouldBe true
        etagMatches("*", tag) shouldBe true
        etagMatches("W/\"x\"", tag) shouldBe false
        weakEtag("{\"a\":2}") shouldNotBe tag
    }

    // ---- Contract shapes --------------------------------------------------------------------

    @Test
    fun `new fields encode with their defaults`() {
        LinkJson.encodeToString(AddMangaResponse.serializer(), AddMangaResponse(1, listOf(2))) shouldBe
            """{"mangaId":1,"categoryIds":[2],"detailsPending":false}"""
        LinkJson.encodeToString(LinkEvent.serializer(), LinkEvent.SourcesChanged) shouldBe
            """{"type":"sources.changed"}"""
        val line = LinkJson.decodeFromString(
            SourceSearchResultDto.serializer(),
            """{"sourceId":"1","sourceName":"S","page":1,"status":"ok"}""",
        )
        line.elapsedMs shouldBe null
    }
}
// MIKO <--
