package eu.kanade.presentation.activity

import androidx.compose.runtime.Immutable
import eu.kanade.presentation.journal.ReceiptCopy
import tachiyomi.domain.journal.model.ActionEffect
import tachiyomi.domain.journal.model.ActionItem
import tachiyomi.domain.journal.model.ActionKind
import tachiyomi.domain.journal.model.ActionOrigin
import tachiyomi.domain.journal.model.ActionRecord
import tachiyomi.domain.journal.model.ActionState
import tachiyomi.domain.journal.model.JournalCodec
import tachiyomi.domain.journal.model.MangaSnapshot
import tachiyomi.domain.journal.model.MigrationLabel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// MIKO — what the Activity screen (R1.3) shows for the action journal, independent of Android
// resources so the grouping, the row copy per state and the detail mapping are unit-tested.
// See docs/features/library/en.md ("Activity screen").

/** Header of a "Recent" group. */
sealed interface ActivityDay {
    data object Today : ActivityDay
    data object Yesterday : ActivityDay
    data class On(val date: LocalDate) : ActivityDay
}

@Immutable
data class ActivityDayGroup(val day: ActivityDay, val entries: List<ActivityEntry>)

/** One row: the journal header plus what its title and state say. */
@Immutable
data class ActivityEntry(
    val record: ActionRecord,
    val title: ActivityTitle,
    val status: ActivityStatus,
    /** Batch G: what the supporting line names (mockup 02); [ActivitySubject.None] until loaded. */
    val subject: ActivitySubject = ActivitySubject.None,
)

/**
 * Batch G (mockup 02): what the row's supporting line names instead of the screen it came from:
 * "Overgeared · 22:07" for one title, "Desde Leyendo · 22:24" for titles moved out of one
 * category, "Catálogo de Asura Scans · 22:14" for titles added from one catalogue.
 */
sealed interface ActivitySubject {
    /** One title (or chapters of one title). */
    data class Title(val name: String) : ActivitySubject

    /** Every title sat in this one category before the change; null is the default category. */
    data class FromCategory(val name: String?) : ActivitySubject

    /** Every title was added from this source's catalogue or feed. */
    data class FromSource(val sourceId: Long) : ActivitySubject

    /** Nothing in common: the line names the screen ([ActionRecord.origin]). */
    data object None : ActivitySubject
}

/** Batch G: the [ActivitySubject] of an entry from its items (pure; see [ActivitySubject]). */
fun activitySubject(record: ActionRecord, items: List<ActionItem>): ActivitySubject {
    if (record.kind == ActionKind.MIGRATE || items.isEmpty()) return ActivitySubject.None
    val titles = items.distinctBy { it.source to it.url }
    // Batch H (mockup 02): a move names where the titles came from ("Desde Leyendo"), also for
    // one title and for the default category, before falling back to the title's name.
    if (record.kind == ActionKind.SET_CATEGORIES || record.kind == ActionKind.MOVE_CATEGORIES) {
        val before = titles.map { it.before?.normalized()?.categories.orEmpty() }.distinct().singleOrNull()
        if (before != null && before.size <= 1) return ActivitySubject.FromCategory(before.singleOrNull()?.name)
    }
    if (titles.size == 1) return ActivitySubject.Title(titles.first().title)
    return when (record.kind) {
        ActionKind.ADD_TO_LIBRARY -> {
            val fromCatalog = record.origin == ActionOrigin.CATALOG || record.origin == ActionOrigin.SOURCE_FEED
            val source = titles.map { it.source }.distinct().singleOrNull()
            if (fromCatalog && source != null) ActivitySubject.FromSource(source) else ActivitySubject.None
        }
        else -> ActivitySubject.None
    }
}

/** Row title. Library actions reuse the snackbar copy ("10 moved to Action"). */
sealed interface ActivityTitle {
    data class Receipt(val copy: ReceiptCopy) : ActivityTitle

    /** A [ActionKind.REVERT] entry: "Undid a change to 10 titles". */
    data class Undid(val count: Int) : ActivityTitle

    /** Kinds the journal reserves for later items (read state, migration...). */
    data class Changed(val count: Int) : ActivityTitle

    /** MIKO F-19: "1 title migrated to MangaDex"; [from] names the source it left, when known. */
    data class Migrated(val count: Int, val to: String, val from: String?) : ActivityTitle
}

/** Row state. Always said in text, never only with color. */
sealed interface ActivityStatus {
    /** Shows the "Undo" button. [lost] are effects undo will not bring back ([ActionEffect]). */
    data class Undoable(val lost: Set<String>) : ActivityStatus

