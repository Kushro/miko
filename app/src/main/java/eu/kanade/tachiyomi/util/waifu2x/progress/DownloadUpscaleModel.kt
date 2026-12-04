package eu.kanade.tachiyomi.util.waifu2x.progress

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

// MIKO --> R2.5: enhancement while downloading, made visible (design 2.4.6, finding C2-12).
// Pure decisions only: no clock, disk or preference is read here, so all of it is unit-tested.

/** What the download queue row says about one chapter that is enhanced while it downloads. */
@Immutable
sealed interface DownloadEnhancePhase {
    /** Pages still arriving: [downloaded] of [total] are on disk. */
    data class Downloading(val downloaded: Int, val total: Int) : DownloadEnhancePhase

    /** Every page is on disk; [finished] of [total] went through the enhancer. */
    data class Enhancing(val finished: Int, val total: Int, val failed: Int) : DownloadEnhancePhase
}

/** One chapter enhanced on disk right now, for the hub. */
@Immutable
data class DownloadEnhanceActivity(
    val chapterId: Long,
    val mangaTitle: String,
    val chapterName: String,
    val phase: DownloadEnhancePhase,
)

/**
 * How one chapter ended its download-time enhancement, kept after the download finishes. It is
 * what the chapter list badge and the reader's notice read (until R2.4's history replaces it).
 */
@Immutable
@Serializable
data class DownloadEnhancementRecord(
    val chapterId: Long,
    val total: Int,
    val done: Int,
    val skipped: Int,
    val failed: Int,
    /** The failure most pages shared, by [FailCause.name]; null when nothing failed. */
    val cause: String? = null,
    /** Wall-clock millis, for trimming the oldest records. */
    val at: Long,
) {
    /** Every page was enhanced or deliberately left as it was (too large). */
    val isFullyEnhanced: Boolean get() = total > 0 && failed == 0 && done + skipped >= total

    val failCause: FailCause? get() = cause?.let { name -> FailCause.entries.firstOrNull { it.name == name } }
}

/** Why the reader shows an original page where the user expects an enhanced one. */
@Immutable
sealed interface DownloadEnhanceNotice {
    /** Downloaded with enhancement off, or before it existed. */
    data object NotEnhanced : DownloadEnhanceNotice

    /** Enhanced while downloading, but [failed] of [total] pages could not be. */
    data class Partial(val failed: Int, val total: Int, val cause: FailCause?) : DownloadEnhanceNotice

    /** Read from the source: "only when downloading" never enhances these. */
    data object NotDownloaded : DownloadEnhanceNotice
}

object DownloadUpscaleRules {

    /** Records kept; the oldest go first. */
    const val MAX_RECORDS = 2_000

    /**
     * The queue row's phase. Pages appear in [progress] once downloaded (they enter the enhancer
     * right away), so a page with no state is one still downloading. Null when the download is
     * not enhanced (no entry): the row keeps the plain "n/total".
     */
    fun phase(progress: ChapterUpscaleProgress?): DownloadEnhancePhase? {
        if (progress == null || progress.origin != UpscaleOrigin.DOWNLOAD || progress.total == 0) return null
        val downloaded = progress.pages.count { it != PageState.NONE }
        if (downloaded < progress.total) return DownloadEnhancePhase.Downloading(downloaded, progress.total)
        val failed = progress.count(PageState.FAILED)
        val finished = progress.count(PageState.DONE) + progress.count(PageState.SKIPPED) + failed
        return DownloadEnhancePhase.Enhancing(finished, progress.total, failed)
    }

    /**
     * The image files of one downloaded page among [names] (a folder listing): the page's own
     * file (`007.jpg`) or, when "split tall images" cut it, every part (`007__001.jpg` …
     * `007__004.jpg`), in order. Download-time enhancement used to take only the first match, so
     * parts 2 and up stayed original while the page counted as enhanced.
     */
    fun pageFiles(names: List<String>, filename: String): List<String> =
        names.filter { it.startsWith("$filename.") || it.startsWith("${filename}__") }
            .filterNot { it.endsWith(".tmp") }
            .sorted()

    /**
     * The files of a downloaded chapter grouped by page, in the order of [sortedNames]: the parts
     * of a split page (`007__001.jpg` …) are one page, like the download counts them. "Enhance
     * now" counts pages this way too, so both say "N pages" about the same chapter.
     */
    fun groupByPage(sortedNames: List<String>): List<List<String>> =
        sortedNames.groupBy { name -> name.substringBeforeLast('.').substringBefore("__") }.values.toList()

    /**
     * One page's result from the results of its image files. A page counts as enhanced only when
     * every part is: one failed part fails the page (its cause is the page's), and a page with a
     * part left as it was (too large) is skipped, never done. No file at all is a failure. A page
     * whose parts were all enhanced before (`cacheHit`) is one too, so it adds no time sample.
     */
    fun pageResult(parts: List<UpscaleResult>): UpscaleResult {
        if (parts.isEmpty()) return UpscaleResult.Failed(FailCause.DECODE, "no image file")
        parts.firstOrNull { it is UpscaleResult.Failed }?.let { return it }
        parts.firstOrNull { it is UpscaleResult.Skipped }?.let { return it }
        return UpscaleResult.Done(cacheHit = parts.all { it is UpscaleResult.Done && it.cacheHit })
    }

    /**
     * Where the reader's download notice goes, given the indicator's corner
     * (`enhancementOverlayPosition`: 0 bottom start, 1 bottom end, 2 top start, 3 top end): at the
     * top centre when the indicator is at the bottom, else at the bottom centre above the page
     * number. It used to share the indicator's corner, 320 dp wide, and covered "1 / 40".
     */
    fun noticeAtTop(indicatorPosition: Int): Boolean = indicatorPosition != 2 && indicatorPosition != 3

