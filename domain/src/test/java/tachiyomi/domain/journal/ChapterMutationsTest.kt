package tachiyomi.domain.journal

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.journal.interactor.ChapterMutations
import tachiyomi.domain.journal.model.ActionEffect
import tachiyomi.domain.journal.model.ActionKind
import tachiyomi.domain.journal.model.ActionOrigin
import tachiyomi.domain.journal.model.ActionState
import tachiyomi.domain.journal.model.ChapterActionLabel
import tachiyomi.domain.journal.model.ChapterSnapshot
import tachiyomi.domain.journal.model.JournalCodec
import tachiyomi.domain.journal.model.MangaSnapshot
import tachiyomi.domain.journal.model.RevertResult

/**
 * MIKO — chapter read / unread / bookmark entries (proposal 2.2.8, criterion 3): one transaction
 * around the unchanged interactor, nothing recorded when it fails, undo chapter by chapter.
 */
class ChapterMutationsTest {

    private lateinit var db: FakeLibraryMutationRepository
    private lateinit var journal: ActionJournalImpl
    private lateinit var mutations: ChapterMutations

    @BeforeEach
    fun beforeEach() {
        db = FakeLibraryMutationRepository()
        db.addManga(10, "A", favorite = true)
        db.addChapter(100, mangaId = 10, number = 1.0)
        db.addChapter(101, mangaId = 10, number = 2.0, lastPageRead = 7L)
        db.addChapter(102, mangaId = 10, number = 3.0, read = true)
        journal = ActionJournalImpl(db) { NOW }
        mutations = ChapterMutations(db, journal) { NOW }
    }

    /** Stands in for `SetReadStatus`: the same rule (unread clears the last page read). */
    private fun markRead(ids: List<Long>, read: Boolean) {
        db.log += "WRITE"
        ids.forEach { id ->
            val chapter = db.chapters.getValue(id)
            chapter.read = read
            if (!read) chapter.lastPageRead = 0L
        }
    }

    private suspend fun setRead(ids: List<Long>, read: Boolean, effects: Set<String> = emptySet()) = mutations.record(
        chapterIds = ids,
        kind = ActionKind.SET_READ,
        label = if (read) ChapterActionLabel.READ else ChapterActionLabel.UNREAD,
        origin = ActionOrigin.DETAILS,
        effects = effects,
    ) { markRead(ids, read) }

    @Test
    fun `mark read then undo restores read and the last page read`() = runTest {
        val receipt = setRead(listOf(100, 101, 102), read = true)

        // Chapter 3 was already read: not an item, reported as skipped.
        receipt.applied shouldBe 2
        receipt.skipped shouldBe 1
        receipt.labelArg shouldBe ChapterActionLabel.READ
        // Read before, interactor outside any transaction, then re-read and journal in one transaction.
        db.log shouldContainExactly listOf(
            "BEGIN", "readChapterStates", "COMMIT",
            "WRITE",
            "BEGIN", "readChapterStates", "insertAction", "insertChapterItems", "COMMIT",
            "PRUNE",
        )

        journal.revert(receipt.actionId) shouldBe RevertResult.Done(2)

        db.chapters.getValue(100).read shouldBe false
        db.chapters.getValue(101).read shouldBe false
        db.chapters.getValue(101).lastPageRead shouldBe 7L
        db.chapters.getValue(102).read shouldBe true
        db.actions.getValue(receipt.actionId).state shouldBe ActionState.REVERTED
    }

    @Test
    fun `mark unread then undo restores read`() = runTest {
        val receipt = setRead(listOf(102), read = false)

        receipt.applied shouldBe 1
        db.chapters.getValue(102).read shouldBe false

        journal.revert(receipt.actionId) shouldBe RevertResult.Done(1)
        db.chapters.getValue(102).read shouldBe true
    }

    @Test
    fun `bookmark then undo removes the bookmark`() = runTest {
        val receipt = mutations.record(
            chapterIds = listOf(100, 101),
            kind = ActionKind.SET_BOOKMARK,
            label = ChapterActionLabel.BOOKMARKED,
            origin = ActionOrigin.UPDATES,
        ) { listOf(100L, 101L).forEach { db.chapters.getValue(it).bookmark = true } }

        receipt.applied shouldBe 2
        journal.revert(receipt.actionId) shouldBe RevertResult.Done(2)
        db.chapters.getValue(100).bookmark shouldBe false
        db.chapters.getValue(101).bookmark shouldBe false
    }

