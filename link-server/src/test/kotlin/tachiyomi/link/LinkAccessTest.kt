// MIKO --> Link: cookie auth, scopes, Host/Origin, error bodies and request limits.
package tachiyomi.link

import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.request
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.jupiter.api.Test
import tachiyomi.link.api.DuplicateDto
import tachiyomi.link.api.DuplicateKind
import tachiyomi.link.api.ErrorResponse
import tachiyomi.link.api.LibraryMangaDto
import tachiyomi.link.api.LinkErrorCode
import tachiyomi.link.api.LinkScope
import tachiyomi.link.api.MangaStatusDto

class LinkAccessTest {

    /** Every endpoint api.md marks **Full**, with a valid body. */
    private val fullRoutes = listOf(
        Triple(HttpMethod.Put, "/api/v1/categories/order", """{"categoryIds":[1,2]}"""),
        Triple(HttpMethod.Post, "/api/v1/manga", """{"mangaId":1}"""),
        Triple(HttpMethod.Post, "/api/v1/manga/migrate", """{"fromMangaId":1,"toMangaId":2}"""),
        Triple(HttpMethod.Put, "/api/v1/library/categories", """{"mangaIds":[1],"categoryIds":[2]}"""),
        Triple(HttpMethod.Post, "/api/v1/library/move", """{"mangaIds":[1],"addCategoryIds":[2]}"""),
        Triple(HttpMethod.Put, "/api/v1/library/categories/restore", """{"entries":[]}"""),
        Triple(HttpMethod.Post, "/api/v1/library/remove", """{"mangaIds":[1]}"""),
        Triple(HttpMethod.Post, "/api/v1/library/restore", """{"entries":[]}"""),
        Triple(HttpMethod.Post, "/api/v1/chapters/read", """{"read":true,"chapterIds":[1]}"""),
        Triple(HttpMethod.Post, "/api/v1/chapters/read/restore", """{"entries":[]}"""),
        Triple(HttpMethod.Post, "/api/v1/downloads", """{"chapterIds":[1]}"""),
        Triple(HttpMethod.Post, "/api/v1/downloads/pause", null),
        Triple(HttpMethod.Post, "/api/v1/downloads/resume", null),
        Triple(HttpMethod.Post, "/api/v1/downloads/cancel", """{"chapterIds":[1]}"""),
    )

    private val readRoutes = listOf(
        "/api/v1/session",
        "/api/v1/settings",
        "/api/v1/library",
        "/api/v1/categories",
        "/api/v1/sources",
        "/api/v1/sources/1/search?q=one&page=2",
        "/api/v1/manga/5?refresh=true",
        "/api/v1/manga/5/chapters",
        "/api/v1/chapters/9/pages",
        "/api/v1/downloads",
    )

    @Test
    fun `every API route needs the cookie`() = linkTest { h ->
        val bogus = "A".repeat(43)
        (readRoutes + "/img/cover/1").forEach { path ->
            val missing = client.get(path)
            missing.status shouldBe HttpStatusCode.Unauthorized
            missing.json()["error"]!!.jsonPrimitive.content shouldBe "not_paired"
            client.get(path) { session(bogus) }.status shouldBe HttpStatusCode.Unauthorized
            client.get(path) { session("not a token") }.status shouldBe HttpStatusCode.Unauthorized
        }
        fullRoutes.forEach { (method, path, body) ->
            val response = client.request(path) {
                this.method = method
                sameOrigin()
                if (body != null) jsonBody(body)
            }
            response.status shouldBe HttpStatusCode.Unauthorized
        }
        h.backend.calls.isEmpty() shouldBe true
    }

    @Test
    fun `a revoked device loses access at once`() = linkTest { h ->
        val token = h.pairDevice()
        client.get("/api/v1/library") { session(token) }.status shouldBe HttpStatusCode.OK
        h.store.revoke("device-FULL")
        client.get("/api/v1/library") { session(token) }.status shouldBe HttpStatusCode.Unauthorized
    }

    @Test
    fun `DELETE session unpairs this browser and clears the cookie`() = linkTest { h ->
        val token = h.pairDevice()
        val response = client.delete("/api/v1/session") {
            session(token)
            sameOrigin()
        }
        response.status shouldBe HttpStatusCode.OK
        response.headers[HttpHeaders.SetCookie]!!.contains("Max-Age=0") shouldBe true
        h.store.state.value.isEmpty() shouldBe true
        client.get("/api/v1/session") { session(token) }.status shouldBe HttpStatusCode.Unauthorized
    }

    @Test
    fun `read-only devices get 403 read_only on every Full route and the backend is not called`() = linkTest { h ->
        val token = h.pairDevice(LinkScope.READ_ONLY)
        fullRoutes.forEach { (method, path, body) ->
            val response = client.request(path) {
                this.method = method
                session(token)
                sameOrigin()
                if (body != null) jsonBody(body)
            }
            response.status shouldBe HttpStatusCode.Forbidden
            response.json()["error"]!!.jsonPrimitive.content shouldBe "read_only"
        }
        h.backend.calls.isEmpty() shouldBe true
    }

