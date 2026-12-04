package eu.kanade.presentation.components

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R4.4 (MOM-11): Moments lists the sources it has records of, plus the hidden ones. */
class SourceVisibilityRowsTest {

    @Test
    fun `only sources with records are listed`() {
        visibilitySourceIds(mapOf(1L to 3, 2L to 0, 3L to 1), alwaysInclude = emptySet()) shouldBe setOf(1L, 3L)
    }

    @Test
    fun `a hidden source stays listed so it can be shown again`() {
        visibilitySourceIds(mapOf(1L to 3), alwaysInclude = setOf(9L)) shouldBe setOf(1L, 9L)
    }
}
