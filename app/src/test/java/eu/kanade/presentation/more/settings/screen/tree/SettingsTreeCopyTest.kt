package eu.kanade.presentation.more.settings.screen.tree

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R3.3 leftovers: WebDAV guard (C3-36) and two-line preset labels (C3-41). */
class SettingsTreeCopyTest {

    @Test
    fun `sync now needs an http or https address with a host`() {
        isUsableWebDavUrl("https://dav.example.com/remote.php/dav") shouldBe true
        isUsableWebDavUrl("  http://192.168.1.10:8080/  ") shouldBe true
        isUsableWebDavUrl("") shouldBe false
        isUsableWebDavUrl("   ") shouldBe false
        isUsableWebDavUrl("dav.example.com") shouldBe false
        isUsableWebDavUrl("ftp://dav.example.com") shouldBe false
        isUsableWebDavUrl("https://") shouldBe false
        isUsableWebDavUrl("https://exa mple.com") shouldBe false
    }

    @Test
    fun `sync now is blocked only for WebDAV without a usable address`() {
        isSyncNowBlocked(isWebDav = true, url = "") shouldBe true
        isSyncNowBlocked(isWebDav = true, url = "dav.example.com") shouldBe true
        isSyncNowBlocked(isWebDav = true, url = "https://dav.example.com/dav") shouldBe false
        isSyncNowBlocked(isWebDav = false, url = "") shouldBe false
    }

    @Test
    fun `a preset label splits into name and tabs`() {
        splitChoiceLabel("Classic — Library · Updates · History") shouldBe ("Classic" to "Library · Updates · History")
        splitChoiceLabel("Personalizada — usar los interruptores de abajo") shouldBe
            ("Personalizada" to "usar los interruptores de abajo")
    }

    @Test
    fun `a label without the separator is all name`() {
        splitChoiceLabel("Standard") shouldBe ("Standard" to null)
        splitChoiceLabel("Standard — ") shouldBe ("Standard" to null)
        splitChoiceLabel(" — only details") shouldBe (" — only details" to null)
    }
}
