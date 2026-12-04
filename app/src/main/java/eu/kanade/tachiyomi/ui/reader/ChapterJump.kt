package eu.kanade.tachiyomi.ui.reader

// MIKO -->
/**
 * A chapter picked in the reader's chapter list opens like the reader opened on it: at its saved
 * page while it is unread, or always with "preserve reading position" (the rule of
 * `ChapterLoader.loadChapter`), else at the first page.
 */
object ChapterJump {

    /**
     * The page index the picked chapter opens at. Read before the jump starts: the viewer may
     * select pages while the chapters change, and each selection writes `last_page_read`.
     */
    fun startPage(read: Boolean, lastPageRead: Int, preserveReadingPosition: Boolean): Int =
        if (!read || preserveReadingPosition) lastPageRead.coerceAtLeast(0) else 0
}
// MIKO <--
