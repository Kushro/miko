package eu.kanade.tachiyomi.data.library

// MIKO --> R4.4 (C2-36, UPD-03): the nav badge said 1326 while the list said "Today 116", because
// the first sync of a title counted its whole back catalogue as new chapters.

/**
 * Whether the chapters an update found for a title count towards the "new chapters" badge: only
 * when the title already had chapters before the run ([chaptersBefore] > 0).
 */
fun countsAsNewChapters(chaptersBefore: Long): Boolean = chaptersBefore > 0
// MIKO <--
