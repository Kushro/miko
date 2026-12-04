package tachiyomi.domain.manga.interactor

import tachiyomi.domain.library.service.PossibleDuplicates
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaWithChapterCount
import tachiyomi.domain.manga.repository.MangaRepository

class GetDuplicateLibraryManga(
    private val mangaRepository: MangaRepository,
) {

    suspend operator fun invoke(manga: Manga): List<MangaWithChapterCount> {
        // MIKO --> F-24: plus the titles that only read alike ("Possible duplicate")
        val duplicates = mangaRepository.getDuplicateLibraryManga(manga.id, manga.title.lowercase())
        return duplicates + similarLibraryManga(manga, duplicates)
        // MIKO <--
    }

    // MIKO -->
    private suspend fun similarLibraryManga(
        manga: Manga,
        found: List<MangaWithChapterCount>,
    ): List<MangaWithChapterCount> {
        val favorites = mangaRepository.getFavorites()
        val ids = PossibleDuplicates.similarIds(
            title = manga.title,
            candidates = favorites.map { it.id to it.title },
            exclude = found.mapTo(mutableSetOf(manga.id)) { it.manga.id },
        )
        if (ids.isEmpty()) return emptyList()
        val byId = favorites.associateBy { it.id }
        return ids.mapNotNull { id ->
            val similar = byId[id] ?: return@mapNotNull null
            // The inherited query counts the chapters the dialog shows; it finds the title by name.
            val chapterCount = mangaRepository.getDuplicateLibraryManga(manga.id, similar.title.lowercase())
                .firstOrNull { it.manga.id == id }
                ?.chapterCount
                ?: 0L
            MangaWithChapterCount(similar, chapterCount)
        }
    }
    // MIKO <--
}
