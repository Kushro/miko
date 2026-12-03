package tachiyomi.domain.journal.interactor

import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.model.Manga

/**
 * MIKO — the default chapter flags a title gets when it enters the library. Every add path
 * (catalog, bulk, details) goes through [LibraryMutations.addToLibrary], so a title gets the same
 * flags wherever it was added from.
 */
fun interface ChapterFlagsDefaults {
    fun applyTo(currentFlags: Long): Long
}

/** Same masks and preferences as `SetMangaChapterFlags.awaitSetAllFlags` via `SetMangaDefaultChapterFlags`. */
class LibraryChapterFlagsDefaults(
    private val libraryPreferences: LibraryPreferences,
) : ChapterFlagsDefaults {

    override fun applyTo(currentFlags: Long): Long = with(libraryPreferences) {
        composeDefaultChapterFlags(
            currentFlags = currentFlags,
            unreadFilter = filterChapterByRead().get(),
            downloadedFilter = filterChapterByDownloaded().get(),
            bookmarkedFilter = filterChapterByBookmarked().get(),
            sortingMode = sortChapterBySourceOrNumber().get(),
            sortingDirection = sortChapterByAscendingOrDescending().get(),
            displayMode = displayChapterByNameOrNumber().get(),
        )
    }
}

/** Keeps only the KMK scanlator-priority bit of [currentFlags] and sets every default mask. */
fun composeDefaultChapterFlags(
    currentFlags: Long,
    unreadFilter: Long,
    downloadedFilter: Long,
    bookmarkedFilter: Long,
    sortingMode: Long,
    sortingDirection: Long,
    displayMode: Long,
): Long {
    return (currentFlags and Manga.CHAPTER_SCANLATOR_PRIORITY_MASK)
        .withFlag(unreadFilter, Manga.CHAPTER_UNREAD_MASK)
        .withFlag(downloadedFilter, Manga.CHAPTER_DOWNLOADED_MASK)
        .withFlag(bookmarkedFilter, Manga.CHAPTER_BOOKMARKED_MASK)
        .withFlag(sortingMode, Manga.CHAPTER_SORTING_MASK)
        .withFlag(sortingDirection, Manga.CHAPTER_SORT_DIR_MASK)
        .withFlag(displayMode, Manga.CHAPTER_DISPLAY_MASK)
}

private fun Long.withFlag(flag: Long, mask: Long): Long = this and mask.inv() or (flag and mask)
