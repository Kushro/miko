package eu.kanade.tachiyomi.ui.updates

import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.data.preference.MikoAppStatePreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.manga.model.applyFilter
import tachiyomi.domain.updates.interactor.GetUpdates
import tachiyomi.domain.updates.model.UpdatesWithRelations
import tachiyomi.domain.updates.service.UpdatesPreferences
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

// MIKO --> F-31 (proposal §3.9, acceptance 2): the navigation badge said 1326 while the list said
// "Today 116". The badge was a running total kept by the update job (every day since the last
// visit, and chapters the list filters out). It now counts the rows of the list's own "Today"
// group (same query, same filters, same 500-row window) that arrived after the last visit to
// Updates: before the first visit of the day the badge and "Today" show the same number.

/**
 * How many rows the badge counts: fetched today ([startOfToday], local midnight in epoch millis)
 * and after the last visit to Updates ([lastSeenAt], 0 = never).
 */
fun updatesBadgeCount(fetchedAt: List<Long>, lastSeenAt: Long, startOfToday: Long): Int =
    fetchedAt.count { it >= startOfToday && it > lastSeenAt }

/** The Updates filters that shape the list, read the same way as `UpdatesScreenModel`. */
private data class UpdatesListFilters(
    val unread: TriState,
    val downloaded: TriState,
    val started: TriState,
    val bookmarked: TriState,
    val hideExcludedScanlators: Boolean,
)

/** Live badge count for the Updates destination of the navigation bar. */
class UpdatesBadgeCounter(
    private val getUpdates: GetUpdates = Injekt.get(),
    private val updatesPreferences: UpdatesPreferences = Injekt.get(),
    private val downloadManager: DownloadManager = Injekt.get(),
    private val mikoAppState: MikoAppStatePreferences = MikoAppStatePreferences(),
) {

    fun count(): Flow<Int> = startOfTodayChanges()
        .flatMapLatest { startOfToday ->
            filters().flatMapLatest { filters ->
                combine(
                    getUpdates.subscribe(
                        // The list's window: chapters uploaded in the last three months.
                        ZonedDateTime.now().minusMonths(3).toInstant(),
                        unread = filters.unread.toBooleanOrNull(),
                        started = filters.started.toBooleanOrNull(),
                        bookmarked = filters.bookmarked.toBooleanOrNull(),
                        hideExcludedScanlators = filters.hideExcludedScanlators,
                    ),
                    mikoAppState.updatesLastSeenAt().changes(),
                ) { updates, lastSeenAt ->
                    val shown = updates.filter { applyFilter(filters.downloaded) { it.isDownloaded() } }
                    updatesBadgeCount(shown.map { it.dateFetch }, lastSeenAt, startOfToday)
                }
            }
        }
        .distinctUntilChanged()
        // The download cache lookups of the "Downloaded" filter stay off the main thread.
        .flowOn(Dispatchers.IO)

    private fun filters(): Flow<UpdatesListFilters> = combine(
        updatesPreferences.filterUnread().changes(),
        updatesPreferences.filterDownloaded().changes(),
        updatesPreferences.filterStarted().changes(),
        updatesPreferences.filterBookmarked().changes(),
        updatesPreferences.filterExcludedScanlators().changes(),
    ) { unread, downloaded, started, bookmarked, hideExcluded ->
        UpdatesListFilters(unread, downloaded, started, bookmarked, hideExcluded)
    }
        .distinctUntilChanged()

    /** Same rule as the list's "Downloaded" filter (`UpdatesScreenModel.toUpdateItems`). */
    private fun UpdatesWithRelations.isDownloaded(): Boolean {
        val active = downloadManager.getQueuedDownloadOrNull(chapterId)
        if (active != null) return active.status == Download.State.DOWNLOADED
        return downloadManager.isChapterDownloaded(chapterName, scanlator, chapterUrl, ogMangaTitle, sourceId)
    }

    /** Local midnight now, and again at every following midnight. */
    private fun startOfTodayChanges(): Flow<Long> = flow {
        while (true) {
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            emit(today.atStartOfDay(zone).toInstant().toEpochMilli())
            val nextMidnight = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            delay((nextMidnight - System.currentTimeMillis()).coerceAtLeast(MIN_DAY_TICK_MILLIS))
        }
    }

    private fun TriState.toBooleanOrNull(): Boolean? = when (this) {
        TriState.DISABLED -> null
        TriState.ENABLED_IS -> true
        TriState.ENABLED_NOT -> false
    }

    private companion object {
        const val MIN_DAY_TICK_MILLIS = 1_000L
    }
}
// MIKO <--
