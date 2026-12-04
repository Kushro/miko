package tachiyomi.domain.journal.model

import kotlinx.serialization.json.Json

/**
 * MIKO — encodes the [MangaSnapshot] stored in `action_journal_item.before_json` / `after_json`.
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
        json.decodeFromString(MangaSnapshot.serializer(), value)
    } catch (_: Exception) {
        null
    }
}
