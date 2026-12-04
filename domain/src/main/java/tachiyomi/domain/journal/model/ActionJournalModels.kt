package tachiyomi.domain.journal.model

import kotlinx.serialization.Serializable

/**
 * MIKO — what a journal entry did. Stored by name in `action_journal.kind`.
 *
 * R1.2 writes [ADD_TO_LIBRARY], [REMOVE_FROM_LIBRARY], [SET_CATEGORIES] and [REVERT]; R1.2's
 * chapter part writes [SET_READ] and [SET_BOOKMARK] (chapter-level items, [ChapterSnapshot]).
 * F-19 writes [MIGRATE], an informative entry that can't be undone. [DOWNLOADS_DELETED] stays
 * reserved, so the stored names never change meaning.
 */
enum class ActionKind {
    ADD_TO_LIBRARY,
    REMOVE_FROM_LIBRARY,
    SET_CATEGORIES,
    SET_READ,
    SET_BOOKMARK,
    REVERT,
    MIGRATE,
    DOWNLOADS_DELETED,

    /**
     * "Move to…" (2.3.6). Same payload and undo as [SET_CATEGORIES]; `label_arg` is the target
     * category, or null for "Default". Added after [SET_CATEGORIES] shipped, so an older build
     * reading it shows it as an unknown kind.
     */
    MOVE_CATEGORIES,
    ;

    companion object {
        fun fromName(name: String): ActionKind? = entries.firstOrNull { it.name == name }
    }
}

/** MIKO — the screen an action started from ("From Library · 22:24" in the Activity screen). */
enum class ActionOrigin {
    CATALOG,
    SOURCE_FEED,
    GLOBAL_SEARCH,
    LIBRARY,
    DETAILS,
    UPDATES,
    HISTORY,
    ACTIVITY,

    /** F-19: a migration entry ([ActionKind.MIGRATE]); its `label_arg` is a [MigrationLabel]. */
    MIGRATION,
    ;

    companion object {
        fun fromName(name: String): ActionOrigin? = entries.firstOrNull { it.name == name }
    }
}

/** MIKO — lifecycle of a journal entry. [dbValue] is what `action_journal.state` stores. */
enum class ActionState(val dbValue: Long) {
    APPLIED(0),
    REVERTED(1),
    PARTIALLY_REVERTED(2),
    NOT_REVERSIBLE(3),
    ;

    companion object {
        fun fromDb(value: Long): ActionState = entries.firstOrNull { it.dbValue == value } ?: NOT_REVERSIBLE
    }
}

/**
 * MIKO — a category as it was when the action ran. Undo restores it only when a category with
 * the same id **and** name still exists, because `categories._id` is reused by SQLite.
 * Never the system category 0.
 */
@Serializable
data class CategoryRef(val id: Long, val name: String)

/**
 * MIKO — the library state of one title, as stored in `before_json` / `after_json`.
 * "No categories" is an empty list, never `[0]`.
 */
@Serializable
data class MangaSnapshot(
    val favorite: Boolean,
    val dateAdded: Long,
    val categories: List<CategoryRef>,
    val chapterFlags: Long,
) {
    /** Drops the system category 0 and duplicates, sorted by id, so two snapshots compare by value. */
    fun normalized(): MangaSnapshot = copy(categories = categories.normalizedCategories())
}

fun List<CategoryRef>.normalizedCategories(): List<CategoryRef> =
    filter { it.id != SYSTEM_CATEGORY_ID }.distinctBy { it.id }.sortedBy { it.id }

const val SYSTEM_CATEGORY_ID = 0L

/** MIKO — a title's row in `mangas` plus its real `mangas_categories` rows, read inside a transaction. */
data class MangaLibraryState(
    val mangaId: Long,
    val source: Long,
    val url: String,
    val title: String,
    val favorite: Boolean,
    val dateAdded: Long,
    val chapterFlags: Long,
    val categories: List<CategoryRef>,
) {
    fun snapshot(): MangaSnapshot = MangaSnapshot(
        favorite = favorite,
        dateAdded = dateAdded,
        categories = categories,
        chapterFlags = chapterFlags,
    ).normalized()
}

