// MIKO --> Link improvements: POST /manga answers before the network part of an add.
package eu.kanade.tachiyomi.link.backend

import eu.kanade.domain.journal.LibraryActions
import eu.kanade.domain.link.LinkPreferences
import eu.kanade.domain.track.interactor.AddTracks
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.journal.model.CategoryAssignment
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.link.api.AddMangaRequest

class AppLinkBackendAddTest {

    private val manga = testManga(id = 1) // not initialised, no chapters: details pending

    // Holds the background job at its first step (enhanced trackers) until the test releases it.
    private val gate = CompletableDeferred<Unit>()

    private val libraryActions = mockk<LibraryActions> {
        coEvery { add(any(), any(), any(), any(), any()) } returns mockk(relaxed = true)
    }
    private val addTracks = mockk<AddTracks> {
        coEvery { bindEnhancedTrackers(any(), any()) } coAnswers { gate.await() }
    }

    private val backend = AppLinkBackend(
        context = mockk(relaxed = true),
        linkPreferences = mockk<LinkPreferences> {
            every { showHiddenCategories() } returns FakePreference("show_hidden", false)
        },
        basePreferences = mockk(relaxed = true),
        libraryPreferences = mockk<LibraryPreferences> {
            every { defaultCategory() } returns FakePreference("default_category", -1)
        },
        readerPreferences = mockk(relaxed = true),
        sourcePreferences = mockk(relaxed = true),
        sourceManager = mockk(relaxed = true),
        getManga = mockk<GetManga> { coEvery { await(1L) } returns manga },
        getLibraryManga = mockk(relaxed = true),
        getCategories = mockk<GetCategories> { coEvery { await() } returns emptyList() },
        getCategoryLibrarySettings = mockk(relaxed = true),
        reorderCategory = mockk(relaxed = true),
        getChapter = mockk(relaxed = true),
        getChaptersByMangaId = mockk<GetChaptersByMangaId> { coEvery { await(1L, any()) } returns emptyList() },
        getMergedChaptersByMangaId = mockk(relaxed = true),
        updateChapter = mockk(relaxed = true),
        setReadStatus = mockk(relaxed = true),
        getDuplicateLibraryManga = mockk(relaxed = true),
        libraryActions = libraryActions,
        libraryMutations = mockk(relaxed = true),
        updateManga = mockk(relaxed = true),
        updateMangaFromRemote = mockk(relaxed = true),
        migrateMangaUseCase = mockk(relaxed = true),
        getIncognitoState = mockk(relaxed = true),
        saveReadingProgress = mockk(relaxed = true),
        downloadManager = mockk(relaxed = true),
        coverCache = mockk(relaxed = true),
        linkSearch = mockk(relaxed = true),
        images = mockk(relaxed = true),
        linkEvents = mockk<LinkEvents>(relaxed = true) { every { flow() } returns emptyFlow() },
        addTracks = addTracks,
    )

    @Test
    fun `the add answers once the title is in the library, before trackers and details`() = runTest {
        val response = backend.addToLibrary(AddMangaRequest(mangaId = 1, categoryIds = emptyList(), force = true))

        response.mangaId shouldBe 1
        response.detailsPending shouldBe true
        // Favourite + categories through the journaled path, without its own network follow-up.
        coVerify {
            libraryActions.add(
                listOf(manga),
                CategoryAssignment.Replace(emptyList()),
                any(),
                bindTrackers = false,
                fetchRemote = false,
            )
        }
        // The background job has started and is still waiting on the trackers.
        coVerify(timeout = 5_000) { addTracks.bindEnhancedTrackers(manga, any()) }
        gate.isCompleted shouldBe false
    }
}
// MIKO <--
