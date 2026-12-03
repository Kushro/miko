package eu.kanade.tachiyomi.util.waifu2x.schedule

import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode

// MIKO --> R2.8
/**
 * Decides when live enhancement pauses to protect reading (proposal 4.9, point 4). Pure and not
 * thread-safe: [UpscaleProtection] feeds it under a lock and owns the clock.
 *
 * Scrolling alone never pauses the work: in the long strip the user scrolls nearly all the time
 * and the enhancement would never advance. What pauses it is evidence that the reader is no longer
 * keeping up while enhancement runs:
 * - one frame of [blockedFrameMs] or more (input waited that long), or
 * - [slowFramesToPause] frames of [slowFrameMs] or more within [windowMs], or
 * - the device reporting severe thermal status while enhancing on the device.
 *
 * Frames are only counted while enhancement has work in flight, so jank that has nothing to do
 * with it (opening a chapter, a slow source) never pauses anything, and only for on-device
 * enhancement ([framesCount]): a server's work never slows the reader's frames.
 *
 * The work resumes after [baseCooldownMs] without a bad frame. A pause that comes back soon after
 * a resume doubles the cooldown, up to [maxCooldownMs], so a device that can't keep up settles
 * into short bursts instead of janking every few seconds.
 */
class ProtectionPolicy(
    private val windowMs: Long = 2_000L,
    private val slowFrameMs: Long = 100L,
    private val slowFramesToPause: Int = 3,
    private val blockedFrameMs: Long = 500L,
    private val baseCooldownMs: Long = 5_000L,
    private val maxCooldownMs: Long = 60_000L,
    /** A pause later than this after the last resume starts again from [baseCooldownMs]. */
    private val backoffResetMs: Long = 120_000L,
) {
    var paused: Boolean = false
        private set

    /** How long the current pause lasts without new bad frames. */
    var cooldownMs: Long = baseCooldownMs
        private set

    private val slowFrames = ArrayDeque<Long>()
    private var lastBadAt: Long = Long.MIN_VALUE
    private var lastResumeAt: Long? = null
    private var thermalSevere = false

    /**
     * One frame finished at [now] after [durationMs]. Returns the paused state afterwards.
     *
     * Some devices report frames that never completed with a duration near `Long.MAX_VALUE`
     * (the "Davey! duration=9223…ms" lines of R0.18): anything over [IMPLAUSIBLE_FRAME_MS] is a
     * timing glitch, not a frame, and is ignored.
     */
    fun onFrame(durationMs: Long, now: Long, workActive: Boolean): Boolean {
        if (!workActive || durationMs < slowFrameMs || durationMs > IMPLAUSIBLE_FRAME_MS) return paused
        lastBadAt = now
        if (paused) return true
        if (durationMs >= blockedFrameMs) return pause(now)
        slowFrames.addLast(now)
        while (slowFrames.isNotEmpty() && now - slowFrames.first() > windowMs) slowFrames.removeFirst()
        return if (slowFrames.size >= slowFramesToPause) pause(now) else false
    }

    /** The device's thermal status changed; only severe heat while enhancing on-device counts. */
    fun onThermal(severe: Boolean, now: Long): Boolean {
        thermalSevere = severe
        return if (severe && !paused) pause(now) else tick(now)
    }

    /** Resumes once the cooldown passed without a bad frame and the device is not too hot. */
    fun tick(now: Long): Boolean {
        if (paused && !thermalSevere && now - lastBadAt >= cooldownMs) {
            paused = false
            lastResumeAt = now
            slowFrames.clear()
        }
        return paused
    }

    /** When [tick] could resume, or null when not paused. */
    fun resumeAt(): Long? = if (paused) lastBadAt + cooldownMs else null

    private fun pause(now: Long): Boolean {
        val resumedAt = lastResumeAt
        cooldownMs = if (resumedAt != null && now - resumedAt < backoffResetMs) {
            (cooldownMs * 2).coerceAtMost(maxCooldownMs)
        } else {
            baseCooldownMs
        }
        paused = true
        lastBadAt = now
        slowFrames.clear()
        return true
    }

    companion object {
        const val IMPLAUSIBLE_FRAME_MS = 60_000L

        /**
         * Whether slow frames count against enhancement in [mode] (an `EnhancementMode`). Only
         * on-device enhancement competes with the reader for the GPU and the CPU. With a server
         * the device only waits on the network, so a slow swipe says nothing about the
         * enhancement, and pausing for it holds back the pages ahead while the user scrolls.
         */
        fun framesCount(mode: Int): Boolean = mode == EnhancementMode.LOCAL
    }
}
// MIKO <--
