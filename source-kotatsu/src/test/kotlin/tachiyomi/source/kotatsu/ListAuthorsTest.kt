// SPDX-License-Identifier: GPL-3.0-or-later
package tachiyomi.source.kotatsu

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.source.kotatsu.mapping.listAuthorsArePageWide

/** MIKO, batch N: list pages whose authors were read from the whole page (Weeb Central). */
class ListAuthorsTest {

    private val pageWide = setOf("ODA Eiichiro", "Park Saenal", "Yoon Jun")

    @Test
    fun `every item with the same several authors is page-wide`() {
        listAuthorsArePageWide(listOf(pageWide, pageWide, pageWide)) shouldBe true
    }

    @Test
    fun `per-item authors are kept`() {
        listAuthorsArePageWide(listOf(setOf("ODA Eiichiro"), setOf("Park Saenal"), setOf("Yoon Jun"))) shouldBe false
        // One shared single author (a page of one artist's works) is plausible, not pollution
        listAuthorsArePageWide(listOf(setOf("CLAMP"), setOf("CLAMP"), setOf("CLAMP"))) shouldBe false
        listAuthorsArePageWide(listOf(pageWide, pageWide, setOf("Yoon Jun"))) shouldBe false
    }

    @Test
    fun `short pages are never judged`() {
        listAuthorsArePageWide(listOf(pageWide)) shouldBe false
        listAuthorsArePageWide(listOf(pageWide, pageWide)) shouldBe false
        listAuthorsArePageWide(emptyList()) shouldBe false
    }
}
