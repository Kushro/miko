// SPDX-License-Identifier: GPL-3.0-or-later
package tachiyomi.source.kotatsu

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import tachiyomi.source.kotatsu.mapping.descriptionToPlainText

/** MIKO — L18: HTML descriptions from parsers become plain text with paragraph breaks. */
@Execution(ExecutionMode.CONCURRENT)
class KotatsuDescriptionTest {

    @Test
    fun `the Weeb Central markup becomes its text`() {
        val html = "<div>\n <p class=\"whitespace-pre-wrap break-words\">After a disastrous defeat at the " +
            "2018 World Cup, Japan&#39;s team struggles to regroup.</p>\n</div>"
        descriptionToPlainText(html) shouldBe
            "After a disastrous defeat at the 2018 World Cup, Japan's team struggles to regroup."
    }

    @Test
    fun `paragraphs are separated by one blank line and br breaks the line`() {
        descriptionToPlainText("<p>One</p><p>Two<br>still two</p>") shouldBe "One\n\nTwo\nstill two"
    }

    @Test
    fun `list items keep a bullet`() {
        descriptionToPlainText("Cast:<ul><li>Ann</li><li>Bo</li></ul>") shouldBe "Cast:\n\n• Ann\n• Bo"
    }

    @Test
    fun `inline tags keep the spaces around them`() {
        descriptionToPlainText("A <b>bold</b> move &amp; more") shouldBe "A bold move & more"
    }

    @Test
    fun `text without tags is returned untouched`() {
        val plain = "Line one\n\n**Markdown** stays, and 1 < 2 > 0 is not a tag."
        descriptionToPlainText(plain) shouldBe plain
        descriptionToPlainText(null) shouldBe null
    }

    @Test
    fun `markup without text becomes null`() {
        descriptionToPlainText("<div><p> </p></div>") shouldBe null
    }
}
