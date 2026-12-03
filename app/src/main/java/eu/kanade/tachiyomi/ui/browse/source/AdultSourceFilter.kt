package eu.kanade.tachiyomi.ui.browse.source

import eu.kanade.domain.source.service.SourcePreferences
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.source.kotatsu.KotatsuSource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO -->
/**
 * Whether a source must stay out of a source list (Sources tab, global search, feed dialog,
 * migration picker, sources filter).
 *
 * Only built-in parsers flagged as adult are hidden: they ship with the app, while an extension
 * flagged NSFW was installed by the user (and `show_nsfw_source` already governs those). A source
 * the user pinned or put in a preset is an explicit choice and is never hidden.
 */
fun isAdultSourceHidden(
    isAdultBuiltIn: Boolean,
    isChosenByUser: Boolean,
    showAdultBuiltIns: Boolean,
): Boolean = isAdultBuiltIn && !showAdultBuiltIns && !isChosenByUser

/**
 * Ids the user chose explicitly: pinned sources plus every source in any preset. [membership] is
 * the raw `sources_tab_source_categories` set (`"<sourceId>|<preset>"`, split on the first `'|'`).
 */
fun userChosenSourceIds(pinnedSourceIds: Set<String>, membership: Set<String>): Set<Long> {
    val chosen = pinnedSourceIds.mapNotNullTo(mutableSetOf()) { it.toLongOrNull() }
    membership.forEach { entry ->
        val separator = entry.indexOf('|')
        if (separator > 0) entry.substring(0, separator).toLongOrNull()?.let(chosen::add)
    }
    return chosen
}

/**
 * Snapshot of the adult-source rule for one list build. Create it once per list (it reads the
 * preferences) and call [isVisible] per source.
 */
class AdultSourceFilter(
    private val showAdultBuiltIns: Boolean,
    private val chosenSourceIds: Set<Long>,
    private val isAdultBuiltIn: (Long) -> Boolean,
) {

    fun isVisible(sourceId: Long): Boolean = !isAdultSourceHidden(
        isAdultBuiltIn = !showAdultBuiltIns && isAdultBuiltIn(sourceId),
        isChosenByUser = sourceId in chosenSourceIds,
        showAdultBuiltIns = showAdultBuiltIns,
    )

    companion object {
        /**
         * Built from the current preferences. Turning off "show NSFW sources" (Settings → Browse)
         * also hides the adult built-ins, whatever [SourcePreferences.showAdultBuiltInSources] says.
         */
        fun current(
            preferences: SourcePreferences = Injekt.get(),
            sourceManager: SourceManager = Injekt.get(),
        ): AdultSourceFilter = AdultSourceFilter(
            showAdultBuiltIns = preferences.showNsfwSource().get() && preferences.showAdultBuiltInSources().get(),
            chosenSourceIds = userChosenSourceIds(
                pinnedSourceIds = preferences.pinnedSources().get(),
                membership = preferences.sourcesTabSourcesInCategories().get(),
            ),
            isAdultBuiltIn = { id -> (sourceManager.get(id) as? KotatsuSource)?.isNsfw == true },
        )
    }
}
// MIKO <--
