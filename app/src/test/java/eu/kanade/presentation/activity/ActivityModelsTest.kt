package eu.kanade.presentation.activity

import eu.kanade.presentation.journal.ReceiptCopy
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.journal.model.ActionEffect
import tachiyomi.domain.journal.model.ActionItem
import tachiyomi.domain.journal.model.ActionKind
import tachiyomi.domain.journal.model.ActionOrigin
import tachiyomi.domain.journal.model.ActionRecord
import tachiyomi.domain.journal.model.ActionState
import tachiyomi.domain.journal.model.CategoryRef
import tachiyomi.domain.journal.model.ChapterActionLabel
import tachiyomi.domain.journal.model.ChapterSnapshot
import tachiyomi.domain.journal.model.JournalCodec
import tachiyomi.domain.journal.model.MangaSnapshot
import tachiyomi.domain.journal.model.MigrationLabel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

/** MIKO — R1.3 Activity screen: day grouping, row copy per state and the detail mapping. */
class ActivityModelsTest {

    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 3)

    private fun millis(date: LocalDate, hour: Int, minute: Int = 0) =
        LocalDateTime.of(date, LocalTime.of(hour, minute)).toInstant(zone).toEpochMilli()

    private fun record(
        id: Long,
        kind: ActionKind = ActionKind.SET_CATEGORIES,
        createdAt: Long = millis(today, 12),
        itemCount: Int = 10,
        label: String? = "Action",
        state: ActionState = ActionState.APPLIED,
        reason: String? = null,
        revertedBy: Long? = null,
    ) = ActionRecord(id, kind, ActionOrigin.LIBRARY, createdAt, itemCount, label, state, reason, revertedBy)

    private fun item(id: Long, url: String, before: MangaSnapshot?, after: MangaSnapshot?) =
        ActionItem(
            id = id,
            actionId = 1L,
            mangaId = id,
            source = 1L,
            url = url,
            title = "Title $id",
            before = before,
            after = after,
        )

    private fun snapshot(favorite: Boolean, vararg categories: CategoryRef) =
        MangaSnapshot(favorite, dateAdded = 1L, categories = categories.toList(), chapterFlags = 0L)

    @Test
    fun `entries are grouped as today, yesterday and older dates, keeping their order`() {
        val entries = buildActivityEntries(
            listOf(
                record(5, createdAt = millis(today, 22, 24)),
                record(4, createdAt = millis(today, 0, 1)),
                record(3, createdAt = millis(today.minusDays(1), 23, 59)),
                record(2, createdAt = millis(today.minusDays(3), 10)),
                record(1, createdAt = millis(today.minusDays(3), 9)),
            ),
        )
        val groups = groupActivityByDay(entries, today, zone)
        groups.map { it.day } shouldContainExactly listOf(
            ActivityDay.Today,
            ActivityDay.Yesterday,
            ActivityDay.On(today.minusDays(3)),
        )
        groups.map { group -> group.entries.map { it.record.id } } shouldContainExactly
            listOf(listOf(5L, 4L), listOf(3L), listOf(2L, 1L))
    }

    @Test
    fun `rows reuse the snackbar copy`() {
        record(1).activityTitle() shouldBe ActivityTitle.Receipt(ReceiptCopy.Moved(10, "Action"))
        record(1, label = null).activityTitle() shouldBe ActivityTitle.Receipt(ReceiptCopy.CategoriesUpdated(10))
        record(1, kind = ActionKind.MOVE_CATEGORIES, itemCount = 1, label = "Later").activityTitle() shouldBe
            ActivityTitle.Receipt(ReceiptCopy.Moved(1, "Later"))
        record(1, kind = ActionKind.MOVE_CATEGORIES, label = null).activityTitle() shouldBe
            ActivityTitle.Receipt(ReceiptCopy.Moved(10, null))
        record(1, kind = ActionKind.ADD_TO_LIBRARY, itemCount = 15, label = "Reading").activityTitle() shouldBe
            ActivityTitle.Receipt(ReceiptCopy.Added(15, "Reading"))
        record(1, kind = ActionKind.REMOVE_FROM_LIBRARY, itemCount = 2, label = null).activityTitle() shouldBe
            ActivityTitle.Receipt(ReceiptCopy.Removed(2))
        record(1, kind = ActionKind.REVERT, itemCount = 8).activityTitle() shouldBe ActivityTitle.Undid(8)
        record(1, kind = ActionKind.MIGRATE, itemCount = 1).activityTitle() shouldBe ActivityTitle.Changed(1)
    }

    @Test
    fun `each state says why in text`() {
        record(1).activityStatus(null) shouldBe ActivityStatus.Undoable(emptySet())
        record(1, reason = "COVERS,DOWNLOADS").activityStatus(null) shouldBe
            ActivityStatus.Undoable(setOf(ActionEffect.COVERS, ActionEffect.DOWNLOADS))
        record(1, state = ActionState.REVERTED).activityStatus(10) shouldBe ActivityStatus.Undone
        record(1, state = ActionState.NOT_REVERSIBLE, reason = ActionEffect.RESTORE).activityStatus(null) shouldBe
            ActivityStatus.NotUndoable(ActionEffect.RESTORE)
        record(1, state = ActionState.NOT_REVERSIBLE).activityStatus(null) shouldBe ActivityStatus.NotUndoable(null)
    }

    @Test
    fun `a partial undo counts the titles that changed afterwards from the undo entry`() {
        val entries = buildActivityEntries(
            listOf(
                record(2, kind = ActionKind.REVERT, itemCount = 8, label = "Action"),
                record(1, state = ActionState.PARTIALLY_REVERTED, reason = "DOWNLOADS", revertedBy = 2),
            ),
        )
        // Batch K: the undo itself is not listed, only the entry it undid.
        entries.single().status shouldBe
            ActivityStatus.PartlyUndone(changedSince = 2, lost = setOf(ActionEffect.DOWNLOADS))
        // The undo entry was pruned: only the lost effects are known.
        record(1, state = ActionState.PARTIALLY_REVERTED, reason = "DOWNLOADS", revertedBy = 9)
            .activityStatus(null) shouldBe ActivityStatus.PartlyUndone(0, setOf(ActionEffect.DOWNLOADS))
    }

    @Test
    fun `detail maps every title to its before and after`() {
        val reading = CategoryRef(1, "Reading")
        val action = CategoryRef(2, "Action")
        val items = listOf(
            item(1, "/a", snapshot(true, reading), snapshot(true, action)),
            item(2, "/b", snapshot(false), snapshot(true, CategoryRef(0, ""))),
            item(3, "/c", null, snapshot(false, reading)),
        )
        val lines = buildDetailLines(items, revertItems = null)
        lines.map { Triple(it.before, it.after, it.leftAlone) } shouldContainExactly
            listOf(
                Triple(LibrarySide.InLibrary(listOf("Reading")), LibrarySide.InLibrary(listOf("Action")), false),
                Triple(LibrarySide.NotInLibrary, LibrarySide.InLibrary(emptyList()), false),
                Triple(LibrarySide.Unknown, LibrarySide.NotInLibrary, false),
            )
    }

    @Test
    fun `titles missing from the undo entry were left alone`() {
        val items = listOf(
            item(1, "/a", snapshot(true), snapshot(false)),
            item(2, "/b", snapshot(true), snapshot(false)),
        )
        val revert = listOf(item(10, "/a", snapshot(false), snapshot(true)))
        buildDetailLines(items, revert).map { it.leftAlone } shouldContainExactly listOf(false, true)
    }

    // --- F-19: migration entries ---------------------------------------------------------------

    @Test
    fun `a migration reads as migrated to its target and can't be undone`() {
        val label = JournalCodec.encodeMigration(MigrationLabel(to = "MangaDex", from = "Asura Scans"))
        val entry = buildActivityEntries(
            listOf(
                record(1, kind = ActionKind.MIGRATE, itemCount = 1, label = label, state = ActionState.NOT_REVERSIBLE),
            ),
        ).single()

        entry.title shouldBe ActivityTitle.Migrated(count = 1, to = "MangaDex", from = "Asura Scans")
        entry.status shouldBe ActivityStatus.NotUndoable(null)
    }

    @Test
    fun `a migration with an unreadable label falls back to the generic title`() {
        val entry = buildActivityEntries(listOf(record(1, kind = ActionKind.MIGRATE, label = "not json"))).single()

        entry.title shouldBe ActivityTitle.Changed(10)
    }

    @Test
    fun `a migration's detail reads source to source`() {
        val lines = buildDetailLines(
            items = listOf(item(1, "/a", snapshot(true), snapshot(true))),
            revertItems = null,
            migration = MigrationLabel(to = "MangaDex", from = null),
        )

        lines.single().before shouldBe LibrarySide.Source(null)
        lines.single().after shouldBe LibrarySide.Source("MangaDex")
    }

    // --- batch G: what the supporting line names (mockup 02) ---------------------------------

    @Test
    fun `one title is named by its title`() {
        val items = listOf(item(1, "/a", snapshot(false), snapshot(true, CategoryRef(3, "Action"))))
        activitySubject(record(1, kind = ActionKind.ADD_TO_LIBRARY, itemCount = 1), items) shouldBe
            ActivitySubject.Title("Title 1")
    }

    @Test
    fun `titles moved out of one category name it`() {
        val reading = CategoryRef(1, "Reading")
        val action = CategoryRef(3, "Action")
        val items = listOf(
            item(1, "/a", snapshot(true, reading), snapshot(true, action)),
            item(2, "/b", snapshot(true, reading), snapshot(true, action)),
        )
        activitySubject(record(1, kind = ActionKind.MOVE_CATEGORIES), items) shouldBe
            ActivitySubject.FromCategory("Reading")
    }

    @Test
    fun `batch H one moved title names the category it left, the default one included`() {
        val items = listOf(
            item(1, "/a", snapshot(true, CategoryRef(1, "Reading")), snapshot(true, CategoryRef(3, "QA"))),
        )
        activitySubject(record(1, kind = ActionKind.MOVE_CATEGORIES, itemCount = 1), items) shouldBe
            ActivitySubject.FromCategory("Reading")
        val fromDefault = listOf(item(1, "/a", snapshot(true), snapshot(true, CategoryRef(3, "QA"))))
        activitySubject(record(1, kind = ActionKind.MOVE_CATEGORIES, itemCount = 1), fromDefault) shouldBe
            ActivitySubject.FromCategory(null)
    }

    @Test
    fun `titles from mixed categories fall back to the screen`() {
        val items = listOf(
            item(1, "/a", snapshot(true, CategoryRef(1, "Reading")), snapshot(true)),
            item(2, "/b", snapshot(true, CategoryRef(2, "Later")), snapshot(true)),
        )
        activitySubject(record(1, kind = ActionKind.SET_CATEGORIES), items) shouldBe ActivitySubject.None
    }

    @Test
    fun `titles added from one catalogue name the source`() {
        val items = listOf(
            item(1, "/a", snapshot(false), snapshot(true)),
            item(2, "/b", snapshot(false), snapshot(true)),
        )
        val added = record(1, kind = ActionKind.ADD_TO_LIBRARY, itemCount = 2, label = null)
            .copy(origin = ActionOrigin.CATALOG)
        activitySubject(added, items) shouldBe ActivitySubject.FromSource(1L)
        activitySubject(added.copy(origin = ActionOrigin.LIBRARY), items) shouldBe ActivitySubject.None
    }

    private fun chapter(id: Long, url: String, read: Boolean, bookmark: Boolean = false) = ChapterSnapshot(
        chapterId = id,
        chapterUrl = url,
        name = "Chapter 12",
        chapterNumber = 12.0,
        read = read,
        bookmark = bookmark,
        lastPageRead = 0L,
    )

    private fun chapterItem(id: Long, before: ChapterSnapshot, after: ChapterSnapshot) = ActionItem(
        id = id,
        actionId = 1L,
        mangaId = 1L,
        source = 1L,
        url = "/manga",
        title = "Manga",
        before = null,
        after = null,
        chapterBefore = before,
        chapterAfter = after,
    )

    @Test
    fun `chapter entries read as chapters marked`() {
        record(1, kind = ActionKind.SET_READ, itemCount = 8, label = ChapterActionLabel.READ).activityTitle() shouldBe
            ActivityTitle.Receipt(ReceiptCopy.ChaptersChanged(8, ChapterActionLabel.READ))
    }

    @Test
    fun `chapter detail shows the chapter and what changed, matched by chapter url`() {
        val items = listOf(
            chapterItem(1, chapter(5, "/c12", read = false), chapter(5, "/c12", read = true)),
            chapterItem(2, chapter(6, "/c13", read = false), chapter(6, "/c13", read = true)),
            chapterItem(
                3,
                chapter(7, "/c14", read = true, bookmark = false),
                chapter(7, "/c14", read = true, bookmark = true),
            ),
        )
        val revert = listOf(chapterItem(10, chapter(5, "/c12", read = true), chapter(5, "/c12", read = false)))
        val lines = buildDetailLines(items, revert)

        lines[0].chapter shouldBe ChapterLabel(12.0, "Chapter 12")
        lines[0].before shouldBe LibrarySide.ChapterRead(false)
        lines[0].after shouldBe LibrarySide.ChapterRead(true)
        lines.map { it.leftAlone } shouldContainExactly listOf(false, true, true)
        lines[2].before shouldBe LibrarySide.ChapterBookmark(false)
        lines[2].after shouldBe LibrarySide.ChapterBookmark(true)
    }
}
