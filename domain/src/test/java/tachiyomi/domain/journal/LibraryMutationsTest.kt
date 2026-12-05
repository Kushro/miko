package tachiyomi.domain.journal

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.journal.interactor.LibraryMutations
import tachiyomi.domain.journal.model.ActionEffect
import tachiyomi.domain.journal.model.ActionKind
import tachiyomi.domain.journal.model.ActionOrigin
import tachiyomi.domain.journal.model.ActionState
import tachiyomi.domain.journal.model.CategoryAssignment
import tachiyomi.domain.journal.model.JournalCodec
import tachiyomi.domain.journal.model.MigrationEntry
import tachiyomi.domain.journal.model.MigrationLabel
import tachiyomi.domain.journal.model.RevertResult

/**
 * MIKO — R1.1/R1.2: one transaction per action, the "before" read inside it, and undo that
 * restores each title exactly or leaves it alone.
 */
class LibraryMutationsTest {

    private lateinit var db: FakeLibraryMutationRepository
    private lateinit var journal: ActionJournalImpl
    private lateinit var mutations: LibraryMutations
    private var now = NOW

    @BeforeEach
    fun beforeEach() {
        now = NOW
        db = FakeLibraryMutationRepository()
        db.categories += mapOf(1L to "Reading", 2L to "Later", 3L to "Action")
        journal = ActionJournalImpl(db) { now }
        mutations = LibraryMutations(db, journal, { DEFAULT_FLAGS or (it and KEEP_BIT) }) { now }
    }

    // --- Round trips, one per action kind --------------------------------------------------------

    @Test
    fun `add then undo restores favorite, dateAdded, chapter flags and the orphan category rows`() = runTest {
        db.addManga(10, "A", chapterFlags = 0x7L or KEEP_BIT, categoryIds = listOf(2))

        val receipt = add(listOf(10), to = listOf(1))

        receipt.applied shouldBe 1
        receipt.labelArg shouldBe "Reading"
        db.mangas.getValue(10).favorite shouldBe true
        db.mangas.getValue(10).dateAdded shouldBe NOW
        db.mangas.getValue(10).chapterFlags shouldBe (DEFAULT_FLAGS or KEEP_BIT)
        // Replaced, not merged: what the sheet showed is what stays.
        db.categoriesOf(10) shouldContainExactly listOf(1L)

        journal.revert(receipt.actionId) shouldBe RevertResult.Done(1)

        db.mangas.getValue(10).favorite shouldBe false
        db.mangas.getValue(10).dateAdded shouldBe 0L
        db.mangas.getValue(10).chapterFlags shouldBe (0x7L or KEEP_BIT)
        db.categoriesOf(10) shouldContainExactly listOf(2L)
        db.actions.getValue(receipt.actionId).state shouldBe ActionState.REVERTED
    }

    @Test
    fun `remove then undo restores favorite, the original dateAdded and categories`() = runTest {
        db.addManga(10, "A", favorite = true, dateAdded = 123L, categoryIds = listOf(1, 2))
        db.addManga(11, "B", favorite = true, dateAdded = 456L)

        val receipt = mutations.removeFromLibrary(listOf(10, 11), ActionOrigin.LIBRARY)

        receipt.applied shouldBe 2
        db.mangas.getValue(10).favorite shouldBe false
        db.mangas.getValue(10).dateAdded shouldBe 0L
        // Category rows are kept, as the inherited removal does.
        db.categoriesOf(10) shouldContainExactly listOf(1L, 2L)

        journal.revert(receipt.actionId) shouldBe RevertResult.Done(2)

        db.mangas.getValue(10).favorite shouldBe true
        db.mangas.getValue(10).dateAdded shouldBe 123L
        db.mangas.getValue(11).dateAdded shouldBe 456L
        db.categoriesOf(10) shouldContainExactly listOf(1L, 2L)
        db.categoriesOf(11).shouldBeEmpty()
    }