    /** No button, dimmed. */
    data object Undone : ActivityStatus

    /**
     * [changedSince] titles were left alone because they changed after the action (0 when only
     * effects were lost); [lost] are the effects that did not come back.
     */
    data class PartlyUndone(val changedSince: Int, val lost: Set<String>) : ActivityStatus

    /** [reason] is [ActionEffect.RESTORE], [ActionEffect.SYNC] or null when unknown. */
    data class NotUndoable(val reason: String?) : ActivityStatus
}

/** Effects that describe something lost, as opposed to the reasons an entry was invalidated. */
private val LOST_EFFECTS = setOf(ActionEffect.DOWNLOADS, ActionEffect.COVERS, ActionEffect.TRACKER)

/**
 * Newest first, as [tachiyomi.domain.journal.ActionJournal.subscribeRecent] emits them. Batch K
 * (mockup 02): an undo is not a row of its own; the entry it undid says "Undone".
 */
fun buildActivityEntries(records: List<ActionRecord>): List<ActivityEntry> {
    val byId = records.associateBy { it.id }
    return records.filterNot { it.kind == ActionKind.REVERT }.map { record ->
        ActivityEntry(
            record = record,
            title = record.activityTitle(),
            status = record.activityStatus(revertItemCount = record.revertedBy?.let { byId[it]?.itemCount }),
        )
    }
}

fun ActionRecord.activityTitle(): ActivityTitle {
    // Local copy: no smart cast on a property declared in another module.
    val label = labelArg
    return when (kind) {
        ActionKind.ADD_TO_LIBRARY -> ActivityTitle.Receipt(ReceiptCopy.Added(itemCount, label))
        ActionKind.REMOVE_FROM_LIBRARY -> ActivityTitle.Receipt(ReceiptCopy.Removed(itemCount))
        ActionKind.SET_CATEGORIES -> if (label != null) {
            ActivityTitle.Receipt(ReceiptCopy.Moved(itemCount, label))
        } else {
            ActivityTitle.Receipt(ReceiptCopy.CategoriesUpdated(itemCount))
        }
        // MIKO: "Move to…" names its target; a null label is the default category.
        ActionKind.MOVE_CATEGORIES -> ActivityTitle.Receipt(ReceiptCopy.Moved(itemCount, label))
        ActionKind.REVERT -> ActivityTitle.Undid(itemCount)
        // MIKO: chapter read / bookmark entries (2.2.8 criterion 3)
        ActionKind.SET_READ, ActionKind.SET_BOOKMARK -> if (label != null) {
            ActivityTitle.Receipt(ReceiptCopy.ChaptersChanged(itemCount, label))
        } else {
            ActivityTitle.Changed(itemCount)
        }
        // MIKO: F-19 migration entries
        ActionKind.MIGRATE -> JournalCodec.decodeMigration(label)
            ?.let { ActivityTitle.Migrated(itemCount, it.to, it.from) }
            ?: ActivityTitle.Changed(itemCount)
        else -> ActivityTitle.Changed(itemCount)
    }
}

/**
 * @param revertItemCount titles the undo entry restored, when that entry is still in the journal;
 *   the difference with [ActionRecord.itemCount] is what changed afterwards.
 */
fun ActionRecord.activityStatus(revertItemCount: Int?): ActivityStatus {
    val effects = ActionEffect.decode(stateReason)
    return when (state) {
        ActionState.APPLIED -> ActivityStatus.Undoable(effects intersect LOST_EFFECTS)
        ActionState.REVERTED -> ActivityStatus.Undone
        ActionState.PARTIALLY_REVERTED -> ActivityStatus.PartlyUndone(
            changedSince = revertItemCount?.let { (itemCount - it).coerceAtLeast(0) } ?: 0,
            lost = effects intersect LOST_EFFECTS,
        )
        ActionState.NOT_REVERSIBLE -> ActivityStatus.NotUndoable(
            effects.firstOrNull { it == ActionEffect.RESTORE || it == ActionEffect.SYNC },
        )
    }
}

