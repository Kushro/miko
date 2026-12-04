package eu.kanade.presentation.components

import androidx.compose.ui.state.ToggleableState
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.presentation.core.components.triStateRowTag

/** MIKO — phone test of 4b: a dump tells the three filter states apart, not only TalkBack. */
class SettingRowTriStateTest {

    @Test
    fun `excluded and off have different ids`() {
        triStateRowTag(ToggleableState.On) shouldBe "tristate_included"
        triStateRowTag(ToggleableState.Indeterminate) shouldBe "tristate_excluded"
        triStateRowTag(ToggleableState.Off) shouldBe "tristate_off"
    }

    @Test
    fun `every state has its own id`() {
        ToggleableState.entries.map(::triStateRowTag).toSet().size shouldBe ToggleableState.entries.size
    }
}