    /**
     * The image files among [names] (one downloaded chapter) that are enhanced already, so
     * "Enhance now" only does the rest and never upscales a file twice (a second pass made the
     * enhanced parts of a partial download 4×). In order of trust:
     * 1. the "enhanced" marker: every file is;
     * 2. the list of enhanced files written next to them ([manifest], see
     *    `DownloadEnhancer.ENHANCED_FILES`): exactly those;
     * 3. no list and no [record], or a record with nothing enhanced: none (downloaded without
     *    enhancement, or every page failed);
     * 4. a record of a chapter enhanced in full whose marker went missing: every file;
     * 5. a partial record from before the list existed: by width ([enhancedByWidth]).
     */
    fun alreadyEnhanced(
        names: List<String>,
        manifest: Set<String>?,
        hasMarker: Boolean,
        record: DownloadEnhancementRecord?,
        widthOf: (String) -> Int?,
    ): Set<String> = when {
        hasMarker -> names.toSet()
        manifest != null -> names.filterTo(LinkedHashSet()) { it in manifest }
        record == null || record.done == 0 -> emptySet()
        record.isFullyEnhanced -> names.toSet()
        else -> enhancedByWidth(names.associateWith(widthOf))
    }

    /** An enhanced file is at least this many times as wide as the chapter's narrowest file. */
    const val ENHANCED_WIDTH_RATIO = 1.5

    /**
     * Fallback of [alreadyEnhanced] for a partly enhanced download without a list: originals and
     * enhanced files sit side by side, and the narrowest file is an original. A file at least
     * [ENHANCED_WIDTH_RATIO] times as wide counts as enhanced. A file that is just wide (a credits
     * page) or whose size can't be read counts as enhanced too: it then stays as it is, which is
     * the safe side, since upscaling an enhanced file again is what this prevents.
     */
    fun enhancedByWidth(widths: Map<String, Int?>): Set<String> {
        val narrowest = widths.values.filterNotNull().filter { it > 0 }.minOrNull() ?: return widths.keys
        return widths.filterValues { it == null || it <= 0 || it >= narrowest * ENHANCED_WIDTH_RATIO }.keys
    }

    /** The list of enhanced files as stored: one file name per line. */
    fun parseEnhancedFiles(text: String): Set<String> =
        text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun encodeEnhancedFiles(names: Set<String>): String = names.sorted().joinToString(separator = "\n", postfix = "\n")

    /** The record a finished download leaves behind. */
    fun record(progress: ChapterUpscaleProgress, at: Long): DownloadEnhancementRecord {
        val failed = progress.count(PageState.FAILED)
        return DownloadEnhancementRecord(
            chapterId = progress.chapterId,
            total = progress.total,
            done = progress.count(PageState.DONE),
            skipped = progress.count(PageState.SKIPPED),
            // A page that never reached the enhancer was not enhanced either.
            failed = failed + progress.count(PageState.NONE),
            cause = if (failed > 0) dominantCause(progress)?.name else null,
            at = at,
        )
    }

    /**
     * Whether the chapter folder may carry the "enhanced" marker. The reader skips live
     * enhancement for every page of a marked chapter, so a chapter with a failed page must not be
     * marked: those pages would stay original forever. No entry keeps the old behaviour.
     */
    fun mayWriteMarker(progress: ChapterUpscaleProgress?): Boolean =
        progress == null || progress.pages.none { it == PageState.FAILED || it == PageState.NONE }

    /**
     * What the reader says when it opens a chapter while "only when downloading" is on.
     *
     * @param downloaded the chapter is read from its download.
     * @param record what the download left, if this build downloaded it.
     * @param hasMarker the download carries the marker (any settings), e.g. from an older build.
     */
    fun notice(
        enhanceOnDownload: Boolean,
        modeEnabled: Boolean,
        downloaded: Boolean,
        record: DownloadEnhancementRecord?,
        hasMarker: Boolean,
    ): DownloadEnhanceNotice? {
        if (!enhanceOnDownload || !modeEnabled) return null
        if (!downloaded) return DownloadEnhanceNotice.NotDownloaded
        if (record != null) {
            return if (record.isFullyEnhanced) {
                null
            } else {
                DownloadEnhanceNotice.Partial(record.failed, record.total, record.failCause)
            }
        }
        return if (hasMarker) null else DownloadEnhanceNotice.NotEnhanced
    }

    /** Adds or replaces [record] and drops the oldest past [max]. */
    fun put(
        records: Map<Long, DownloadEnhancementRecord>,
        record: DownloadEnhancementRecord,
        max: Int = MAX_RECORDS,
    ): Map<Long, DownloadEnhancementRecord> {
        val next = records + (record.chapterId to record)
        if (next.size <= max) return next
        return next.values.sortedByDescending { it.at }.take(max).associateBy { it.chapterId }
    }

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(records: Map<Long, DownloadEnhancementRecord>): String =
        json.encodeToString(ListSerializer(DownloadEnhancementRecord.serializer()), records.values.toList())

    fun decode(raw: String?): Map<Long, DownloadEnhancementRecord> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            json.decodeFromString(ListSerializer(DownloadEnhancementRecord.serializer()), raw)
                .associateBy { it.chapterId }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    private fun dominantCause(progress: ChapterUpscaleProgress): FailCause? =
        progress.failures.values.groupingBy { it.cause }.eachCount().maxByOrNull { it.value }?.key
}
// MIKO <--