    @Test
    fun `move then undo restores the exact previous category set of every title`() = runTest {
        db.addManga(10, "A", favorite = true, categoryIds = listOf(1))
        db.addManga(11, "B", favorite = true, categoryIds = listOf(1, 2))
        db.addManga(12, "C", favorite = true)

        val receipt = mutations.setCategories(
            listOf(10, 11, 12),
            CategoryAssignment.Delta(add = listOf(3), remove = listOf(1, 2)),
            ActionOrigin.LIBRARY,
        )

        receipt.kind shouldBe ActionKind.SET_CATEGORIES
        receipt.applied shouldBe 3
        receipt.labelArg shouldBe "Action"
        listOf(10L, 11L, 12L).forEach { db.categoriesOf(it) shouldContainExactly listOf(3L) }

        journal.revert(receipt.actionId) shouldBe RevertResult.Done(3)

        db.categoriesOf(10) shouldContainExactly listOf(1L)
        db.categoriesOf(11) shouldContainExactly listOf(1L, 2L)
        db.categoriesOf(12).shouldBeEmpty()
    }

    @Test
    fun `move to names the target whatever set each title ends in`() = runTest {
        // 2.3.6 case 1: from the "Reading" tab, a title also in "Action" keeps "Action".
        db.addManga(10, "A", favorite = true, categoryIds = listOf(1, 3))
        db.addManga(11, "B", favorite = true, categoryIds = listOf(1))

        val moved = mutations.moveToCategory(
            listOf(10, 11),
            CategoryAssignment.Delta(add = listOf(2), remove = listOf(1)),
            targetCategoryId = 2,
            origin = ActionOrigin.LIBRARY,
        )

        moved.kind shouldBe ActionKind.MOVE_CATEGORIES
        moved.applied shouldBe 2
        moved.labelArg shouldBe "Later"
        db.actions.getValue(moved.actionId).labelArg shouldBe "Later"
        db.categoriesOf(10) shouldContainExactly listOf(2L, 3L)

        journal.revert(moved.actionId) shouldBe RevertResult.Done(2)
        db.categoriesOf(10) shouldContainExactly listOf(1L, 3L)
        db.categoriesOf(11) shouldContainExactly listOf(1L)
    }

    @Test
    fun `move to default stores no label and still names the move`() = runTest {
        // 2.3.6 case 3: to "Default" from "Reading"; the title keeps "Action".
        db.addManga(10, "A", favorite = true, categoryIds = listOf(1, 3))

        val moved = mutations.moveToCategory(
            listOf(10),
            CategoryAssignment.Delta(add = emptyList(), remove = listOf(1)),
            targetCategoryId = 0,
            origin = ActionOrigin.LIBRARY,
        )

        moved.kind shouldBe ActionKind.MOVE_CATEGORIES
        moved.applied shouldBe 1
        moved.labelArg shouldBe null
        db.categoriesOf(10) shouldContainExactly listOf(3L)
    }

    // MIKO --> annex Request 1
    @Test
    fun `an add to the same several categories names all of them`() = runTest {
        db.addManga(10, "A")
        db.addManga(11, "B")

        val receipt = add(listOf(10, 11), to = listOf(3, 1))

        JournalCodec.decodeCategoryList(receipt.labelArg!!) shouldContainExactly listOf("Reading", "Action")
        db.actions.getValue(receipt.actionId).labelArg shouldBe receipt.labelArg
    }

    @Test
    fun `an add whose titles end in different categories has no label`() = runTest {
        db.addManga(10, "A", chapterFlags = 0L, categoryIds = listOf(2))
        db.addManga(11, "B")

        val receipt = mutations.addToLibrary(
            listOf(10, 11),
            CategoryAssignment.Delta(add = listOf(1), remove = emptyList()),
            ActionOrigin.CATALOG,
        )

        receipt.labelArg shouldBe null
    }

    @Test
    fun `a single-name label decodes to itself`() {
        JournalCodec.decodeCategoryList("Reading") shouldContainExactly listOf("Reading")
        JournalCodec.decodeCategoryList(JournalCodec.encodeCategoryList(listOf("A", "B"))) shouldContainExactly
            listOf("A", "B")
    }
    // MIKO <--

