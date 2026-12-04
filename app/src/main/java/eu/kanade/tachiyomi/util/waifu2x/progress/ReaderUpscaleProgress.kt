package eu.kanade.tachiyomi.util.waifu2x.progress

import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.ImageEnhancementCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

// MIKO --> R2.1
/**
 * The reader's side of the progress store: opens the entry of the chapter being read (one slot
 * per page, so the total is the chapter's page count), evicts it when the reader moves on, and
 * rebuilds it when the enhancement settings change. Replaces the file-stat polling loop that
 * used to live in `ReaderViewModel` (C2-02, C2-03).
 */
class ReaderUpscaleProgress(
    private val store: UpscaleProgressStore,
    private val preferences: ReaderPreferences,
    scope: CoroutineScope,
) {
    @Volatile
    private var chapter: ReaderChapter? = null

    @Volatile
    private var mangaTitle: String = ""

    init {
        scope.launch {
            combine(
                listOf<Flow<Any>>(
                    preferences.enhancementMode().changes(),
                    preferences.enhanceOnDownload().changes(),
                    preferences.remoteUpscalerHost().changes(),
                    preferences.remoteUpscalerPort().changes(),
                    preferences.realCuganNoiseLevel().changes(),
                    preferences.realCuganScale().changes(),
                    preferences.realCuganModel().changes(),
                    preferences.realCuganMaxSizeWidth().changes(),
                    preferences.realCuganMaxSizeHeight().changes(),
                    preferences.realCuganResizeLargeImage().changes(),
                ),
            ) { settingsKey() }
                .distinctUntilChanged()
                .drop(1)
                // Typing a server address changes the hash on every key; rebuild once it settles.
                .debounce(SETTINGS_SETTLE_MS)
                .collect {
                    // A new configuration describes a different disk: rebuild against the cache.
                    store.onConfigChanged(enhancementConfigHash(preferences))
                    // The rebuilt entry starts with no state: the reader queues it again at once.
                    open(requeue = true)
                }
        }
        // The strategy sends the same pages to the same server and writes the same cache: it
        // only changes the pacing. It used to rebuild the entry, which lost the page in flight.
        scope.launch {
            preferences.remoteUpscaleStrategy().changes()
                .distinctUntilChanged()
                .drop(1)
                .collect { strategy ->
                    store.onPacingChanged(
                        UpscaleProgressReducer.pacingFor(preferences.enhancementMode().get(), strategy),
                    )
                }
        }
    }

    /** The reader made [chapter] the active one (first load or moving to the next/previous). */
    fun onChapterLoaded(chapter: ReaderChapter, mangaTitle: String) {
        val previous = this.chapter?.chapter?.id
        val current = chapter.chapter.id
        if (previous != null && previous != current) store.onChapterClosed(previous, UpscaleOrigin.READER)
        this.chapter = chapter
        this.mangaTitle = mangaTitle
        open()
    }

    /** The reader is going away; R2.4 will write the history row before this eviction. */
    fun close() {
        chapter?.chapter?.id?.let { store.onChapterClosed(it, UpscaleOrigin.READER) }
        chapter = null
    }

    private fun open(requeue: Boolean = false) {
        val chapter = chapter ?: return
        val chapterId = chapter.chapter.id ?: return
        val mangaId = chapter.chapter.manga_id ?: return
        val pages = chapter.pages
        val mode = preferences.enhancementMode().get()
        val live = mode != EnhancementMode.NONE && !preferences.enhanceOnDownload().get()
        // A chapter enhanced at download time is shown as stored: nothing to do live.
        if (!live || pages.isNullOrEmpty() || pages.any { it.alreadyUpscaled }) {
            store.onChapterClosed(chapterId, UpscaleOrigin.READER)
            return
        }
        store.onServerState(
            if (mode == EnhancementMode.REMOTE && preferences.remoteUpscalerHost().get().isBlank()) {
                ServerState.NotConfigured
            } else {
                ServerState.Ok
            },
        )
        store.onChapterOpened(
            chapterId = chapterId,
            mangaId = mangaId,
            mangaTitle = mangaTitle,
            chapterName = chapter.chapter.name,
            origin = UpscaleOrigin.READER,
            mode = mode,
            variants = pages.map { it.enhancementKeySuffix },
            configHash = enhancementConfigHash(preferences),
            pacing = UpscaleProgressReducer.pacingFor(mode, preferences.remoteUpscaleStrategy().get()),
            requeue = requeue,
        )
    }

    /** What the entry describes; the remote strategy is not part of it (see init). */
    private fun settingsKey(): String = buildString {
        append(preferences.enhancementMode().get())
        append('|').append(preferences.enhanceOnDownload().get())
        append('|').append(enhancementConfigHash(preferences))
    }

    private companion object {
        const val SETTINGS_SETTLE_MS = 500L
    }
}

/**
 * Config hash of the live settings. Mirrors exactly the hash the decoder and the page holders
 * write the cache with (live mode pins inputScale = 100), so a scan lines up with the disk.
 */
fun enhancementConfigHash(preferences: ReaderPreferences): String =
    if (preferences.enhancementMode().get() == EnhancementMode.REMOTE) {
        ImageEnhancementCache.getRemoteConfigHash(
            preferences.remoteUpscalerHost().get(),
            preferences.remoteUpscalerPort().get(),
        )
    } else {
        ImageEnhancementCache.getConfigHash(
            noise = preferences.realCuganNoiseLevel().get(),
            scale = preferences.realCuganScale().get(),
            inputScale = 100,
            model = preferences.realCuganModel().get(),
            maxWidth = preferences.realCuganMaxSizeWidth().get(),
            maxHeight = preferences.realCuganMaxSizeHeight().get(),
            resizeEnabled = preferences.realCuganResizeLargeImage().get(),
        )
    }
// MIKO <--
