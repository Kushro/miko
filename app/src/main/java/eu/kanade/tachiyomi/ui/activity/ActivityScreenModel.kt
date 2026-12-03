package eu.kanade.tachiyomi.ui.activity

import androidx.compose.runtime.Immutable
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.presentation.activity.ActivityDayGroup
import eu.kanade.presentation.activity.ActivityDetail
import eu.kanade.presentation.activity.ActivityEntry
import eu.kanade.presentation.activity.buildActivityEntries
import eu.kanade.presentation.activity.buildDetailLines
import eu.kanade.presentation.activity.groupActivityByDay
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.journal.ActionJournal
import tachiyomi.domain.journal.model.ActionState
import tachiyomi.domain.journal.model.RevertResult
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.LocalDate
import java.time.ZoneId

/**
 * MIKO — state of the Activity screen (R1.3): the action journal grouped by day, the detail of
 * one entry and its undo. Undo goes through [ActionJournal.revert], the same path the snackbar
 * uses; its outcome is sent as an [Event] for the screen's own snackbar.
 */
class ActivityScreenModel(
    private val journal: ActionJournal = Injekt.get(),
) : StateScreenModel<ActivityScreenModel.State>(State()) {

    private val _events = Channel<Event>(Channel.UNLIMITED)
    val events: Flow<Event> = _events.receiveAsFlow()

    private var loadJob: Job? = null
    private var detailJob: Job? = null

    init {
        load()
    }

    fun retry() = load()

    private fun load() {
        loadJob?.cancel()
        mutableState.update { it.copy(isLoading = true, loadFailed = false) }
        loadJob = screenModelScope.launchIO {
            journal.subscribeRecent()
                .map(::buildActivityEntries)
                .catch { e ->
                    logcat(LogPriority.ERROR, e) { "Could not load the action journal" }
                    mutableState.update { it.copy(isLoading = false, loadFailed = true) }
                }
                .collectLatest { entries ->
                    val zone = ZoneId.systemDefault()
                    val groups = groupActivityByDay(entries, LocalDate.now(zone), zone)
                    mutableState.update {
                        it.copy(isLoading = false, loadFailed = false, groups = groups.toImmutableList())
                    }
                    refreshDetail(entries)
                }
        }
    }

    fun undo(actionId: Long) {
        if (actionId in state.value.undoing) return
        mutableState.update { it.copy(undoing = (it.undoing + actionId).toPersistentSet()) }
        screenModelScope.launchIO {
            val event = try {
                Event.Undone(journal.revert(actionId))
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Could not undo journal entry $actionId" }
                Event.UndoFailed
            }
            mutableState.update { it.copy(undoing = (it.undoing - actionId).toPersistentSet()) }
            _events.send(event)
        }
    }

    fun openDetail(entry: ActivityEntry) {
        mutableState.update { it.copy(detail = ActivityDetail(entry, lines = null, loadFailed = false)) }
        loadDetailLines(entry)
    }

    fun dismissDetail() {
        detailJob?.cancel()
        mutableState.update { it.copy(detail = null) }
    }

    /** Keeps an open detail in step with the list, e.g. after undoing from inside it. */
    private fun refreshDetail(entries: List<ActivityEntry>) {
        val detail = state.value.detail ?: return
        val updated = entries.firstOrNull { it.record.id == detail.entry.record.id }
        if (updated == null) {
            dismissDetail()
        } else if (updated != detail.entry) {
            mutableState.update { it.copy(detail = it.detail?.copy(entry = updated)) }
            loadDetailLines(updated)
        }
    }

    private fun loadDetailLines(entry: ActivityEntry) {
        detailJob?.cancel()
        detailJob = screenModelScope.launchIO {
            val record = entry.record
            val lines = try {
                val items = journal.items(record.id)
                val revertedBy = record.revertedBy
                val revertItems = if (record.state == ActionState.PARTIALLY_REVERTED && revertedBy != null) {
                    journal.items(revertedBy)
                } else {
                    null
                }
                buildDetailLines(items, revertItems)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Could not load the titles of journal entry ${record.id}" }
                null
            }
            mutableState.update { state ->
                val detail = state.detail?.takeIf { it.entry.record.id == record.id } ?: return@update state
                state.copy(
                    detail = detail.copy(lines = lines, loadFailed = lines == null),
                )
            }
        }
    }

    sealed interface Event {
        data class Undone(val result: RevertResult) : Event
        data object UndoFailed : Event
    }

    @Immutable
    data class State(
        val isLoading: Boolean = true,
        val loadFailed: Boolean = false,
        val groups: ImmutableList<ActivityDayGroup> = persistentListOf(),
        val detail: ActivityDetail? = null,
        /** Entries whose undo is running, so a double tap does not undo twice. */
        val undoing: ImmutableSet<Long> = persistentSetOf(),
    )
}