    @Test
    fun `undo is itself an entry that can be undone`() = runTest {
        db.addManga(10, "A", favorite = true, categoryIds = listOf(1))
        val moved = move(listOf(10), to = listOf(3))

        journal.revert(moved.actionId)
        val revertId = db.actions.getValue(moved.actionId).revertedBy!!
        db.actions.getValue(revertId).kind shouldBe ActionKind.REVERT

        journal.revert(revertId) shouldBe RevertResult.Done(1)
        db.categoriesOf(10) shouldContainExactly listOf(3L)
    }

    // --- Batch semantics -------------------------------------------------------------------------

    @Test
    fun `an action of N titles is one transaction and one entry with N items`() = runTest {
        (1L..20L).forEach { db.addManga(it, "T$it") }

        add((1L..20L).toList(), to = listOf(1))

        db.log.count { it == "BEGIN" } shouldBe 1
        db.log.count { it == "readStates" } shouldBe 1
        db.actions.size shouldBe 1
        db.items.size shouldBe 20
    }

    @Test
    fun `add skips titles already in the library and reports them`() = runTest {
        db.addManga(10, "A")
        db.addManga(11, "B", favorite = true, dateAdded = 5L, categoryIds = listOf(2))

        val receipt = add(listOf(10, 11), to = listOf(1))

        receipt.applied shouldBe 1
        receipt.skipped shouldBe 1
        db.categoriesOf(11) shouldContainExactly listOf(2L)
        db.mangas.getValue(11).dateAdded shouldBe 5L
    }

    @Test
    fun `a failure in the middle of a batch commits nothing`() = runTest {
        (1L..3L).forEach { db.addManga(it, "T$it", categoryIds = listOf(2)) }
        db.failOnWrite = 2

        shouldThrow<IllegalStateException> {
            add(listOf(1, 2, 3), to = listOf(1))
        }

        db.log.last() shouldBe "ROLLBACK"
        (1L..3L).forEach {
            db.mangas.getValue(it).favorite shouldBe false
            db.categoriesOf(it) shouldContainExactly listOf(2L)
        }
        db.actions.size shouldBe 0
        db.items.shouldBeEmpty()
    }

    @Test
    fun `the before snapshot is read inside the transaction, not taken from a stale list`() = runTest {
        db.addManga(10, "A", favorite = true, categoryIds = listOf(1))
        // The screen drew [1]; a sync then moved the title to [2] before the tap.
        db.mangaCategories[10] = mutableListOf(2)

        val receipt = move(listOf(10), to = listOf(3))

        db.items.single().before!!.categories.map { it.id } shouldContainExactly listOf(2L)
        val begin = db.log.indexOf("BEGIN")
        val read = db.log.indexOf("readStates")
        val write = db.log.indexOf("replaceCategories")
        val commit = db.log.indexOf("COMMIT")
        (begin < read && read < write && write < commit) shouldBe true
        db.log.indexOf("insertItems") shouldBe commit - 1

        journal.revert(receipt.actionId)
        db.categoriesOf(10) shouldContainExactly listOf(2L)
    }

    @Test
    fun `category 0 is never stored, snapshotted or restored`() = runTest {
        // libraryView reports an uncategorised title as [0]; even a raw 0 row must not leak.
        db.addManga(10, "A", categoryIds = listOf(0))
        db.addManga(11, "B", favorite = true, categoryIds = listOf(0, 1))

        val added = add(listOf(10), to = listOf(0L, 1L))
        val moved = mutations.setCategories(
            listOf(11),
            CategoryAssignment.Delta(add = listOf(0L, 2L), remove = listOf(1L)),
            ActionOrigin.LIBRARY,
        )
        journal.revert(moved.actionId)
        journal.revert(added.actionId)

        db.categoryWrites.flatten().contains(0L) shouldBe false
        db.items.flatMap { it.before!!.categories + it.after!!.categories }.any { it.id == 0L } shouldBe false
        // Undoing the add of an uncategorised title inserts no rows.
        db.categoriesOf(10).shouldBeEmpty()
    }

