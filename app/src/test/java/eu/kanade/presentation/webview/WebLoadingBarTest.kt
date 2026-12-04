package eu.kanade.presentation.webview

import com.kevinnzou.web.LoadingState
import eu.kanade.presentation.browse.components.savedSearchChipAdded
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R4.2: the WebView bar moves from the start (C3-44); new saved-search chip (C1-39). */
class WebLoadingBarTest {

    @Test
    fun `starting and barely started pages show an indeterminate bar`() {
        webLoadingProgress(LoadingState.Initializing) shouldBe -1f
        webLoadingProgress(LoadingState.Loading(0f)) shouldBe -1f
        webLoadingProgress(LoadingState.Loading(0.05f)) shouldBe -1f
    }

    @Test
    fun `real progress is shown and a finished page hides the bar`() {
        webLoadingProgress(LoadingState.Loading(0.5f)) shouldBe 0.5f
        webLoadingProgress(LoadingState.Finished) shouldBe null
    }

    @Test
    fun `only an added saved search scrolls the chip row`() {
        savedSearchChipAdded(before = 3, now = 4) shouldBe true
        savedSearchChipAdded(before = 4, now = 3) shouldBe false
        savedSearchChipAdded(before = 4, now = 4) shouldBe false
    }
}
