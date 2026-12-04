package eu.kanade.presentation.more.stats.data

/**
 * R4.4 (C2-37, STA-01): what the title counters of Statistics count, kept pure so the rules are
 * unit-tested. "Started" used to mean "has a chapter marked read", so a title opened four times
 * still showed 0; "on the device" meant the local source and sat next to the download count.
 */
object StatsCounts {

    /** A title counts as started once any chapter was marked read or opened (it has history). */
    fun isStarted(readCount: Long, lastRead: Long): Boolean = readCount > 0 || lastRead > 0

    /** A title counts as having downloads with at least one chapter on the device, even partially. */
    fun hasDownloads(downloadedChapters: Int): Boolean = downloadedChapters > 0
}
