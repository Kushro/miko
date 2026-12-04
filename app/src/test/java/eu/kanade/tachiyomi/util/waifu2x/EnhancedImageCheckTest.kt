package eu.kanade.tachiyomi.util.waifu2x

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — an enhanced cover of a single colour is a failed upscale, never a result to keep. */
class EnhancedImageCheckTest {

    private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun `solid white is blank`() {
        EnhancedImageCheck.isBlank(IntArray(1766) { argb(255, 255, 255, 255) }) shouldBe true
    }

    @Test
    fun `solid black and solid colours are blank`() {
        EnhancedImageCheck.isBlank(IntArray(100) { argb(255, 0, 0, 0) }) shouldBe true
        EnhancedImageCheck.isBlank(IntArray(100) { argb(255, 12, 200, 90) }) shouldBe true
    }

    @Test
    fun `an empty image is blank`() {
        EnhancedImageCheck.isBlank(IntArray(0)) shouldBe true
    }

    @Test
    fun `JPEG noise within the tolerance is still blank`() {
        val pixels = IntArray(64) { i -> if (i % 2 == 0) argb(255, 254, 255, 253) else argb(255, 255, 253, 255) }
        EnhancedImageCheck.isBlank(pixels) shouldBe true
    }

    @Test
    fun `a single different pixel makes it a real image`() {
        val pixels = IntArray(1000) { argb(255, 255, 255, 255) }
        pixels[999] = argb(255, 40, 40, 40)
        EnhancedImageCheck.isBlank(pixels) shouldBe false
    }

    @Test
    fun `a difference in one channel counts`() {
        val pixels = intArrayOf(argb(255, 100, 100, 100), argb(255, 100, 100, 110))
        EnhancedImageCheck.isBlank(pixels) shouldBe false
    }

    @Test
    fun `alpha is ignored`() {
        val pixels = intArrayOf(argb(1, 255, 255, 255), argb(255, 255, 255, 255))
        EnhancedImageCheck.isBlank(pixels) shouldBe true
    }

    @Test
    fun `a gradient is a real image`() {
        EnhancedImageCheck.isBlank(IntArray(256) { argb(255, it, it, it) }) shouldBe false
    }
}