    @Test
    fun `an interactor error journals nothing`() = runTest {
        shouldThrow<IllegalStateException> {
            mutations.record(
                chapterIds = listOf(100, 101),
                kind = ActionKind.SET_READ,
                label = ChapterActionLabel.READ,
                origin = ActionOrigin.DETAILS,
            ) {
                error("SetReadStatus failed")
            }
        }

        db.actions.values.shouldBeEmpty()
        db.items.shouldBeEmpty()
        db.chapters.getValue(100).read shouldBe false
        // Only the "before" read ran; the journal transaction never started.
        db.log shouldContainExactly listOf("BEGIN", "readChapterStates", "COMMIT")
    }

    @Test
    fun `the re-read decides which chapters changed`() = runTest {
        // The interactor only manages one of the two (e.g. the other was read meanwhile elsewhere
        // and came back to the same state): only the changed chapter becomes an item.
        val receipt = mutations.record(
            chapterIds = listOf(100, 101),
            kind = ActionKind.SET_READ,
            label = ChapterActionLabel.READ,
            origin = ActionOrigin.DETAILS,
        ) { db.chapters.getValue(100).read = true }

        receipt.applied shouldBe 1
        receipt.skipped shouldBe 1
        db.items.single().chapterAfter?.chapterId shouldBe 100L
    }

    @Test
    fun `undo leaves a chapter changed since alone`() = runTest {
        val receipt = setRead(listOf(100, 101), read = true)
        // Read again in the reader after the action: last page read moved on.
        db.chapters.getValue(101).lastPageRead = 20L

        val result = journal.revert(receipt.actionId)

        result.shouldBeInstanceOf<RevertResult.Partial>()
        result.reverted shouldBe 1
        result.total shouldBe 2
        db.chapters.getValue(100).read shouldBe false
        db.chapters.getValue(101).read shouldBe true
        db.chapters.getValue(101).lastPageRead shouldBe 20L
        db.actions.getValue(receipt.actionId).state shouldBe ActionState.PARTIALLY_REVERTED
    }

    @Test
    fun `deleted downloads make the undo partial`() = runTest {
        val receipt = setRead(listOf(100), read = true, effects = setOf(ActionEffect.DOWNLOADS))

        receipt.notUndoable shouldBe setOf(ActionEffect.DOWNLOADS)
        journal.revert(receipt.actionId) shouldBe RevertResult.Done(1)
        db.chapters.getValue(100).read shouldBe false
        db.actions.getValue(receipt.actionId).state shouldBe ActionState.PARTIALLY_REVERTED
    }

    @Test
    fun `a reused chapter id is matched by title and chapter url, not by id`() = runTest {
        val receipt = setRead(listOf(100), read = true)
        // Chapter 100 is deleted and its id reused by another chapter; the original comes back as 200.
        val original = db.chapters.remove(100)!!
        db.addChapter(100, mangaId = 10, number = 9.0, read = true)
        db.chapters[200] = original

        journal.revert(receipt.actionId) shouldBe RevertResult.Done(1)

        db.chapters.getValue(200).read shouldBe false
        db.chapters.getValue(100).read shouldBe true
    }

    @Test
    fun `nothing changed records nothing`() = runTest {
        val receipt = setRead(listOf(102), read = true)

        receipt.applied shouldBe 0
        db.actions.values.shouldBeEmpty()
    }

    @Test
    fun `chapter and title payloads are told apart`() {
        val chapter = ChapterSnapshot(
            chapterId = 1L,
            chapterUrl = "/c1",
            name = "Chapter 1",
            chapterNumber = 1.0,
            read = true,
            bookmark = false,
            lastPageRead = 0L,
        )
        val encodedChapter = JournalCodec.encodeChapter(chapter)
        JournalCodec.decodeChapter(encodedChapter) shouldBe chapter
        JournalCodec.decode(encodedChapter) shouldBe null

        val encodedTitle = JournalCodec.encode(MangaSnapshot(true, 1L, emptyList(), 0L))
        JournalCodec.decodeChapter(encodedTitle) shouldBe null
    }

    private companion object {
        const val NOW = 1_700_000_000_000L
    }
}
