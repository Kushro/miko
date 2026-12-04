package tachiyomi.domain.upscale.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.upscale.model.NewUpscaleHistory
import tachiyomi.domain.upscale.model.UpscaleHistoryCounts
import tachiyomi.domain.upscale.model.UpscaleHistoryEntry

/**
 * MIKO — R2.4: the image-enhancement history (`upscale_history.sq`, migration 56). Written by
 * `UpscaleHistoryRecorder` from the progress store; read by the progress sheet and the
 * "Image enhancement" screen. See docs/features/reader/en.md.
 */
interface UpscaleHistoryRepository {

    /** Newest first. */
    fun subscribeRecent(limit: Long): Flow<List<UpscaleHistoryEntry>>

    /** The newest row of [chapterId] with [origin], to decide whether a session continues it. */
    suspend fun getLatest(chapterId: Long, origin: Int): UpscaleHistoryEntry?

    /** Returns the new row id. */
    suspend fun insert(entry: NewUpscaleHistory): Long

    /**
     * Saves the counters and the active time ([UpscaleHistoryEntry.activeMs]) of an open or
     * reopened row; [finishedAt] null keeps (or makes) it open.
     */
    suspend fun update(
        id: Long,
        counts: UpscaleHistoryCounts,
        activeMs: Long,
        updatedAt: Long,
        finishedAt: Long?,
        lastError: String?,
    )

    /** Closes rows a dead process left open, at the time of their last saved counts. */
    suspend fun closeAbandoned()

    /** Deletes rows started before [minStartedAt], then all but the newest [keep]; one transaction. */
    suspend fun prune(minStartedAt: Long, keep: Long)
}
