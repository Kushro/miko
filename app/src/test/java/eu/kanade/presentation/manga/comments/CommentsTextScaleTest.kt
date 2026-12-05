package eu.kanade.presentation.manga.comments

import androidx.compose.material3.Typography
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — side sheets: comments step up one type size on a column 480 dp wide or more. */
class CommentsTextScaleTest {

    @Test
    fun `phones and the bottom sheet keep the standard sizes`() {
        commentsTextScale(contentWidthDp = 0) shouldBe CommentsTextScale.Standard
        commentsTextScale(contentWidthDp = 355) shouldBe CommentsTextScale.Standard
        commentsTextScale(contentWidthDp = 411) shouldBe CommentsTextScale.Standard
        // The bottom sheet is 460 dp wide at most.
        commentsTextScale(contentWidthDp = 460) shouldBe CommentsTextScale.Standard
        commentsTextScale(contentWidthDp = 479) shouldBe CommentsTextScale.Standard
    }

    @Test
    fun `a wide side sheet steps up`() {
        commentsTextScale(contentWidthDp = COMMENTS_LARGE_TEXT_MIN_WIDTH_DP) shouldBe CommentsTextScale.Large
        // The wide sheet on the SM-T580: 480 dp in portrait, 560 dp in landscape.
        commentsTextScale(contentWidthDp = 480) shouldBe CommentsTextScale.Large
        commentsTextScale(contentWidthDp = 560) shouldBe CommentsTextScale.Large
        // The dedicated screen on a tablet.
        commentsTextScale(contentWidthDp = 1280) shouldBe CommentsTextScale.Large
    }

    @Test
    fun `standard styles are the ones comments always had`() {
        val typography = Typography()
        val styles = commentsTextStyles(CommentsTextScale.Standard, typography)
        styles.body shouldBe typography.bodyMedium
        styles.author shouldBe typography.labelLarge
        styles.meta shouldBe typography.labelSmall
    }

    @Test
    fun `large styles are one step up`() {
        val typography = Typography()
        val styles = commentsTextStyles(CommentsTextScale.Large, typography)
        styles.body shouldBe typography.bodyLarge
        styles.author shouldBe typography.titleSmall
        styles.meta shouldBe typography.labelMedium
    }

    @Test
    fun `the large body is bigger than the standard one`() {
        val typography = Typography()
        val standard = commentsTextStyles(CommentsTextScale.Standard, typography)
        val large = commentsTextStyles(CommentsTextScale.Large, typography)
        (large.body.fontSize.value > standard.body.fontSize.value) shouldBe true
        (large.meta.fontSize.value > standard.meta.fontSize.value) shouldBe true
    }
}
