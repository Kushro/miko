package eu.kanade.presentation.theme

import com.materialkolor.PaletteStyle
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test

/** MIKO — batch F: dynamic colour schemes are computed once per set of inputs. */
class ColorSchemeCacheTest {

    @Test
    fun `the same key is computed once and reused`() {
        val cache = ColorSchemeCache<SeededSchemeKey, Any>(maxEntries = 4)
        var computed = 0
        val key = SeededSchemeKey(0xFF336699.toInt(), isDark = true, isAmoled = false, style = PaletteStyle.TonalSpot)
        val first = cache.getOrPut(key) {
            computed++
            Any()
        }
        val again = cache.getOrPut(key.copy()) {
            computed++
            Any()
        }

        again shouldBe first
        computed shouldBe 1
    }

    @Test
    fun `every input of the scheme is part of the key`() {
        val cache = ColorSchemeCache<SeededSchemeKey, Any>(maxEntries = 8)
        val base = SeededSchemeKey(0xFF336699.toInt(), isDark = true, isAmoled = false, style = PaletteStyle.TonalSpot)
        val variants = listOf(
            base,
            base.copy(seedArgb = 0xFF996633.toInt()),
            base.copy(isDark = false),
            base.copy(isAmoled = true),
            base.copy(style = PaletteStyle.Expressive),
        )
        val values = variants.map { key -> cache.getOrPut(key) { Any() } }

        values.toSet().size shouldBe variants.size
        cache.size shouldBe variants.size
    }

    @Test
    fun `the least recently used entry goes first`() {
        val cache = ColorSchemeCache<String, String>(maxEntries = 2)
        cache.getOrPut("a") { "A" }
        cache.getOrPut("b") { "B" }
        cache.getOrPut("a") { "A2" } // touches "a"
        cache.getOrPut("c") { "C" } // evicts "b"

        cache.getOrPut("a") { "A3" } shouldBe "A"
        cache.getOrPut("b") { "B2" } shouldNotBe "B"
        cache.size shouldBe 2
    }
}