/** Groups consecutive entries by local day, keeping their (newest first) order. */
fun groupActivityByDay(
    entries: List<ActivityEntry>,
    today: LocalDate,
    zone: ZoneId,
): List<ActivityDayGroup> {
    val yesterday = today.minusDays(1)
    val groups = mutableListOf<ActivityDayGroup>()
    entries.forEach { entry ->
        val date = Instant.ofEpochMilli(entry.record.createdAt).atZone(zone).toLocalDate()
        val day = when (date) {
            today -> ActivityDay.Today
            yesterday -> ActivityDay.Yesterday
            else -> ActivityDay.On(date)
        }
        val last = groups.lastOrNull()
        if (last != null && last.day == day) {
            groups[groups.lastIndex] = last.copy(entries = last.entries + entry)
        } else {
            groups += ActivityDayGroup(day, listOf(entry))
        }
    }
    return groups
}

/** One side of "Reading → Action" in the detail. */
sealed interface LibrarySide {
    data object NotInLibrary : LibrarySide

    /** An empty [categories] list means the title sits in no category (the default one). */
    data class InLibrary(val categories: List<String>) : LibrarySide

    /** The stored payload could not be read. */
    data object Unknown : LibrarySide

    /** A chapter item of a read entry: "unread → read". */
    data class ChapterRead(val read: Boolean) : LibrarySide

    /** A chapter item of a bookmark entry: "no bookmark → bookmark". */
    data class ChapterBookmark(val bookmarked: Boolean) : LibrarySide

    /** MIKO F-19: a migration item, "Asura Scans → MangaDex"; null when the source is unknown. */
    data class Source(val name: String?) : LibrarySide
}

/** Which chapter a chapter item is about: "Ch. 12", or its name when it has no number. */
@Immutable
data class ChapterLabel(val number: Double, val name: String)

@Immutable
data class ActivityDetailLine(
    val itemId: Long,
    val title: String,
    val before: LibrarySide,
    val after: LibrarySide,
    /** True when a partial undo left this title alone because it changed afterwards. */
    val leftAlone: Boolean,
    /** Set for a chapter item: the line reads "Ch. 12: unread → read" under [title]. */
    val chapter: ChapterLabel? = null,
)

fun MangaSnapshot?.toLibrarySide(): LibrarySide = when {
    this == null -> LibrarySide.Unknown
    !favorite -> LibrarySide.NotInLibrary
    else -> LibrarySide.InLibrary(normalized().categories.map { it.name })
}

/**
 * Every title of an entry with its before and after.
 *
 * @param revertItems items of the undo entry ([ActionRecord.revertedBy]) for a partly undone
 *   entry, null otherwise. A title missing from them, matched by (source, url), was left alone.
 * @param migration the label of a migration entry (F-19): its titles read "Asura Scans → MangaDex".
 */
fun buildDetailLines(
    items: List<ActionItem>,
    revertItems: List<ActionItem>?,
    migration: MigrationLabel? = null,
): List<ActivityDetailLine> {
    // A chapter is matched by (source, url, chapter url); a title by (source, url).
    val restored = revertItems?.map { Triple(it.source, it.url, it.chapterUrl) }?.toSet()
    return items.map { item ->
        val leftAlone = restored != null && Triple(item.source, item.url, item.chapterUrl) !in restored
        if (migration != null) {
            ActivityDetailLine(
                itemId = item.id,
                title = item.title,
                before = LibrarySide.Source(migration.from),
                after = LibrarySide.Source(migration.to),
                leftAlone = false,
            )
        } else if (item.isChapter) {
            item.toChapterDetailLine(leftAlone)
        } else {
            ActivityDetailLine(
                itemId = item.id,
                title = item.title,
                before = item.before.toLibrarySide(),
                after = item.after.toLibrarySide(),
                leftAlone = leftAlone,
            )
        }
    }
}

/** Shows what the entry changed: the read state, else the bookmark. */
private fun ActionItem.toChapterDetailLine(leftAlone: Boolean): ActivityDetailLine {
    val before = chapterBefore
    val after = chapterAfter
    val snapshot = after ?: before
    val readChanged = before != null && after != null && before.read != after.read
    val bookmarkChanged = before != null && after != null && before.bookmark != after.bookmark
    fun side(read: Boolean?, bookmark: Boolean?): LibrarySide = when {
        readChanged && read != null -> LibrarySide.ChapterRead(read)
        bookmarkChanged && bookmark != null -> LibrarySide.ChapterBookmark(bookmark)
        read != null -> LibrarySide.ChapterRead(read)
        else -> LibrarySide.Unknown
    }
    return ActivityDetailLine(
        itemId = id,
        title = title,
        before = side(before?.read, before?.bookmark),
        after = side(after?.read, after?.bookmark),
        leftAlone = leftAlone,
        chapter = snapshot?.let { ChapterLabel(it.chapterNumber, it.name) },
    )
}
