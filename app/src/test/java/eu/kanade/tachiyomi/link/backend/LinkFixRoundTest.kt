// MIKO --> Link: source error codes, the global-search scope and the fetch-on-open rule.
package eu.kanade.tachiyomi.link.backend

import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SourceFilter
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import tachiyomi.link.api.LinkErrorCode
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

@Execution(ExecutionMode.CONCURRENT)
class LinkFixRoundTest {

    // Stand-ins named like the classes of other modules, which LinkErrors matches by simple name.
    private class CloudflareBypassException : Exception()
    private class JSONException(message: String) : Exception(message)

    @Test
    fun `source failures map to stable codes`() {
        LinkErrors.classifySourceFailure(HttpException(503)) shouldBe SourceFailure.Http(503)
        LinkErrors.classifySourceFailure(IOException("wrapped", HttpException(404))) shouldBe SourceFailure.Http(404)
        LinkErrors.classifySourceFailure(CloudflareBypassException()) shouldBe SourceFailure.Cloudflare
        LinkErrors.classifySourceFailure(SocketTimeoutException("timeout")) shouldBe SourceFailure.Timeout
        LinkErrors.classifySourceFailure(UnknownHostException("example.org")) shouldBe SourceFailure.Network
        LinkErrors.classifySourceFailure(
            JSONException("Value <!doctype of type java.lang.String cannot be converted to JSONObject"),
        ) shouldBe SourceFailure.Parse
        LinkErrors.classifySourceFailure(IllegalStateException("boom")) shouldBe SourceFailure.Unknown
    }

    @Test
    fun `the message starts with the code and keeps the raw text after it`() {
        val error = LinkErrors.fromSourceFailure(JSONException("Value <!doctype cannot be converted"), "Weeb Central")

        error.status shouldBe 502
        error.body.error shouldBe LinkErrorCode.SOURCE_ERROR
        error.body.sourceName shouldBe "Weeb Central"
        error.body.message shouldBe
            "parse: The source sent a page that could not be read (Value <!doctype cannot be converted)"
    }

    @Test
    fun `a Cloudflare failure is a challenge`() {
        val error = LinkErrors.fromSourceFailure(IOException("x", CloudflareBypassException()), "Site")

        error.status shouldBe 503
        error.body.error shouldBe LinkErrorCode.CHALLENGE_REQUIRED
        error.body.message shouldStartWith "cloudflare: "
    }

    @Test
    fun `a failure without text is just the code and sentence`() {
        LinkErrors.sourceFailureMessage(SourceFailure.Timeout, null) shouldBe
            "timeout: The source took too long to answer"
    }

    @Test
    fun `search scope follows the phone's global search filter`() {
        val presets = setOf("Mine")
        // Nothing saved: active preset, else pins, else all.
        effectiveSearchFilter(null, "Mine", presets, hasPinnedSources = true) shouldBe SourceFilter.Preset("Mine")
        effectiveSearchFilter(null, "", presets, hasPinnedSources = true) shouldBe SourceFilter.PinnedOnly
        effectiveSearchFilter(null, "", presets, hasPinnedSources = false) shouldBe SourceFilter.All
        // A saved choice wins.
        effectiveSearchFilter(SourceFilter.All, "Mine", presets, hasPinnedSources = true) shouldBe SourceFilter.All
        // The screen's corrections: a deleted preset and "pinned only" without pins read as All.
        effectiveSearchFilter(SourceFilter.Preset("Gone"), "", presets, true) shouldBe SourceFilter.All
        effectiveSearchFilter(SourceFilter.PinnedOnly, "", presets, false) shouldBe SourceFilter.All
    }

    @Test
    fun `opening a title fetches what is missing, like the phone`() {
        sourceFetchPlan(
            initialized = false,
            hasChapters = false,
            refreshDetails = false,
            refreshChapters = false,
            recentlyFailed = false,
        ) shouldBe SourceFetchPlan(details = true, chapters = true, manual = false)
        sourceFetchPlan(true, hasChapters = false, false, false, false) shouldBe
            SourceFetchPlan(details = false, chapters = true, manual = false)
        sourceFetchPlan(true, hasChapters = true, false, false, false) shouldBe null
    }

    @Test
    fun `a refresh fetches its part regardless and counts as manual`() {
        sourceFetchPlan(true, true, refreshDetails = true, refreshChapters = true, recentlyFailed = true) shouldBe
            SourceFetchPlan(details = true, chapters = true, manual = true)
        sourceFetchPlan(true, true, refreshDetails = false, refreshChapters = true, recentlyFailed = false) shouldBe
            SourceFetchPlan(details = false, chapters = true, manual = true)
    }

    @Test
    fun `an automatic fetch that just failed is not retried`() {
        val plan = sourceFetchPlan(false, false, refreshDetails = false, refreshChapters = false, recentlyFailed = true)
        plan shouldBe null
    }
}
// MIKO <--
