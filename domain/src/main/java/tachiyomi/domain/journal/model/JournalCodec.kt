package tachiyomi.domain.journal.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/**
 * MIKO — encodes the [MangaSnapshot] or [ChapterSnapshot] stored in `action_journal_item.before_json` /
 * `after_json`.
 * Unknown keys are ignored so a later version can add fields without breaking old entries.
 */
object JournalCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(snapshot: MangaSnapshot): String = json.encodeToString(MangaSnapshot.serializer(), snapshot)

    /** Returns null for a payload this version cannot read; the item then counts as a conflict. */
    fun decode(value: String): MangaSnapshot? = try {
        if (isChapterPayload(value)) null else json.decodeFromString(MangaSnapshot.serializer(), value)
    } catch (_: Exception) {
        null
    }

    fun encodeChapter(snapshot: ChapterSnapshot): String =
        json.encodeToString(ChapterSnapshot.serializer(), snapshot)

    /** Null for a title payload or one this version cannot read. */
    fun decodeChapter(value: String): ChapterSnapshot? = try {
        if (isChapterPayload(value)) json.decodeFromString(ChapterSnapshot.serializer(), value) else null
    } catch (_: Exception) {
        null
    }

    // MIKO --> F-19
    fun encodeMigration(label: MigrationLabel): String = json.encodeToString(MigrationLabel.serializer(), label)

    /** Null for a missing or unreadable label. */
    fun decodeMigration(value: String?): MigrationLabel? = try {
        value?.let { json.decodeFromString(MigrationLabel.serializer(), it) }
    } catch (_: Exception) {
        null
    }
    // MIKO <--

    // MIKO --> annex Request 1
    /**
     * `label_arg` of an add whose titles all ended in the same two or more categories: the names
     * joined by the unit separator, which no typed category name contains. A single name is
     * stored as is, so older entries and single destinations read the same.
     */
    fun encodeCategoryList(names: List<String>): String = names.joinToString(CATEGORY_LIST_SEPARATOR.toString())

    /** The names of an add label: one for a plain label, several for [encodeCategoryList]. */
    fun decodeCategoryList(label: String): List<String> = label.split(CATEGORY_LIST_SEPARATOR)

    private const val CATEGORY_LIST_SEPARATOR = '\u001F'
    // MIKO <--

    /** The payload kind tag: chapter items carry `"level":"chapter"`, title items no `level` at all. */
    private fun isChapterPayload(value: String): Boolean = try {
        val level = json.parseToJsonElement(value).jsonObject["level"]
        (level as? JsonPrimitive)?.contentOrNull == ChapterSnapshot.LEVEL
    } catch (_: Exception) {
        false
    }
}