/** MIKO — a journal header (`action_journal` row). */
data class ActionRecord(
    val id: Long,
    val kind: ActionKind,
    val origin: ActionOrigin,
    val createdAt: Long,
    val itemCount: Int,
    /** Destination name at the time of the action ("Reading"), shown even if renamed or deleted later. */
    val labelArg: String?,
    val state: ActionState,
    /**
     * While [ActionState.APPLIED]: comma-separated effects that undo cannot bring back
     * ([ActionEffect]). Afterwards: why it can no longer be undone ("RESTORE", "SYNC") or what was
     * left out.
     */
    val stateReason: String?,
    val revertedBy: Long?,
)

/**
 * MIKO — one title, or one chapter, of a journal entry (`action_journal_item` row). A title is
 * identified by ([source], [url]); a chapter by ([source], [url], [ChapterSnapshot.chapterUrl]).
 * Title items carry [before]/[after], chapter items [chapterBefore]/[chapterAfter]; the stored JSON
 * says which ([ChapterSnapshot.level]).
 */
data class ActionItem(
    val id: Long,
    val actionId: Long,
    val mangaId: Long,
    val source: Long,
    val url: String,
    val title: String,
    /** Null when the stored payload could not be read ([JournalCodec.decode]); undo then skips the title. */
    val before: MangaSnapshot?,
    val after: MangaSnapshot?,
    val chapterBefore: ChapterSnapshot? = null,
    val chapterAfter: ChapterSnapshot? = null,
) {
    val isChapter: Boolean get() = chapterBefore != null || chapterAfter != null

    /** The chapter url of a chapter item, null for a title item. */
    val chapterUrl: String? get() = (chapterAfter ?: chapterBefore)?.chapterUrl
}

/**
 * MIKO — the read state of one chapter, as stored in `before_json` / `after_json` of a chapter
 * item. [level] tags the payload (a title payload has no such key); [chapterId] is only a hint,
 * because `chapters._id` can be reused: the chapter is ([ActionItem.source], [ActionItem.url],
 * [chapterUrl]).
 */
@Serializable
data class ChapterSnapshot(
    val level: String = LEVEL,
    val chapterId: Long,
    val chapterUrl: String,
    val name: String,
    val chapterNumber: Double,
    val read: Boolean,
    val bookmark: Boolean,
    val lastPageRead: Long,
) {
    /** What an action changes and undo compares; name and number are only for display. */
    fun sameState(other: ChapterSnapshot): Boolean =
        read == other.read && bookmark == other.bookmark && lastPageRead == other.lastPageRead

    companion object {
        const val LEVEL = "chapter"
    }
}

/** MIKO — a chapter row plus its title's identity, read inside a transaction. */
data class ChapterLibraryState(
    val mangaId: Long,
    val source: Long,
    val mangaUrl: String,
    val mangaTitle: String,
    val chapter: ChapterSnapshot,
) {
    val chapterId: Long get() = chapter.chapterId
}

/** MIKO — chapter item of an entry about to be inserted. */
data class NewChapterItem(
    val mangaId: Long,
    val source: Long,
    val url: String,
    val title: String,
    val before: ChapterSnapshot,
    val after: ChapterSnapshot,
)

/**
 * MIKO — `label_arg` of [ActionKind.SET_READ] / [ActionKind.SET_BOOKMARK] entries: which way the
 * chapters went, so the snackbar and the Activity screen say "8 chapters marked as read".
 */
object ChapterActionLabel {
    const val READ = "READ"
    const val UNREAD = "UNREAD"
    const val BOOKMARKED = "BOOKMARKED"
    const val UNBOOKMARKED = "UNBOOKMARKED"
}

