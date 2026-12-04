package tachiyomi.domain.journal

import kotlin.time.Duration.Companion.days

/** MIKO — retention of the action journal. Constants on purpose: no user setting in v1. */
object ActionJournalConfig {
    const val MAX_ENTRIES = 100L
    const val MAX_AGE_DAYS = 14
    val MAX_AGE_MILLIS = MAX_AGE_DAYS.days.inWholeMilliseconds

    /** Upper bound of a single `IN (…)` list, well under SQLite's host-parameter limit. */
    const val IN_CHUNK = 500
}
