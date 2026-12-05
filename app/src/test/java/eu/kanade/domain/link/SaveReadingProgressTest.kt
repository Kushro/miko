// MIKO --> Link: SaveReadingProgress saves like the phone's reader, with the reader's interactors.
package eu.kanade.domain.link

import android.app.Application
import eu.kanade.domain.link.interactor.SaveReadingProgress
import eu.kanade.domain.source.interactor.GetIncognitoState
import eu.kanade.domain.track.interactor.TrackChapter
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.track.BaseTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.link.backend.FakePreference
import eu.kanade.tachiyomi.link.backend.testChapter
import eu.kanade.tachiyomi.link.backend.testManga
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.interactor.GetChapter
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.interactor.UpdateChapter
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.history.interactor.UpsertHistory
import tachiyomi.domain.history.model.HistoryUpdate
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.domain.track.model.Track
import java.lang.reflect.Modifier
import java.util.Date

class SaveReadingProgressTest {

    private val manga = testManga(id = 1)

    // Reading order (source order, newest first in the source): 1, 2, 3. Chapter 4 repeats number 3.
    private val chapters = listOf(
        testChapter(id = 1, number = 1.0, sourceOrder = 3, read = true),
        testChapter(id = 2, number = 2.0, sourceOrder = 2, read = true),
        testChapter(id = 3, number = 3.0, sourceOrder = 1),
        testChapter(id = 4, number = 3.0, sourceOrder = 0),
    )

    private val context = mockk<Application>()
    private val getChapter = mockk<GetChapter> {
        chapters.forEach { chapter -> coEvery { await(chapter.id) } returns chapter }
        coEvery { await(99L) } returns null
    }
    private val getManga = mockk<GetManga> { coEvery { await(1L) } returns manga }
    private val getChaptersByMangaId = mockk<GetChaptersByMangaId> {
        coEvery { await(1L, any()) } returns chapters
    }
    private val incognito = FakePreference("incognito", false)
    private val getIncognitoState = mockk<GetIncognitoState> { every { await(any()) } answers { incognito.get() } }
    private val updateChapter = mockk<UpdateChapter> {
        coEvery { await(any()) } just runs
        coEvery { awaitAll(any()) } just runs
    }
    private val upsertHistory = mockk<UpsertHistory> { coEvery { await(any()) } just runs }
    // One tracker bound to the title; TrackChapter moves it to the chapter unless told to fail.
    private var tracks = listOf(track(lastChapterRead = 2.0))
    private var loggedIn = true
    private var trackerUpdateFails = false
    private val getTracks = mockk<GetTracks> { coEvery { await(1L) } answers { tracks } }
    private val tracker = mockk<BaseTracker> { every { isLoggedIn } answers { loggedIn } }
    private val trackerManager = mockk<TrackerManager>().also { every { it.get(any<Long>()) } returns tracker }
    private val trackChapter = mockk<TrackChapter> {
        coEvery { await(any(), any(), any(), any()) } answers {
            val number = thirdArg<Double>()
            if (!trackerUpdateFails) tracks = tracks.map { it.copy(lastChapterRead = number) }
            Unit
        }
    }
    private val downloadManager = mockk<DownloadManager>(relaxed = true)

    private val removeAfterReadSlots = FakePreference("remove_after_read_slots", -1)
    private val markDuplicates = FakePreference("mark_duplicate_read_chapter_read", emptySet<String>())
    private val autoUpdateTrack = FakePreference("pref_auto_update_manga_sync_key", true)
    private val saveProgress = FakePreference("pref_link_save_progress", true)
    private val updateTrackers = FakePreference("pref_link_update_trackers", true)