    @Test
    fun `read-only devices can read, check duplicates and save progress`() = linkTest { h ->
        val token = h.pairDevice(LinkScope.READ_ONLY, id = "reader")
        readRoutes.forEach { path ->
            client.get(path) { session(token) }.status shouldBe HttpStatusCode.OK
        }
        client.post("/api/v1/manga/check") {
            session(token)
            sameOrigin()
            jsonBody("""{"mangaId":3}""")
        }.status shouldBe HttpStatusCode.OK

        val progress = client.put("/api/v1/chapters/9/progress") {
            session(token)
            sameOrigin()
            jsonBody("""{"page":3,"totalPages":10,"readDurationMs":1500}""")
        }
        progress.status shouldBe HttpStatusCode.OK
        val (chapterId, request, deviceId) = h.backend.progressCalls.single()
        chapterId shouldBe 9L
        request.page shouldBe 3
        request.readDurationMs shouldBe 1500L
        deviceId shouldBe "reader"
        h.backend.calls shouldContain "mangaDetail:5:true"
    }

    @Test
    fun `full devices reach the backend on every Full route`() = linkTest { h ->
        val token = h.pairDevice(LinkScope.FULL)
        fullRoutes.forEach { (method, path, body) ->
            val response = client.request(path) {
                this.method = method
                session(token)
                sameOrigin()
                if (body != null) jsonBody(body)
            }
            val expected = if (path == "/api/v1/manga") HttpStatusCode.Created else HttpStatusCode.OK
            response.status shouldBe expected
        }
        h.backend.calls shouldContainExactly listOf(
            "reorderCategories",
            "addToLibrary",
            "migrateManga",
            "setCategories",
            "moveManga",
            "restoreCategories",
            "removeFromLibrary",
            "restoreToLibrary",
            "setRead",
            "restoreReadState",
            "enqueueDownloads",
            "pauseDownloads",
            "resumeDownloads",
            "cancelDownloads",
        )
    }

    @Test
    fun `writes without a same-origin Origin are bad_origin`() = linkTest { h ->
        val token = h.pairDevice()
        val foreign = client.post("/api/v1/library/remove") {
            session(token)
            header(HttpHeaders.Origin, "http://evil.example")
            jsonBody("""{"mangaIds":[1]}""")
        }
        foreign.status shouldBe HttpStatusCode.Forbidden
        foreign.json()["error"]!!.jsonPrimitive.content shouldBe "bad_origin"

        val missing = client.put("/api/v1/chapters/1/progress") {
            session(token)
            jsonBody("""{"page":0,"totalPages":1}""")
        }
        missing.status shouldBe HttpStatusCode.Forbidden

        val otherScheme = client.patch("/api/v1/library") {
            session(token)
            header(HttpHeaders.Origin, "https://localhost")
        }
        otherScheme.status shouldBe HttpStatusCode.Forbidden

        h.backend.calls.isEmpty() shouldBe true
        h.backend.progressCalls.isEmpty() shouldBe true
    }

    @Test
    fun `a Host other than the Wi-Fi address is bad_origin, even for the web app`() =
        linkTest(config = testConfig(bindAddress = "192.168.1.20", port = 4567)) { h ->
            val token = h.pairDevice()
            val api = client.get("/api/v1/session") { session(token) }
            api.status shouldBe HttpStatusCode.Forbidden
            api.json()["error"]!!.jsonPrimitive.content shouldBe "bad_origin"
            client.get("/").status shouldBe HttpStatusCode.Forbidden
        }

    @Test
    fun `duplicate and already_in_library keep their extra fields`() = linkTest { h ->
        val token = h.pairDevice()
        val dup = LibraryMangaDto(
            id = 7,
            title = "Same work",
            sourceId = "123456789012345678",
            sourceName = "Source",
            coverUrl = "/img/cover/7?v=1",
            status = MangaStatusDto.COMPLETED,
            categoryIds = listOf(2),
            unreadCount = 1,
            readCount = 2,
            chapterCount = 3,
            downloadedCount = 0,
            dateAdded = 10,
        )
        h.backend.addToLibraryHandler = { request ->
            if (request.mangaId == 1L) {
                throw LinkApiException(
                    409,
                    ErrorResponse(
                        error = LinkErrorCode.DUPLICATE,
                        message = "Duplicates in library",
                        duplicates = listOf(DuplicateDto(dup, DuplicateKind.EXACT)),
                    ),
                )
            }
            throw LinkApiException(
                409,
                ErrorResponse(LinkErrorCode.ALREADY_IN_LIBRARY, "Already in library", mangaId = 7),
            )
        }

        val duplicate = client.post("/api/v1/manga") {
            session(token)
            sameOrigin()
            jsonBody("""{"mangaId":1,"categoryIds":null}""")
        }
        duplicate.status shouldBe HttpStatusCode.Conflict
        val body: JsonObject = duplicate.json()
        body["error"]!!.jsonPrimitive.content shouldBe "duplicate"
        body.keys shouldBe setOf("error", "message", "duplicates")
        val first = (body["duplicates"] as JsonArray).single().jsonObject
        first["kind"]!!.jsonPrimitive.content shouldBe "exact"
        first["manga"]!!.jsonObject["sourceId"]!!.jsonPrimitive.content shouldBe "123456789012345678"
        first["manga"]!!.jsonObject.containsKey("author") shouldBe false

        val already = client.post("/api/v1/manga") {
            session(token)
            sameOrigin()
            jsonBody("""{"mangaId":2}""")
        }
        already.status shouldBe HttpStatusCode.Conflict
        val alreadyBody = already.json()
        alreadyBody["error"]!!.jsonPrimitive.content shouldBe "already_in_library"
        alreadyBody["mangaId"]!!.jsonPrimitive.long shouldBe 7L
    }

