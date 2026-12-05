// MIKO --> Link improvements: presets (pure parts), event conflation, the search cache and the memo.
package eu.kanade.tachiyomi.link.backend

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.link.api.LinkEvent
import tachiyomi.link.api.SourcePresetDto

class LinkImprovementsTest {

    // region Presets

    @Test
    fun `preset names must not be blank or contain the separator`() {
        LinkPresets.invalidNameReason("Mine") shouldBe null
        (LinkPresets.invalidNameReason("  ") != null) shouldBe true
        (LinkPresets.invalidNameReason("a|b") != null) shouldBe true
    }

    @Test
    fun `members are read with the first separator`() {
        val membership = setOf("1|A", "2|A", "3|B", "x|A", "4|A|B")
        LinkPresets.membersOf(membership, "A") shouldBe setOf(1L, 2L)
        LinkPresets.membersOf(membership, "A|B") shouldBe setOf(4L)
    }

    @Test
    fun `replacing members keeps the ones the web cannot see and other presets`() {
        val membership = setOf("1|A", "2|A", "9|A", "1|B")
        val result = LinkPresets.replaceVisibleMembers(
            membership = membership,
            preset = "A",
            members = setOf(2L, 3L),
            visibleIds = setOf(1L, 2L, 3L),
        )
        result shouldBe setOf("2|A", "3|A", "9|A", "1|B")
    }

    @Test
    fun `presets are listed sorted, with visible members in source order and the active flag`() {
        val dtos = LinkPresets.toDtos(
            presets = setOf("b", "A"),
            membership = setOf("1|A", "2|A", "9|A", "2|b"),
            activePreset = "b",
            visibleIds = listOf(2L, 1L),
        )
        dtos shouldBe listOf(
            SourcePresetDto(name = "A", sourceIds = listOf("2", "1"), active = false),
            SourcePresetDto(name = "b", sourceIds = listOf("2"), active = true),
        )
    }

    // endregion

    // region Event conflation

    @Test
    fun `one burst becomes one library event and no manga event for the same title`() = runTest {
        val events = flow {
            emit(LinkEvent.LibraryChanged(listOf(1L)))
            emit(LinkEvent.MangaChanged(1L))
            emit(LinkEvent.MangaChanged(2L))
            emit(LinkEvent.MangaChanged(2L))
            emit(LinkEvent.LibraryChanged(listOf(3L, 1L)))
            delay(100)
            emit(LinkEvent.MangaChanged(1L))
        }.conflateChanges(windowMs = 300).toList()

        events shouldBe listOf(
            LinkEvent.LibraryChanged(listOf(1L, 3L)),
            LinkEvent.MangaChanged(2L),
        )
    }

    @Test
    fun `other events pass through at once and later bursts are separate`() = runTest {
        val events = flow {
            emit(LinkEvent.MangaChanged(5L))
            emit(LinkEvent.CategoriesChanged)
            delay(1_000)
            emit(LinkEvent.MangaChanged(5L))
        }.conflateChanges(windowMs = 300).toList()

        events shouldBe listOf(
            LinkEvent.CategoriesChanged,
            LinkEvent.MangaChanged(5L),
            LinkEvent.MangaChanged(5L),
        )
    }

    @Test
    fun `an everything library event swallows the manga events`() = runTest {
        val events = flow {
            emit(LinkEvent.MangaChanged(7L))
            emit(LinkEvent.LibraryChanged(emptyList()))
            emit(LinkEvent.LibraryChanged(listOf(8L)))
        }.conflateChanges(windowMs = 300).toList()

        events shouldBe listOf(LinkEvent.LibraryChanged(emptyList()))
    }

    // endregion

    // region Search cache and memo

    @Test
    fun `search pages are cached for the TTL, per source, query and page`() {
        var now = 0L
        val cache = LinkSearchCache(ttlMs = 120_000, clock = { now })
        val page = LinkSearchCache.Page(manga = listOf(testManga(1)), hasNextPage = true)

        cache.put(sourceId = 1, query = "Spy", page = 1, value = page)

        cache.get(1, " spy ", 1) shouldBe page
        cache.get(2, "spy", 1) shouldBe null
        cache.get(1, "spy", 2) shouldBe null
        now = 119_999
        cache.get(1, "spy", 1) shouldBe page
        now = 120_000
        cache.get(1, "spy", 1) shouldBe null
    }

    @Test
    fun `the cache drops the oldest entries past its size`() {
        val cache = LinkSearchCache(maxEntries = 2, clock = { 0L })
        val page = LinkSearchCache.Page(emptyList(), false)
        cache.put(1, "a", 1, page)
        cache.put(2, "a", 1, page)
        cache.put(3, "a", 1, page)

        cache.get(1, "a", 1) shouldBe null
        cache.get(3, "a", 1) shouldBe page
    }

    @Test
    fun `the memo computes once within its TTL`() = runTest {
        var now = 0L
        var computed = 0
        val memo = TtlMemo<Long, Int>(ttlMs = 15_000, clock = { now })

        memo.getOrCompute(1L) { ++computed } shouldBe 1
        memo.getOrCompute(1L) { ++computed } shouldBe 1
        now = 15_000
        memo.getOrCompute(1L) { ++computed } shouldBe 2
        memo.remove(1L)
        memo.getOrCompute(1L) { ++computed } shouldBe 3
    }

    // endregion
}
// MIKO <--