    private val useCase = SaveReadingProgress(
        context = context,
        getChapter = getChapter,
        getManga = getManga,
        getChaptersByMangaId = getChaptersByMangaId,
        getIncognitoState = getIncognitoState,
        updateChapter = updateChapter,
        upsertHistory = upsertHistory,
        trackChapter = trackChapter,
        getTracks = getTracks,
        trackerManager = trackerManager,
        downloadManager = downloadManager,
        downloadPreferences = mockk<DownloadPreferences> {
            every { removeAfterReadSlots() } returns removeAfterReadSlots
        },
        libraryPreferences = mockk<LibraryPreferences> {
            every { markDuplicateReadChapterAsRead() } returns markDuplicates
        },
        trackPreferences = mockk<TrackPreferences> { every { autoUpdateTrack() } returns autoUpdateTrack },
        linkPreferences = mockk<LinkPreferences> {
            every { saveProgress() } returns saveProgress
            every { updateTrackers() } returns updateTrackers
        },
        clock = { 1_000L },
    )

    @Test
    fun `a page in the middle saves the page and the history, nothing else`() = runTest {
        val result = useCase.await(chapterId = 3, page = 4, totalPages = 20, finished = false, readDurationMs = 1500)!!

        result.saved shouldBe true
        result.read shouldBe false
        result.trackersUpdated shouldBe false
        coVerify { updateChapter.await(ChapterUpdate(id = 3, read = false, lastPageRead = 4)) }
        coVerify { upsertHistory.await(HistoryUpdate(3, Date(1_000L), 1500)) }
        coVerify(exactly = 0) { trackChapter.await(any(), any(), any(), any()) }
        coVerify(exactly = 0) { updateChapter.awaitAll(any()) }
    }

    @Test
    fun `incognito writes nothing`() = runTest {
        incognito.set(true)

        val result = useCase.await(3, 19, 20, finished = true, readDurationMs = 10)!!

        result.saved shouldBe false
        coVerify(exactly = 0) { updateChapter.await(any()) }
        coVerify(exactly = 0) { upsertHistory.await(any()) }
        coVerify(exactly = 0) { trackChapter.await(any(), any(), any(), any()) }
    }

    @Test
    fun `the Link setting save progress off writes nothing`() = runTest {
        saveProgress.set(false)

        useCase.await(3, 5, 20, finished = false, readDurationMs = 10)!!.saved shouldBe false
        coVerify(exactly = 0) { updateChapter.await(any()) }
        coVerify(exactly = 0) { upsertHistory.await(any()) }
    }

    @Test
    fun `the last page marks the chapter read and updates trackers`() = runTest {
        val result = useCase.await(3, 19, 20, finished = false, readDurationMs = 0)!!

        result.read shouldBe true
        result.trackersUpdated shouldBe true
        coVerify { updateChapter.await(ChapterUpdate(id = 3, read = true, lastPageRead = 19)) }
        coVerify { trackChapter.await(context, 1L, 3.0, any()) }
    }

    @Test
    fun `finished counts as the last page`() = runTest {
        useCase.await(3, 10, 20, finished = true, readDurationMs = 0)!!.read shouldBe true
    }

    @Test
    fun `trackers wait for both the phone auto-update and the Link setting`() = runTest {
        updateTrackers.set(false)
        useCase.await(3, 19, 20, finished = true, readDurationMs = 0)!!.trackersUpdated shouldBe false

        updateTrackers.set(true)
        autoUpdateTrack.set(false)
        useCase.await(3, 19, 20, finished = true, readDurationMs = 0)!!.trackersUpdated shouldBe false

        coVerify(exactly = 0) { trackChapter.await(any(), any(), any(), any()) }
    }

    @Test
    fun `trackers are not reported when every tracker is logged out`() = runTest {
        loggedIn = false

        useCase.await(3, 19, 20, finished = true, readDurationMs = 0)!!.trackersUpdated shouldBe false
        coVerify(exactly = 0) { trackChapter.await(any(), any(), any(), any()) }
    }

    @Test
    fun `trackers are not reported when the title has no tracker`() = runTest {
        tracks = emptyList()

        useCase.await(3, 19, 20, finished = true, readDurationMs = 0)!!.trackersUpdated shouldBe false
    }