    @Test
    fun `categories that no longer exist are dropped instead of failing the batch`() = runTest {
        db.addManga(10, "A")

        val receipt = add(listOf(10), to = listOf(1L, 99L))

        receipt.applied shouldBe 1
        db.categoriesOf(10) shouldContainExactly listOf(1L)
    }

    // --- Undo conflicts --------------------------------------------------------------------------

    @Test
    fun `undo never overwrites a later manual edit and reports it`() = runTest {
        db.addManga(10, "A", favorite = true, categoryIds = listOf(1))
        db.addManga(11, "B", favorite = true, categoryIds = listOf(1))
        db.addManga(12, "C", favorite = true, categoryIds = listOf(1))
        val moved = move(listOf(10, 11, 12), to = listOf(3))
        // The user moves B again by hand.
        move(listOf(11), to = listOf(2))

        val result = journal.revert(moved.actionId)

        result shouldBe RevertResult.Partial(reverted = 2, total = 3, conflicted = listOf("B"))
        db.categoriesOf(10) shouldContainExactly listOf(1L)
        db.categoriesOf(11) shouldContainExactly listOf(2L)
        db.actions.getValue(moved.actionId).state shouldBe ActionState.PARTIALLY_REVERTED
    }

    @Test
    fun `a previous category that was deleted, or whose id was reused, is a conflict`() = runTest {
        db.addManga(10, "A", favorite = true, categoryIds = listOf(2))
        val moved = move(listOf(10), to = listOf(3))
        // "Later" is deleted and a new category inherits its id.
        db.categories[2L] = "Finished"

        val result = journal.revert(moved.actionId)

        result.shouldBeInstanceOf<RevertResult.Partial>().reverted shouldBe 0
        db.categoriesOf(10) shouldContainExactly listOf(3L)
        db.actions.getValue(moved.actionId).state shouldBe ActionState.APPLIED
    }

    @Test
    fun `a reused manga id never touches the new title`() = runTest {
        db.addManga(10, "A", url = "/a", categoryIds = listOf(2))
        val added = add(listOf(10), to = listOf(1))
        // "Clear database" drops A; SQLite hands id 10 to another title with the same state.
        db.mangas.remove(10)
        db.addManga(
            10,
            "Z",
            url = "/z",
            favorite = true,
            dateAdded = NOW,
            chapterFlags = DEFAULT_FLAGS,
            categoryIds = listOf(1),
        )

        val result = journal.revert(added.actionId)

        result shouldBe RevertResult.Partial(reverted = 0, total = 1, conflicted = listOf("A"))
        db.mangas.getValue(10).favorite shouldBe true
        db.categoriesOf(10) shouldContainExactly listOf(1L)
    }

    @Test
    fun `a title that moved to another id is found again by source and url`() = runTest {
        db.addManga(10, "A", url = "/a", favorite = true, categoryIds = listOf(1))
        val moved = move(listOf(10), to = listOf(3))
        val row = db.mangas.remove(10)!!
        db.mangas[42] = row
        db.mangaCategories[42] = db.mangaCategories.remove(10)!!

        journal.revert(moved.actionId) shouldBe RevertResult.Done(1)
        db.categoriesOf(42) shouldContainExactly listOf(1L)
    }

    @Test
    fun `entries before a restore cannot be undone`() = runTest {
        db.addManga(10, "A", favorite = true, categoryIds = listOf(1))
        val moved = move(listOf(10), to = listOf(3))

        journal.invalidateBefore(NOW, ActionEffect.RESTORE)

        journal.revert(moved.actionId) shouldBe RevertResult.NotReversible(ActionEffect.RESTORE)
        db.categoriesOf(10) shouldContainExactly listOf(3L)
    }

