package eu.kanade.tachiyomi.util.waifu2x.progress

import eu.kanade.tachiyomi.data.download.DownloadEnhancer
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> R2.5: the downloader's side of the progress store (design 2.4.6, finding C2-12).
/**
 * Opens an entry with [UpscaleOrigin.DOWNLOAD] when a chapter starts downloading with
 * "only enhance when downloading", feeds it from [DownloadEnhancer], and, when the download ends,
 * keeps how it went in [DownloadEnhancementLedger] before evicting the entry. Keeps the edits in
 * `Downloader` to one call per hook.
 */
object DownloadUpscaleProgress {
    private val store by lazy { Injekt.get<UpscaleProgressStore>() }
    private val preferences by lazy { Injekt.get<ReaderPreferences>() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * A download moved to "downloading" with its page list known. Without enhancement any older
     * record of the chapter is dropped: the files about to be written are originals.
     */
    fun onDownloadStarted(download: Download, pageCount: Int, enhance: Boolean) {
        val chapterId = download.chapter.id
        if (!enhance) {
            DownloadEnhancementLedger.remove(chapterId)
            return
        }
        open(chapterId, download.manga.id, download.manga.title, download.chapter.name, pageCount)
        scope.launch {
            // Done, failed, paused or cancelled: the first status after "downloading" ends it.
            val end = download.statusFlow.first { it != Download.State.DOWNLOADING }
            finish(chapterId, keepRecord = end == Download.State.DOWNLOADED)
        }
    }

    /** Opens the entry of a chapter whose files are about to be enhanced (download or "Enhance now"). */
    fun open(chapterId: Long, mangaId: Long, mangaTitle: String, chapterName: String, pageCount: Int) {
        val mode = preferences.enhancementMode().get()
        store.onChapterOpened(
            chapterId = chapterId,
            mangaId = mangaId,
            mangaTitle = mangaTitle,
            chapterName = chapterName,
            origin = UpscaleOrigin.DOWNLOAD,
            mode = mode,
            variants = List(pageCount) { "" },
            configHash = DownloadEnhancer.computeConfigHash(preferences),
            pacing = UpscalePacing.SINGLE,
        )
    }

    /** The page's file is on disk and waits for the enhancer. */
    fun onPageQueued(chapterId: Long, page: Int) = store.onPageQueued(chapterId, page)

    fun onPageStarted(chapterId: Long, page: Int) = store.onPageStarted(chapterId, page)

    fun onPageResult(chapterId: Long, page: Int, result: UpscaleResult) = store.onPageResult(chapterId, page, result)

    fun onPageSettled(chapterId: Long, page: Int) = store.onPageSettled(chapterId, page)

    /** See [DownloadUpscaleRules.mayWriteMarker]. */
    fun mayWriteMarker(chapterId: Long): Boolean = DownloadUpscaleRules.mayWriteMarker(downloadEntry(chapterId))

    /** Keeps the result (when the files stay) and evicts the entry. */
    fun finish(chapterId: Long, keepRecord: Boolean) {
        val entry = downloadEntry(chapterId)
        if (keepRecord && entry != null) {
            DownloadEnhancementLedger.put(DownloadUpscaleRules.record(entry, System.currentTimeMillis()))
        }
        // The history row (origin DOWNLOAD, "When downloading") needs no call: R2.4's
        // UpscaleHistoryRecorder follows every store entry and closes the row on this eviction.
        store.onChapterClosed(chapterId, UpscaleOrigin.DOWNLOAD)
    }

    /** The queue row's phase for one chapter, read when the row binds. */
    fun phase(chapterId: Long): DownloadEnhancePhase? = DownloadUpscaleRules.phase(downloadEntry(chapterId))

    /** Phases of every chapter enhanced while downloading; changes only when a phase or count does. */
    fun phases(): Flow<Map<Long, DownloadEnhancePhase>> = store.snapshot
        .map { s ->
            s.chapters.values
                .filter { it.origin == UpscaleOrigin.DOWNLOAD }
                .mapNotNull { entry -> DownloadUpscaleRules.phase(entry)?.let { entry.chapterId to it } }
                .toMap()
        }
        .distinctUntilChanged()

    /** Chapters enhanced on disk right now (downloads and "Enhance now"), for the hub. */
    fun activity(): Flow<List<DownloadEnhanceActivity>> = store.snapshot
        .map { s ->
            s.chapters.values
                .filter { it.origin == UpscaleOrigin.DOWNLOAD }
                .mapNotNull { entry ->
                    DownloadUpscaleRules.phase(entry)?.let {
                        DownloadEnhanceActivity(entry.chapterId, entry.mangaTitle, entry.chapterName, it)
                    }
                }
        }
        .distinctUntilChanged()

    /** The live entry of a chapter being enhanced on disk, for the reader's notice. */
    fun entry(chapterId: Long): Flow<ChapterUpscaleProgress?> = store.snapshot
        .map { s -> s.chapters[chapterId]?.takeIf { it.origin == UpscaleOrigin.DOWNLOAD } }
        .distinctUntilChanged()

    private fun downloadEntry(chapterId: Long): ChapterUpscaleProgress? =
        store.snapshot.value.chapters[chapterId]?.takeIf { it.origin == UpscaleOrigin.DOWNLOAD }
}

/**
 * How each chapter's download-time enhancement ended. App state, not a backed-up preference: the
 * downloads it describes are not in backups either. Kept apart from R2.4's `upscale_history`
 * because that one is pruned to 100 rows / 30 days, while a download stays enhanced for good.
 */
object DownloadEnhancementLedger {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()

    private val preference by lazy {
        Injekt.get<PreferenceStore>().getString(Preference.appStateKey("miko_download_enhancement_records"), "")
    }

    val records: StateFlow<Map<Long, DownloadEnhancementRecord>> by lazy {
        preference.changes()
            .map(DownloadUpscaleRules::decode)
            .stateIn(scope, SharingStarted.Eagerly, DownloadUpscaleRules.decode(preference.get()))
    }

    /** Chapters every page of which was enhanced (or deliberately kept) while downloading. */
    val fullyEnhanced: StateFlow<Set<Long>> by lazy {
        records
            .map { map -> map.values.filter { it.isFullyEnhanced }.mapTo(HashSet()) { it.chapterId } }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, emptySet())
    }

    fun get(chapterId: Long): DownloadEnhancementRecord? = records.value[chapterId]

    fun put(record: DownloadEnhancementRecord) = synchronized(lock) {
        val current = DownloadUpscaleRules.decode(preference.get())
        preference.set(DownloadUpscaleRules.encode(DownloadUpscaleRules.put(current, record)))
    }

    fun remove(chapterId: Long) {
        // Every download without enhancement calls this: skip the write when there is nothing.
        if (chapterId !in records.value) return
        removeLocked(chapterId)
    }

    private fun removeLocked(chapterId: Long) = synchronized(lock) {
        val current = DownloadUpscaleRules.decode(preference.get())
        if (chapterId in current) preference.set(DownloadUpscaleRules.encode(current - chapterId))
    }
}
// MIKO <--