    @Test
    fun `trackers are not reported when they are already past the chapter`() = runTest {
        tracks = listOf(track(lastChapterRead = 5.0))

        useCase.await(3, 19, 20, finished = true, readDurationMs = 0)!!.trackersUpdated shouldBe false
    }

    @Test
    fun `trackers are not reported when the update failed`() = runTest {
        trackerUpdateFails = true

        useCase.await(3, 19, 20, finished = true, readDurationMs = 0)!!.trackersUpdated shouldBe false
        coVerify { trackChapter.await(context, 1L, 3.0, any()) }
    }

    @Test
    fun `delete after read removes the chapter the slots point at`() = runTest {
        removeAfterReadSlots.set(1)

        useCase.await(3, 19, 20, finished = true, readDurationMs = 0)

        coVerify { downloadManager.enqueueChaptersToDelete(listOf(chapters[1]), manga) }
        coVerify { downloadManager.deletePendingChapters() }
    }

    @Test
    fun `duplicates of the finished chapter are marked read when the phone does it`() = runTest {
        markDuplicates.set(setOf(LibraryPreferences.MARK_DUPLICATE_CHAPTER_READ_EXISTING))

        useCase.await(3, 19, 20, finished = true, readDurationMs = 0)

        coVerify { updateChapter.awaitAll(listOf(ChapterUpdate(id = 4, read = true))) }
    }

    @Test
    fun `duplicates stay unread when the phone does not mark them`() = runTest {
        useCase.await(3, 19, 20, finished = true, readDurationMs = 0)

        coVerify(exactly = 0) { updateChapter.awaitAll(any()) }
    }

    @Test
    fun `unknown chapter is null`() = runTest {
        useCase.await(99, 0, 1, finished = false, readDurationMs = 0) shouldBe null
    }

    @Test
    fun `the page is clamped to the chapter`() = runTest {
        useCase.await(3, 500, 20, finished = false, readDurationMs = 0)!!.page shouldBe 19
    }

    /**
     * Parity with the phone: every interactor and setting SaveReadingProgress uses is one the
     * reader (`ReaderViewModel`) holds too, apart from what only Link needs. If the reader moves
     * to another interactor, this fails and SaveReadingProgress must follow.
     */
    @Test
    fun `SaveReadingProgress uses the same interactors as the reader`() {
        val readerFieldTypes = Class
            .forName("eu.kanade.tachiyomi.ui.reader.ReaderViewModel", false, javaClass.classLoader)
            .declaredFields
            .filterNot { Modifier.isStatic(it.modifiers) }
            .map { it.type }
            .toSet()
        val linkOnly = setOf(
            Application::class.java, // TrackChapter needs a Context; the reader takes Injekt's.
            GetChapter::class.java, // the web sends a chapter id; the reader already holds the chapter.
            LinkPreferences::class.java,
            Function0::class.java, // clock
            // Read before and after TrackChapter only to tell whether a tracker really moved.
            GetTracks::class.java,
            TrackerManager::class.java,
        )
        val useCaseTypes = SaveReadingProgress::class.java.declaredConstructors
            .filterNot { it.isSynthetic }
            .maxBy { it.parameterCount }
            .parameterTypes
            .filterNot { it in linkOnly }

        readerFieldTypes shouldContainAll useCaseTypes
        useCaseTypes shouldContainAll listOf(
            GetIncognitoState::class.java,
            UpdateChapter::class.java,
            UpsertHistory::class.java,
            TrackChapter::class.java,
            DownloadManager::class.java,
        )
    }
}

private fun track(lastChapterRead: Double) = Track(
    id = 10,
    mangaId = 1,
    trackerId = 2,
    remoteId = 3,
    libraryId = null,
    title = "Title",
    lastChapterRead = lastChapterRead,
    totalChapters = 0,
    status = 0,
    score = 0.0,
    remoteUrl = "",
    startDate = 0,
    finishDate = 0,
    private = false,
)
// MIKO <--
