package eu.kanade.tachiyomi.util.waifu2x.schedule

import eu.kanade.tachiyomi.util.waifu2x.progress.PageState

// MIKO --> R2.8
/**
 * Where the enhancer spends its next unit of work while the reader is open. Pure, so the order
 * is unit-tested (see `UpscaleScheduleTest`).
 *
 * Page indexes are in reading order whatever the layout direction (right-to-left pager, vertical
 * strip), so "ahead" is always a higher index.
 */
object UpscaleSchedule {
    /**
     * Pages behind the current one that still keep their queued work: the user may scroll back
     * a little. Anything further behind is cancelled.
     */
    const val BEHIND_KEEP = 2

    /** Every page ahead outranks every page behind, however far ahead it is. */
    private const val BEHIND_OFFSET = 1_000_000

    /**
     * Rank of [page] when the reader shows [target]: lower runs first. The current page is 0,
     * then the pages ahead in reading order, then the few pages just behind.
     */
    fun rank(page: Int, target: Int): Int =
        if (page >= target) page - target else BEHIND_OFFSET + (target - page)

    /**
     * Whether the reader's prefetch sends a page with this progress-store [state] to the queue:
     * not when it is finished (done or skipped) or running (the queue or the page holder has it).
     * A failed page is tried again; a queued one goes through, as the queue drops duplicates.
     */
    fun shouldQueue(state: PageState?): Boolean =
        state != PageState.DONE && state != PageState.SKIPPED && state != PageState.WORKING

    /** Queued work for [page] is dropped: the reader moved too far past it to need it soon. */
    fun isFarBehind(page: Int, target: Int): Boolean = page < target - BEHIND_KEEP

    /**
     * Whether a page holder may send its own request for a page the queue has not finished.
     * Only the page the user is looking at does: every other page waits for the queue, which
     * works in [rank] order. Before R2.8 every bound holder (including the next chapter's, bound
     * as soon as the preload appended them) sent a duplicate request after a 1.5 s grace.
     */
    fun holderMayRequest(isFocused: Boolean): Boolean = isFocused

    /**
     * Whether an enhanced page may be handed to the view as a hardware bitmap. A hardware bitmap
     * is uploaded once, on the decoder's thread; a software one is uploaded by RenderThread inside
     * the frame that first draws it, with the main thread waiting in `syncAndDrawFrame`. Enhanced
     * pages are already clamped to [deviceTextureLimit], the texture the software path uploads
     * today, so the hardware copy asks the GPU for nothing bigger.
     *
     * A user who lowered the hardware-bitmap threshold below the safe default did so because large
     * hardware bitmaps draw blank on their device: that choice wins.
     */
    fun enhancedMayUseHardware(
        width: Int,
        height: Int,
        deviceTextureLimit: Int,
        userThreshold: Int,
        safeDefaultThreshold: Int,
        hardwareUnsupported: Boolean,
    ): Boolean {
        if (hardwareUnsupported || userThreshold < safeDefaultThreshold) return false
        return width in 1..deviceTextureLimit && height in 1..deviceTextureLimit
    }
}
// MIKO <--
