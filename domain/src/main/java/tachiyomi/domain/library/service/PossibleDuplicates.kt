package tachiyomi.domain.library.service

// MIKO -->
/**
 * F-24 (proposal §3.2 item 8): titles in the library that are not the same name but read alike
 * ("Solo Leveling" and "Solo-Leveling"), found with [RuijiTitleClusterer.similarity] when a title is
 * added. The duplicate dialog shows them as "Possible duplicate". The bar is stricter than the
 * library's "Similar titles" grouping (60 %): here a match interrupts an add.
 */
object PossibleDuplicates {

    const val THRESHOLD_PERCENT = 80
    const val MAX_RESULTS = 5

    /**
     * Ids of [candidates] (id to title) whose title resembles [title] at [THRESHOLD_PERCENT] or
     * more, most similar first, at most [limit]. Ids in [exclude] are skipped.
     */
    fun similarIds(
        title: String,
        candidates: List<Pair<Long, String>>,
        exclude: Set<Long>,
        limit: Int = MAX_RESULTS,
    ): List<Long> {
        val target = RuijiTitleClusterer.normalizeTitle(title)
        if (target.isEmpty()) return emptyList()
        return candidates.asSequence()
            .filter { (id, _) -> id !in exclude }
            .map { (id, candidate) ->
                id to RuijiTitleClusterer.similarity(target, RuijiTitleClusterer.normalizeTitle(candidate))
            }
            .filter { (_, score) -> score * 100 >= THRESHOLD_PERCENT }
            .sortedByDescending { (_, score) -> score }
            .take(limit)
            .map { (id, _) -> id }
            .toList()
    }

    /**
     * True when [candidate] is only similar to [title]: the inherited check (the library title
     * contains the added one, ignoring case) would not have found it.
     */
    fun isSimilarOnly(title: String, candidate: String): Boolean =
        !candidate.lowercase().contains(title.lowercase())
}
// MIKO <--
