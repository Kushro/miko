package eu.kanade.presentation.manga.components

import eu.kanade.tachiyomi.util.error.HumanErrorKind
import eu.kanade.tachiyomi.util.error.classifyError
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.io.IOException
import java.net.SocketTimeoutException

/** MIKO — L18: the chapter list explains a failed fetch instead of showing "0 chapters". */
class ChapterFetchErrorTest {

    /** Named like the extensions' interceptor exception, which is what the classifier keys on. */
    private class CloudflareBypassException : IOException("Failed to bypass Cloudflare")

    @Test
    fun `a Cloudflare challenge leads with WebView`() {
        val kind = classifyError(CloudflareBypassException()).kind
        kind shouldBe HumanErrorKind.CLOUDFLARE
        chapterFetchPrimaryAction(kind, hasWebView = true) shouldBe ChapterFetchErrorAction.WEBVIEW
    }

    @Test
    fun `HTTP refusals lead with WebView, transient failures with retry`() {
        chapterFetchPrimaryAction(HumanErrorKind.HTTP, hasWebView = true) shouldBe ChapterFetchErrorAction.WEBVIEW
        chapterFetchPrimaryAction(HumanErrorKind.NOT_FOUND, hasWebView = true) shouldBe
            ChapterFetchErrorAction.WEBVIEW
        val timeout = classifyError(SocketTimeoutException()).kind
        chapterFetchPrimaryAction(timeout, hasWebView = true) shouldBe ChapterFetchErrorAction.RETRY
        chapterFetchPrimaryAction(HumanErrorKind.SERVER, hasWebView = true) shouldBe ChapterFetchErrorAction.RETRY
    }

    @Test
    fun `without WebView retry is the only way out`() {
        chapterFetchPrimaryAction(HumanErrorKind.CLOUDFLARE, hasWebView = false) shouldBe
            ChapterFetchErrorAction.RETRY
    }

    @Test
    fun `the error shows only for an empty list that is not refreshing`() {
        val error = IOException("boom")
        showChapterFetchError(error, hasChapters = false, isRefreshing = false) shouldBe true
        showChapterFetchError(error, hasChapters = true, isRefreshing = false) shouldBe false
        showChapterFetchError(error, hasChapters = false, isRefreshing = true) shouldBe false
        showChapterFetchError(null, hasChapters = false, isRefreshing = false) shouldBe false
    }
}
