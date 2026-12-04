package eu.kanade.tachiyomi.util.bookmark

import kotlin.math.roundToLong

// MIKO --> F-30 (proposal §3.8): "Compress captures" asks for confirmation with the estimated
// savings. The estimate re-encodes a few captures in memory with the same profile as the real
// run and extrapolates their ratio to the whole store; nothing is written.

/** Captures re-encoded in memory to estimate the savings. */
const val MOMENT_COMPRESS_SAMPLE_SIZE = 5

/** Below this share of the total, compressing is reported as saving "almost nothing". */
private const val NEGLIGIBLE_SAVINGS_RATIO = 0.05

/** Below this many bytes, compressing is reported as saving "almost nothing". */
private const val NEGLIGIBLE_SAVINGS_BYTES = 100_000L

/** Store size before compressing and the estimated size after. */
data class MomentCompressEstimate(val beforeBytes: Long, val afterBytes: Long) {
    val savedBytes: Long get() = (beforeBytes - afterBytes).coerceAtLeast(0)

    /** True when the savings are too small to be worth announcing as a number. */
    val isNegligible: Boolean
        get() = savedBytes < NEGLIGIBLE_SAVINGS_BYTES || savedBytes < beforeBytes * NEGLIGIBLE_SAVINGS_RATIO
}

/**
 * Indices of up to [maxSamples] items spread evenly over a list of [count] items (first and last
 * included), so small and large captures are both represented.
 */
fun momentCompressSampleIndices(count: Int, maxSamples: Int = MOMENT_COMPRESS_SAMPLE_SIZE): List<Int> {
    if (count <= 0 || maxSamples <= 0) return emptyList()
    if (count <= maxSamples) return (0 until count).toList()
    if (maxSamples == 1) return listOf(0)
    return (0 until maxSamples)
        .map { (it.toLong() * (count - 1) / (maxSamples - 1)).toInt() }
        .distinct()
}

/**
 * Extrapolates the sampled ratio to [totalBytes]. [samples] are (bytes before, bytes after) per
 * re-encoded capture; a capture that would not shrink keeps its size, as in the real run. Null when
 * nothing usable was sampled.
 */
fun estimateMomentCompress(totalBytes: Long, samples: List<Pair<Long, Long>>): MomentCompressEstimate? {
    val sampledBefore = samples.sumOf { it.first }
    if (totalBytes <= 0 || sampledBefore <= 0) return null
    val sampledAfter = samples.sumOf { (before, after) -> minOf(before, after) }
    val after = (totalBytes * (sampledAfter.toDouble() / sampledBefore)).roundToLong()
    return MomentCompressEstimate(beforeBytes = totalBytes, afterBytes = after.coerceIn(0, totalBytes))
}
// MIKO <--
