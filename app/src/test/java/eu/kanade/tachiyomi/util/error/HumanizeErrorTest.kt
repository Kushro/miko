package eu.kanade.tachiyomi.util.error

import eu.kanade.tachiyomi.network.HttpException
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import tachiyomi.domain.chapter.model.NoChaptersException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * MIKO — R0.5. [classifyError] decides what a reader sees when something fails, so it must never
 * let an exception class name or a stack line through, and must recognise "you're offline" even
 * when the network error is wrapped by an interceptor.
 */
@Execution(ExecutionMode.CONCURRENT)
class HumanizeErrorTest {

    @Test
    fun `unknown host and refused connection are offline`() {
        classifyError(UnknownHostException("Unable to resolve host \"api.example.com\"")).kind shouldBe
            HumanErrorKind.OFFLINE
        classifyError(ConnectException("Failed to connect")).kind shouldBe HumanErrorKind.OFFLINE
    }

    @Test
    fun `offline is found through wrapping exceptions`() {
        val wrapped = IOException(RuntimeException(UnknownHostException("No address associated with hostname")))
        classifyError(wrapped).kind shouldBe HumanErrorKind.OFFLINE
    }

    @Test
    fun `any io failure while the device is offline is offline`() {
        classifyError(IOException("unexpected end of stream"), isOnline = false).kind shouldBe
            HumanErrorKind.OFFLINE
    }

    @Test
    fun `timeouts are reported as timeouts`() {
        classifyError(SocketTimeoutException("timeout")).kind shouldBe HumanErrorKind.TIMEOUT
        classifyError(InterruptedIOException("timeout")).kind shouldBe HumanErrorKind.TIMEOUT
    }

    @Test
    fun `http codes map to their kind and keep the code`() {
        classifyError(HttpException(404)) shouldBe HumanError(HumanErrorKind.NOT_FOUND, httpCode = 404)
        classifyError(HttpException(429)) shouldBe HumanError(HumanErrorKind.TOO_MANY_REQUESTS, httpCode = 429)
        classifyError(HttpException(503)) shouldBe HumanError(HumanErrorKind.SERVER, httpCode = 503)
        classifyError(HttpException(403)) shouldBe HumanError(HumanErrorKind.HTTP, httpCode = 403)
    }

    @Test
    fun `old extensions-lib http messages are parsed`() {
        classifyError(Exception("HTTP error 502")) shouldBe HumanError(HumanErrorKind.SERVER, httpCode = 502)
    }

    @Test
    fun `cloudflare failures are recognised by class name in the chain`() {
        val wrapped = IOException("Failed to bypass Cloudflare", CloudflareBypassException())
        classifyError(wrapped).kind shouldBe HumanErrorKind.CLOUDFLARE
    }

    @Test
    fun `no chapters is its own kind`() {
        classifyError(NoChaptersException()).kind shouldBe HumanErrorKind.NO_CHAPTERS
    }

    @Test
    fun `plain exceptions written for people keep their message`() {
        classifyError(Exception("Page list is empty")) shouldBe
            HumanError(HumanErrorKind.PLAIN_MESSAGE, message = "Page list is empty")
    }

    @Test
    fun `raw exception text never reaches the user`() {
        classifyError(NumberFormatException("For input string: \"1.2.0\"")).kind shouldBe HumanErrorKind.UNKNOWN
        classifyError(IllegalStateException("lateinit property x has not been initialized")).kind shouldBe
            HumanErrorKind.UNKNOWN
        classifyError(Exception("java.lang.NullPointerException: boom")).kind shouldBe HumanErrorKind.UNKNOWN
        classifyError(Exception("Oops\n\tat a.b.C.d(C.kt:1)")).kind shouldBe HumanErrorKind.UNKNOWN
        classifyError(Exception()).kind shouldBe HumanErrorKind.UNKNOWN
    }

    @Test
    fun `human readable check rejects class names and stack lines`() {
        isHumanReadable("Login has expired") shouldBe true
        isHumanReadable("SocketException: reset") shouldBe false
        isHumanReadable("at eu.kanade.Foo(Foo.kt:3)") shouldBe false
        isHumanReadable("   ") shouldBe false
    }

    private class CloudflareBypassException : Exception()
}
