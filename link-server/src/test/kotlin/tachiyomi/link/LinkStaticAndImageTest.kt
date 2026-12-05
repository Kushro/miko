// MIKO --> Link: the web app files (SPA fallback) and the /img proxy (streaming, Cache-Control).
package tachiyomi.link

import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldStartWith
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import org.junit.jupiter.api.Test
import java.util.concurrent.CopyOnWriteArrayList

class LinkStaticAndImageTest {

    @Test
    fun `the web app is served without a cookie`() = linkTest {
        val index = client.get("/")
        index.status shouldBe HttpStatusCode.OK
        index.bodyAsText() shouldContain "Miko Link"
        index.headers[HttpHeaders.ContentType]!! shouldStartWith "text/html"
        index.headers[HttpHeaders.CacheControl] shouldBe "no-cache"

        val script = client.get("/assets/app-1234.js")
        script.status shouldBe HttpStatusCode.OK
        script.headers[HttpHeaders.CacheControl] shouldBe "public, max-age=31536000, immutable"
    }

    @Test
    fun `client routes fall back to index html, missing files do not`() = linkTest {
        val route = client.get("/library/42")
        route.status shouldBe HttpStatusCode.OK
        route.bodyAsText() shouldContain "Miko Link"

        client.get("/assets/missing.js").status shouldBe HttpStatusCode.NotFound
        client.get("/favicon.ico").status shouldBe HttpStatusCode.NotFound
    }

    @Test
    fun `images stream with their type, length and cache policy, then close`() = linkTest { h ->
        val token = h.pairDevice()
        val bytes = byteArrayOf(1, 2, 3, 4, 5)
        val streams = CopyOnWriteArrayList<ClosingStream>()
        fun tracked() = ClosingStream(bytes).also { streams += it }
        h.backend.imageHandler = { request ->
            when (request) {
                is LinkImageRequest.Cover -> if (request.mangaId == 404L) {
                    null
                } else {
                    LinkImage("image/webp", bytes.size.toLong(), tracked())
                }
                is LinkImageRequest.Page -> LinkImage("image/jpeg", null, tracked())
                is LinkImageRequest.SourceIcon -> LinkImage("image/png", null, tracked())
            }
        }

        val cover = client.get("/img/cover/7?v=123") { session(token) }
        cover.status shouldBe HttpStatusCode.OK
        cover.headers[HttpHeaders.ContentType] shouldBe "image/webp"
        cover.headers[HttpHeaders.CacheControl] shouldBe "private, max-age=31536000, immutable"
        cover.bodyAsBytes().toList() shouldBe bytes.toList()

        val page = client.get("/img/page/9/0") { session(token) }
        page.headers[HttpHeaders.CacheControl] shouldBe "private, max-age=86400, immutable"
        page.bodyAsBytes().size shouldBe 5

        val icon = client.get("/img/source/1234567890123456789") { session(token) }
        icon.headers[HttpHeaders.CacheControl] shouldBe "private, max-age=86400"

        client.get("/img/cover/404") { session(token) }.status shouldBe HttpStatusCode.NotFound
        client.get("/img/page/9/-1") { session(token) }.status shouldBe HttpStatusCode.BadRequest
        client.get("/img/other/1") { session(token) }.status shouldBe HttpStatusCode.NotFound

        streams.size shouldBe 3
        streams.all { it.closed.get() } shouldBe true
    }
}
// MIKO <--
