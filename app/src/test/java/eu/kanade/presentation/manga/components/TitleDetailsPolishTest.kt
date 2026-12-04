package eu.kanade.presentation.manga.components

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — R4.3 grouped overflow and cover-enhance mode, R4.8 rating control. */
class TitleDetailsPolishTest {

    @Test
    fun `the full overflow shows at most nine entries`() {
        val keys = listOf(
            MangaOverflowKey.REFRESH, MangaOverflowKey.CATEGORIES, MangaOverflowKey.MIGRATE,
            MangaOverflowKey.SHARE, MangaOverflowKey.NOTES, MangaOverflowKey.MERGE,
            MangaOverflowKey.EDIT_INFO, MangaOverflowKey.RELATED, MangaOverflowKey.RECOMMEND,
            MangaOverflowKey.MERGED_SETTINGS, MangaOverflowKey.OPEN_FOLDER, MangaOverflowKey.CLEAR,
            MangaOverflowKey.SOURCE_SETTINGS, MangaOverflowKey.PALETTE,
        )
        val layout = layoutMangaOverflow(keys)
        val visible = layout.sections.sumOf { it.size } + if (layout.more.isEmpty()) 0 else 1
        visible shouldBeLessThanOrEqual 9
        // Manage in the proposal's order, then share and source.
        layout.sections[0].map { keys[it] } shouldContainExactly listOf(
            MangaOverflowKey.CATEGORIES,
            MangaOverflowKey.MIGRATE,
            MangaOverflowKey.EDIT_INFO,
            MangaOverflowKey.NOTES,
        )
        layout.sections[1].map { keys[it] } shouldContainExactly listOf(
            MangaOverflowKey.SHARE,
            MangaOverflowKey.SOURCE_SETTINGS,
        )
        layout.moreSectionIndex shouldBe 2
        // "Clear title data" is the last regular section, before the developer one.
        layout.sections[2].map { keys[it] } shouldContainExactly listOf(MangaOverflowKey.CLEAR)
        layout.more.map { keys[it] } shouldContainExactly listOf(
            MangaOverflowKey.REFRESH,
            MangaOverflowKey.MERGE,
            MangaOverflowKey.RELATED,
            MangaOverflowKey.RECOMMEND,
            MangaOverflowKey.MERGED_SETTINGS,
            MangaOverflowKey.OPEN_FOLDER,
        )
    }

    @Test
    fun `an unknown entry goes to more options instead of vanishing`() {
        val keys = listOf(MangaOverflowKey.NOTES, MangaOverflowKey.OTHER)
        val layout = layoutMangaOverflow(keys)
        layout.more shouldContainExactly listOf(1)
        layout.moreSectionIndex shouldBe 1
    }

    @Test
    fun `tapping the current star clears, another star sets`() {
        ratingAfterTap(current = 3, star = 3) shouldBe null
        ratingAfterTap(current = 3, star = 5) shouldBe 5
        ratingAfterTap(current = null, star = 1) shouldBe 1
    }

    @Test
    fun `a stored rating fills that many stars`() {
        ratingStars(3) shouldContainExactly listOf(true, true, true, false, false)
        ratingStars(5) shouldContainExactly listOf(true, true, true, true, true)
        ratingStars(1) shouldContainExactly listOf(true, false, false, false, false)
    }

    @Test
    fun `no rating fills no star and out-of-range values are clamped`() {
        ratingStars(null) shouldContainExactly List(5) { false }
        ratingStars(0) shouldContainExactly List(5) { false }
        ratingStars(-2) shouldContainExactly List(5) { false }
        ratingStars(9) shouldContainExactly List(5) { true }
    }

    @Test
    fun `the accessibility slider maps back to a rating`() {
        ratingFromProgress(0f) shouldBe null
        ratingFromProgress(2.6f) shouldBe 3
        ratingFromProgress(9f) shouldBe 5
        ratingFromProgress(-1f) shouldBe null
        ratingFromProgress(Float.NaN) shouldBe null
    }

    @Test
    fun `the configured enhancement mode is preselected`() {
        enhanceCoverRemoteSelected(picked = null, preferRemote = true, remoteAvailable = true) shouldBe true
        enhanceCoverRemoteSelected(picked = null, preferRemote = true, remoteAvailable = null) shouldBe true
        enhanceCoverRemoteSelected(picked = null, preferRemote = false, remoteAvailable = true) shouldBe false
    }

    @Test
    fun `an unavailable server is never selected`() {
        enhanceCoverRemoteSelected(picked = null, preferRemote = true, remoteAvailable = false) shouldBe false
        enhanceCoverRemoteSelected(picked = true, preferRemote = false, remoteAvailable = false) shouldBe false
        enhanceCoverRemoteSelected(picked = false, preferRemote = true, remoteAvailable = true) shouldBe false
    }
}
