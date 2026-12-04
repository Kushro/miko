package tachiyomi.presentation.core.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — L19: the side gutter that keeps History and Browse rows at a readable width. */
class ReadableWidthTest {

    @Test
    fun `phones and portrait tablets get no gutter`() {
        readableSideGutter(411.dp) shouldBe 0.dp
        readableSideGutter(800.dp) shouldBe 0.dp
        readableSideGutter(ReadableContentMaxWidth) shouldBe 0.dp
    }

    @Test
    fun `a landscape tablet centres the 840 dp column`() {
        // 1280 dp window minus an 80 dp rail
        readableSideGutter(1200.dp) shouldBe 180.dp
        readableSideGutter(1280.dp) shouldBe 220.dp
    }

    @Test
    fun `unbounded or unspecified widths get no gutter`() {
        readableSideGutter(Dp.Infinity) shouldBe 0.dp
        readableSideGutter(Dp.Unspecified) shouldBe 0.dp
    }
}
