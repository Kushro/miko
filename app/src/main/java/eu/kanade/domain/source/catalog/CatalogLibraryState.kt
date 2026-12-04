package eu.kanade.domain.source.catalog

import tachiyomi.domain.manga.model.Manga

/*
 * MIKO — R1.7: "is this title in the library?" for the catalog surfaces.
 *
 * The catalog pages are no longer backed by one database subscription per title, so the `Manga`
 * a page holds is a snapshot taken when the page loaded. Whether a title is in the library is
 * read from one screen-level set of favorite ids instead; these helpers are the only place that
 * decides between the two, so every cell, toggle and selection path agrees.
 */

/**
 * The library state of the title [mangaId]: membership in [favoriteIds], or the page snapshot
 * [snapshotFavorite] while the set has not been read yet (`null`).
 */
fun isInLibrary(mangaId: Long, snapshotFavorite: Boolean, favoriteIds: Set<Long>?): Boolean {
    return favoriteIds?.contains(mangaId) ?: snapshotFavorite
}

/** This snapshot with [Manga.favorite] taken from [favoriteIds]; the same instance when it already agrees. */
fun Manga.withLibraryState(favoriteIds: Set<Long>?): Manga {
    val inLibrary = isInLibrary(id, favorite, favoriteIds)
    return if (inLibrary == favorite) this else copy(favorite = inLibrary)
}

/** [withLibraryState] over a list; the same list instance when no entry changed. */
fun List<Manga>.withLibraryState(favoriteIds: Set<Long>?): List<Manga> {
    if (favoriteIds == null || none { (it.id in favoriteIds) != it.favorite }) return this
    return map { it.withLibraryState(favoriteIds) }
}

/** One set out of the favorite ids read per source. */
fun mergeFavoriteIds(perSource: Iterable<Collection<Long>>): Set<Long> {
    return perSource.flatMapTo(HashSet()) { it }
}