/** MIKO — header of an entry about to be inserted. */
data class NewAction(
    val kind: ActionKind,
    val origin: ActionOrigin,
    val createdAt: Long,
    val itemCount: Int,
    val labelArg: String?,
    val state: ActionState,
    val stateReason: String?,
)

/** MIKO — item of an entry about to be inserted. */
data class NewActionItem(
    val mangaId: Long,
    val source: Long,
    val url: String,
    val title: String,
    val before: MangaSnapshot,
    val after: MangaSnapshot,
)

/** MIKO — side effects of an action that undo cannot bring back. */
object ActionEffect {
    const val DOWNLOADS = "DOWNLOADS"
    const val TRACKER = "TRACKER"
    const val COVERS = "COVERS"

    /** Reasons stored by [tachiyomi.domain.journal.ActionJournal.invalidateBefore]. */
    const val RESTORE = "RESTORE"
    const val SYNC = "SYNC"

    fun encode(effects: Set<String>): String? = effects.sorted().joinToString(",").ifEmpty { null }

    fun decode(value: String?): Set<String> =
        value?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet().orEmpty()
}

/**
 * MIKO — what the UI receives after an action committed, to paint the "Undo" snackbar.
 *
 * For [ActionKind.SET_CATEGORIES], a non-null [labelArg] means every title ended in that one
 * category ("10 moved to Action"); null means a mixed assignment ("Categories updated in 10 titles").
 * For [ActionKind.MOVE_CATEGORIES], [labelArg] is the move target, or null for "Default".
 * For [ActionKind.ADD_TO_LIBRARY], [labelArg] is the single destination category, or null for the
 * default one.
 */
data class ActionReceipt(
    val actionId: Long,
    val kind: ActionKind,
    val applied: Int,
    /** Titles left untouched, e.g. "3 were already in your library". */
    val skipped: Int,
    val labelArg: String?,
    val reversible: Boolean,
    val notUndoable: Set<String>,
)

/** MIKO — outcome of [tachiyomi.domain.journal.ActionJournal.revert]. */
sealed interface RevertResult {
    data class Done(val reverted: Int) : RevertResult

    /** [conflicted] are the titles that changed after the action and were left alone. */
    data class Partial(val reverted: Int, val total: Int, val conflicted: List<String>) : RevertResult

    data object NothingToRevert : RevertResult

    /** The entry was invalidated, e.g. by a backup restore ([ActionEffect.RESTORE]). */
    data class NotReversible(val reason: String?) : RevertResult
}

/**
 * MIKO — how an action sets the categories of each title, resolved against the rows read inside
 * the transaction (never against the in-memory library list).
 */
sealed interface CategoryAssignment {
    /** The title ends in exactly these categories; any previous rows (orphans included) go away. */
    data class Replace(val categoryIds: List<Long>) : CategoryAssignment

    /** Current rows minus [remove] plus [add]: the library's tri-state "Set categories" dialog. */
    data class Delta(val add: List<Long>, val remove: List<Long>) : CategoryAssignment

    fun resolve(current: List<Long>): List<Long> {
        val ids = when (this) {
            is Replace -> categoryIds
            is Delta -> current.filterNot { it in remove.toSet() } + add
        }
        return ids.filter { it != SYSTEM_CATEGORY_ID }.distinct()
    }
}

/**
 * MIKO — F-19: `label_arg` of an [ActionKind.MIGRATE] entry, as JSON ([JournalCodec.encodeMigration]):
 * the target source and, when known, the source the title came from ("1 title migrated to
 * MangaDex", "From Asura Scans").
 */
@Serializable
data class MigrationLabel(val to: String, val from: String? = null)

/**
 * MIKO — F-19: one finished migration, recorded by [tachiyomi.domain.journal.ActionJournal.recordMigration].
 * [wasFavorite] and [dateAdded] are the migrated title's values before the migration ran.
 */
data class MigrationEntry(
    val fromMangaId: Long,
    val toMangaId: Long,
    val fromSource: String?,
    val toSource: String,
    val wasFavorite: Boolean,
    val dateAdded: Long,
)
