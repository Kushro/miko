// MIKO --> Link: GET /search — NDJSON lines per source, failures as lines, concurrency, cancellation.
package tachiyomi.link

import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Test
import tachiyomi.link.api.ErrorResponse
import tachiyomi.link.api.LinkErrorCode
import tachiyomi.link.api.SearchStatus
import tachiyomi.link.api.SourceSearchResultDto
import tachiyomi.link.internal.LinkJson
import tachiyomi.link.internal.searchFlow
import java.util.concurrent.atomic.AtomicInteger

class LinkSearchStreamTest {

    private fun parseLines(text: String): List<SourceSearchResultDto> =
        text.lines()
            .filter { it.isNotBlank() }
            .map { LinkJson.decodeFromString(SourceSearchResultDto.serializer(), it) }

    @Test
    fun `streams one NDJSON line per visible source`() = linkTest { h ->
        val token = h.pairDevice()
        val response = client.get("/api/v1/search?q=one") { session(token) }
        response.status shouldBe HttpStatusCode.OK
        response.headers[HttpHeaders.ContentType]!! shouldStartWith "application/x-ndjson"
        val lines = parseLines(response.bodyAsText())
        lines.map { it.sourceId } shouldContainExactlyInAnyOrder listOf("1", "2", "3")
        lines.all { it.status == SearchStatus.OK } shouldBe true
    }

    @Test
    fun `only the listed sources are searched, in completion order`() = linkTest { h ->
        val token = h.pairDevice()
        h.backend.searchHandler = { _, id ->
            flow {
                delay(if (id == "1") 300L else 10L)
                emit(FakeBackend.okResult(id))
            }
        }
        val response = client.get("/api/v1/search?q=one&sources=1,2") { session(token) }
        parseLines(response.bodyAsText()).map { it.sourceId } shouldBe listOf("2", "1")
    }

    @Test
    fun `a failing source is a line, not a failed request`() = linkTest { h ->
        val token = h.pairDevice()
        h.backend.searchHandler = { _, id ->
            when (id) {
                "1" -> flow { throw IllegalStateException("boom with a stack") }
                "2" -> flow {
                    throw LinkApiException(
                        503,
                        ErrorResponse(LinkErrorCode.CHALLENGE_REQUIRED, "Open the WebView", sourceName = "Two"),
                    )
                }
                "3" -> emptyFlow()
                else -> flowOf(FakeBackend.okResult(id))
            }
        }
        val response = client.get("/api/v1/search?q=one") { session(token) }
        response.status shouldBe HttpStatusCode.OK
        val byId = parseLines(response.bodyAsText()).associateBy { it.sourceId }
        byId.keys shouldBe setOf("1", "2", "3")
        byId.getValue("1").status shouldBe SearchStatus.ERROR
        byId.getValue("1").error shouldBe "Search failed"
        byId.getValue("1").sourceName shouldBe "Source 1"
        byId.getValue("2").status shouldBe SearchStatus.CHALLENGE
        byId.getValue("2").sourceName shouldBe "Two"
        byId.getValue("3").status shouldBe SearchStatus.ERROR
    }

    @Test
    fun `no more than searchConcurrency sources run at once`() = linkTest(
        config = testConfig(searchConcurrency = 3),
    ) { h ->
        val token = h.pairDevice()
        h.backend.sourceList = (1..10).map { FakeBackend.source(it.toString()) }
        val running = AtomicInteger()
        val peak = AtomicInteger()
        h.backend.searchHandler = { _, id ->
            flow {
                val now = running.incrementAndGet()
                peak.accumulateAndGet(now) { a, b -> maxOf(a, b) }
                delay(40)
                running.decrementAndGet()
                emit(FakeBackend.okResult(id))
            }
        }
        val lines = parseLines(client.get("/api/v1/search?q=x") { session(token) }.bodyAsText())
        lines.size shouldBe 10
        peak.get() shouldBeLessThanOrEqual 3
        peak.get() shouldBe 3
    }

    @Test
    fun `cancelling the stream cancels the pending sources`() = runBlocking<Unit> {
        val backend = FakeBackend()
        val cancelled = CompletableDeferred<Unit>()
        backend.searchHandler = { _, id ->
            if (id == "1") {
                flowOf(FakeBackend.okResult(id))
            } else {
                flow {
                    try {
                        awaitCancellation()
                    } finally {
                        cancelled.complete(Unit)
                    }
                }
            }
        }
        val first = searchFlow(backend, "q", listOf("1", "2"), emptyMap(), 5).first()
        first.sourceId shouldBe "1"
        withTimeout(2_000) { cancelled.await() }
    }
}
// MIKO <--
