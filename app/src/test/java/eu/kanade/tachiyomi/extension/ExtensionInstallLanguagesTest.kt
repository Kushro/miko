package eu.kanade.tachiyomi.extension

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * MIKO — unit tests for the languages switched on when a multilingual extension is installed
 * (see `ExtensionInstallLanguages.kt`).
 */
class ExtensionInstallLanguagesTest {

    private val enabled = setOf("all", "en", "es")

    @Test
    fun `a multilingual extension keeps only the enabled languages`() {
        val sources = listOf(1L to "all", 2L to "en", 3L to "es", 4L to "af", 5L to "de")

        assertEquals(setOf("4", "5"), sourcesToDisableOnInstall(sources, enabled))
    }

    @Test
    fun `a single-language extension is left alone even outside the enabled languages`() {
        assertTrue(sourcesToDisableOnInstall(listOf(1L to "ja"), enabled).isEmpty())
        assertTrue(sourcesToDisableOnInstall(listOf(1L to "ja", 2L to "ja"), enabled).isEmpty())
    }

    @Test
    fun `nothing is disabled when every language is enabled`() {
        assertTrue(sourcesToDisableOnInstall(listOf(1L to "en", 2L to "es"), enabled).isEmpty())
    }
}