    @Test
    fun `effects that cannot come back leave the entry partially reverted`() = runTest {
        db.addManga(10, "A", favorite = true, dateAdded = 9L)
        val remove = mutations.removeFromLibrary(listOf(10), ActionOrigin.LIBRARY, setOf(ActionEffect.COVERS))

        remove.notUndoable shouldContainExactly setOf(ActionEffect.COVERS)
        journal.revert(remove.actionId) shouldBe RevertResult.Done(1)
        db.actions.getValue(remove.actionId).state shouldBe ActionState.PARTIALLY_REVERTED
        journal.revert(remove.actionId) shouldBe RevertResult.NothingToRevert
    }

    // --- Retention -------------------------------------------------------------------------------

    @Test
    fun `the journal keeps at most 100 entries and none older than 14 days`() = runTest {
        db.addManga(10, "A", favorite = true)
        repeat(130) { index ->
            now = NOW + index * 60_000L
            val target = if (index % 2 == 0) 1L else 2L
            move(listOf(10), to = listOf(target))
        }
        db.actions.size shouldBe 100
        db.pruneCalls.last() shouldBe ((now - ActionJournalConfig.MAX_AGE_MILLIS) to 100L)
        // Pruning runs after the mutation committed, in its own call.
        db.log.lastIndexOf("PRUNE") shouldBe db.log.lastIndexOf("COMMIT") + 1

        now += ActionJournalConfig.MAX_AGE_MILLIS + 1
        move(listOf(10), to = listOf(3))
        db.actions.size shouldBe 1
        db.items.size shouldBe 1
    }

    @Test
    fun `nothing changed means no entry and no receipt`() = runTest {
        db.addManga(10, "A", favorite = true, categoryIds = listOf(1))

        val receipt = move(listOf(10), to = listOf(1))

        receipt.applied shouldBe 0
        receipt.reversible shouldBe false
        db.actions.size shouldBe 0
    }

    // --- F-19: migration entries -----------------------------------------------------------------

    @Test
    fun `a migration is recorded as one entry that can't be undone`() = runTest {
        db.addManga(10, "A", favorite = false, dateAdded = 0L, categoryIds = listOf(1), source = 1L)
        db.addManga(20, "A", favorite = true, dateAdded = 123L, categoryIds = listOf(1), source = 2L)

        journal.recordMigration(
            MigrationEntry(
                fromMangaId = 10,
                toMangaId = 20,
                fromSource = "Asura Scans",
                toSource = "MangaDex",
                wasFavorite = true,
                dateAdded = 123L,
            ),
        )

        val action = db.actions.values.single()
        action.kind shouldBe ActionKind.MIGRATE
        action.origin shouldBe ActionOrigin.MIGRATION
        action.state shouldBe ActionState.NOT_REVERSIBLE
        action.itemCount shouldBe 1
        JournalCodec.decodeMigration(action.labelArg) shouldBe MigrationLabel("MangaDex", "Asura Scans")
        val item = db.items.single()
        item.mangaId shouldBe 20L
        item.source shouldBe 2L
        item.before?.favorite shouldBe true
        journal.revert(action.id).shouldBeInstanceOf<RevertResult.NotReversible>()
    }

    @Test
    fun `a migration to a title that is gone records nothing and does not throw`() = runTest {
        journal.recordMigration(
            MigrationEntry(
                fromMangaId = 10,
                toMangaId = 20,
                fromSource = null,
                toSource = "MangaDex",
                wasFavorite = true,
                dateAdded = 0L,
            ),
        )

        db.actions.size shouldBe 0
    }

    private suspend fun add(ids: List<Long>, to: List<Long>) =
        mutations.addToLibrary(ids, CategoryAssignment.Replace(to), ActionOrigin.CATALOG)

    private suspend fun move(ids: List<Long>, to: List<Long>) =
        mutations.setCategories(ids, CategoryAssignment.Replace(to), ActionOrigin.LIBRARY)

    private companion object {
        const val NOW = 1_700_000_000_000L
        const val DEFAULT_FLAGS = 0x100L
        const val KEEP_BIT = 0x00200000L
    }
}
