package tachiyomi.data.upscale

import kotlinx.coroutines.flow.Flow
import tachiyomi.data.DatabaseHandler
import tachiyomi.domain.upscale.model.NewUpscaleHistory
import tachiyomi.domain.upscale.model.UpscaleHistoryCounts
import tachiyomi.domain.upscale.model.UpscaleHistoryEntry
import tachiyomi.domain.upscale.repository.UpscaleHistoryRepository

/** MIKO — R2.4: SQLDelight implementation of [UpscaleHistoryRepository] (`upscale_history.sq`). */
class UpscaleHistoryRepositoryImpl(
    private val handler: DatabaseHandler,
) : UpscaleHistoryRepository {

    override fun subscribeRecent(limit: Long): Flow<List<UpscaleHistoryEntry>> {
        return handler.subscribeToList { upscale_historyQueries.getRecent(limit, ::mapEntry) }
    }

    override suspend fun getLatest(chapterId: Long, origin: Int): UpscaleHistoryEntry? {
        return handler.awaitOneOrNull { upscale_historyQueries.getLatest(chapterId, origin.toLong(), ::mapEntry) }
    }

    override suspend fun insert(entry: NewUpscaleHistory): Long {
        // One transaction, so last_insert_rowid() runs on the connection that inserted.
        return handler.await(inTransaction = true) {
            upscale_historyQueries.insert(
                chapterId = entry.chapterId,
                mangaId = entry.mangaId,
                mangaTitle = entry.mangaTitle,
                chapterName = entry.chapterName,
                origin = entry.origin.toLong(),
                mode = entry.mode.toLong(),
                model = entry.model,
                pagesTotal = entry.counts.total.toLong(),
                pagesDone = entry.counts.done.toLong(),
                pagesFailed = entry.counts.failed.toLong(),
                pagesSkipped = entry.counts.skipped.toLong(),
                bytesSent = entry.counts.bytesSent,
                bytesReceived = entry.counts.bytesReceived,
                activeMs = 0L,
                startedAt = entry.startedAt,
            )
            upscale_historyQueries.selectLastInsertedRowId().executeAsOne()
        }
    }

    override suspend fun update(
        id: Long,
        counts: UpscaleHistoryCounts,
        activeMs: Long,
        updatedAt: Long,
        finishedAt: Long?,
        lastError: String?,
    ) {
        handler.await {
            upscale_historyQueries.update(
                pagesTotal = counts.total.toLong(),
                pagesDone = counts.done.toLong(),
                pagesFailed = counts.failed.toLong(),
                pagesSkipped = counts.skipped.toLong(),
                bytesSent = counts.bytesSent,
                bytesReceived = counts.bytesReceived,
                activeMs = activeMs,
                updatedAt = updatedAt,
                finishedAt = finishedAt,
                lastError = lastError,
                id = id,
            )
        }
    }

    override suspend fun closeAbandoned() {
        handler.await { upscale_historyQueries.closeAbandoned() }
    }

    override suspend fun prune(minStartedAt: Long, keep: Long) {
        handler.await(inTransaction = true) {
            upscale_historyQueries.deleteOlderThan(minStartedAt)
            upscale_historyQueries.deleteBeyondLimit(keep)
        }
    }

    private fun mapEntry(
        id: Long,
        chapterId: Long,
        mangaId: Long,
        mangaTitle: String,
        chapterName: String,
        origin: Long,
        mode: Long,
        model: String?,
        pagesTotal: Long,
        pagesDone: Long,
        pagesFailed: Long,
        pagesSkipped: Long,
        bytesSent: Long,
        bytesReceived: Long,
        activeMs: Long,
        startedAt: Long,
        updatedAt: Long,
        finishedAt: Long?,
        lastError: String?,
    ): UpscaleHistoryEntry = UpscaleHistoryEntry(
        id = id,
        chapterId = chapterId,
        mangaId = mangaId,
        mangaTitle = mangaTitle,
        chapterName = chapterName,
        origin = origin.toInt(),
        mode = mode.toInt(),
        model = model,
        counts = UpscaleHistoryCounts(
            total = pagesTotal.toInt(),
            done = pagesDone.toInt(),
            failed = pagesFailed.toInt(),
            skipped = pagesSkipped.toInt(),
            bytesSent = bytesSent,
            bytesReceived = bytesReceived,
        ),
        activeMs = activeMs,
        startedAt = startedAt,
        updatedAt = updatedAt,
        finishedAt = finishedAt,
        lastError = lastError,
    )
}