    @Test
    fun `unexpected failures are a bare internal error without details`() = linkTest { h ->
        val token = h.pairDevice()
        h.backend.libraryHandler = { error("secret database path /data/user/0") }
        val response = client.get("/api/v1/library") { session(token) }
        response.status shouldBe HttpStatusCode.InternalServerError
        val text = response.bodyAsText()
        text shouldNotContain "secret"
        text shouldNotContain "Exception"
        response.json()["error"]!!.jsonPrimitive.content shouldBe "internal"
    }

    @Test
    fun `malformed requests are bad_request`() = linkTest { h ->
        val token = h.pairDevice()
        suspend fun put(path: String, body: String): HttpResponse = client.put(path) {
            session(token)
            sameOrigin()
            jsonBody(body)
        }
        put("/api/v1/chapters/1/progress", """{"page":"x"}""").status shouldBe HttpStatusCode.BadRequest
        put("/api/v1/chapters/1/progress", """{"page":5,"totalPages":5}""").status shouldBe HttpStatusCode.BadRequest
        put("/api/v1/chapters/abc/progress", """{"page":0,"totalPages":1}""").status shouldBe HttpStatusCode.BadRequest
        put("/api/v1/categories/order", "").status shouldBe HttpStatusCode.BadRequest
        client.get("/api/v1/search?q=%20") { session(token) }.status shouldBe HttpStatusCode.BadRequest
        client.get("/api/v1/sources/1/search?q=x&page=0") { session(token) }.status shouldBe HttpStatusCode.BadRequest
        client.get("/api/v1/manga/notanumber") { session(token) }.status shouldBe HttpStatusCode.BadRequest

        // Unknown fields are ignored (api.md "Encoding").
        put("/api/v1/chapters/1/progress", """{"page":0,"totalPages":1,"extra":true}""").status shouldBe
            HttpStatusCode.OK
    }

    @Test
    fun `oversized bodies are refused before the backend sees them`() = linkTest { h ->
        val token = h.pairDevice()
        val ids = (1..200_000).joinToString(",")
        val response = client.post("/api/v1/library/remove") {
            session(token)
            sameOrigin()
            jsonBody("""{"mangaIds":[$ids]}""")
        }
        response.status shouldBe HttpStatusCode.PayloadTooLarge
        response.json()["error"]!!.jsonPrimitive.content shouldBe "bad_request"
        h.backend.calls.isEmpty() shouldBe true
    }

    @Test
    fun `unknown API paths are JSON not_found`() = linkTest { h ->
        val token = h.pairDevice()
        val response = client.get("/api/v1/nope") { session(token) }
        response.status shouldBe HttpStatusCode.NotFound
        response.json()["error"]!!.jsonPrimitive.content shouldBe "not_found"
        client.get("/api/v2/library").status shouldBe HttpStatusCode.NotFound
    }

    @Test
    fun `authenticated requests move lastActivity and touch the device at most once a minute`() = linkTest { h ->
        val token = h.pairDevice()
        h.clock.advanceSeconds(10)
        client.get("/api/v1/settings") { session(token) }
        h.runtime.lastActivity.value shouldBe h.clock.now
        client.get("/api/v1/settings") { session(token) }
        h.store.touches.size shouldBe 1

        h.clock.advanceSeconds(61)
        client.get("/api/v1/settings") { session(token) }
        h.store.touches.size shouldBe 2
        h.store.state.value.single().lastSeen shouldBe h.clock.now

        // Unauthenticated calls are not activity.
        val before = h.runtime.lastActivity.value
        h.clock.advanceSeconds(5)
        client.get("/api/v1/settings")
        h.runtime.lastActivity.value shouldBe before
    }

    @Test
    fun `GET routes answer the backend's JSON`() = linkTest { h ->
        val token = h.pairDevice()
        val settings = client.get("/api/v1/settings") { session(token) }.json()
        settings["readerMode"]!!.jsonPrimitive.content shouldBe "webtoon"
        settings.containsKey("defaultCategoryId") shouldBe false
        val sources = client.get("/api/v1/sources") { session(token) }.json()
        sources["groups"]!!.jsonArray.single().jsonObject["kind"]!!.jsonPrimitive.content shouldBe "built-in"
    }
}
// MIKO <--
