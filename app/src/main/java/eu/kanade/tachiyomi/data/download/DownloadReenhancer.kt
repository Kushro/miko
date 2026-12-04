package eu.kanade.tachiyomi.data.download

import android.app.Application
import android.graphics.BitmapFactory
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadEnhancementLedger
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadUpscaleProgress
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadUpscaleRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import mihon.core.archive.CbzCrypto
import mihon.core.archive.ZipWriter
import mihon.core.archive.archiveReader
import tachiyomi.core.common.util.system.ImageUtil
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File

// MIKO --> R2.5: "Enhance now" for a chapter that was downloaded without enhancement.
/**
 * Enhances the files of a downloaded chapter in place, with the same per-page code the download
 * uses, and reports to the progress store as a download (so the reader's notice and the hub see
 * it). A CBZ is unpacked into the app cache, enhanced and packed again next to the original,
 * which is only replaced once the new archive is complete.
 */
object DownloadReenhancer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _running = MutableStateFlow<Set<Long>>(emptySet())

    /** Chapters being enhanced right now. */
    val running: StateFlow<Set<Long>> = _running.asStateFlow()

    /** Starts the work unless it already runs for [chapter]; returns whether it started. */
    fun start(manga: Manga, chapter: Chapter): Boolean {
        var started = false
        _running.update { current ->
            if (chapter.id in current) {
                current
            } else {
                started = true
                current + chapter.id
            }
        }
        if (!started) return false
        scope.launch {
            try {
                run(manga, chapter)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                logcat(LogPriority.ERROR, e) { "DownloadReenhancer: failed for chapter ${chapter.id}" }
                DownloadUpscaleProgress.finish(chapter.id, keepRecord = false)
            } finally {
                _running.update { it - chapter.id }
            }
        }
        return true
    }

    private suspend fun run(manga: Manga, chapter: Chapter) {
        val context = Injekt.get<Application>()
        val preferences = Injekt.get<ReaderPreferences>()
        val source = Injekt.get<SourceManager>().get(manga.source) ?: return
        val target = Injekt.get<DownloadProvider>()
            .findChapterDir(chapter.name, chapter.scanlator, chapter.url, manga.ogTitle, source)
            ?: return

        if (target.isFile) {
            val workDir = File(context.cacheDir, "miko_reenhance/${chapter.id}").apply {
                deleteRecursively()
                mkdirs()
            }
            try {
                val encrypted = unpack(context, target, workDir)
                val dir = UniFile.fromFile(workDir) ?: return
                if (enhanceFolder(context, preferences, manga, chapter, dir)) {
                    repack(context, target, dir, encrypted)
                }
            } finally {
                workDir.deleteRecursively()
            }
        } else {
            enhanceFolder(context, preferences, manga, chapter, target)
        }
        // Only once the files are in place: the reader's notice reads the record.
        DownloadUpscaleProgress.finish(chapter.id, keepRecord = true)
    }

    /**
     * Enhances the images of [dir] that are not enhanced yet ([DownloadUpscaleRules.alreadyEnhanced])
     * and writes the marker when no page failed. Returns whether the folder changed (a file was
     * rewritten, or the marker or the list of enhanced files was added).
     */
    private suspend fun enhanceFolder(
        context: Application,
        preferences: ReaderPreferences,
        manga: Manga,
        chapter: Chapter,
        dir: UniFile,
    ): Boolean {
        val listing = dir.listFiles().orEmpty().toList()
        val images = listing
            .filter { file -> file.isFile && ImageUtil.isImage(file.name) { file.openInputStream() } }
            .sortedWith { a, b -> a.name.orEmpty().compareToCaseInsensitiveNaturalOrder(b.name.orEmpty()) }
        if (images.isEmpty()) return false

        // A partly enhanced download keeps its enhanced files as they are: a second pass made
        // them 4× (and the CBZ 2.5 times as big).
        val manifest = DownloadEnhancer.readEnhancedFiles(listing)
        val enhanced = DownloadUpscaleRules.alreadyEnhanced(
            names = images.map { it.name.orEmpty() },
            manifest = manifest,
            hasMarker = listing.any { DownloadEnhancer.isMarker(it.name) },
            record = DownloadEnhancementLedger.get(chapter.id),
            widthOf = { name -> images.firstOrNull { it.name == name }?.let(::imageWidth) },
        )
        var changed = false
        if (manifest == null && enhanced.isNotEmpty()) {
            // Decided without a list (older download): write it, so the next pass reads it.
            DownloadEnhancer.addEnhancedFiles(dir, enhanced)
            changed = true
        }

        // Counted in pages, like the download: the parts of a split tall page are one page.
        val byName = images.associateBy { it.name.orEmpty() }
        val pages = DownloadUpscaleRules.groupByPage(images.map { it.name.orEmpty() })
            .map { names -> names.mapNotNull(byName::get) }
        DownloadUpscaleProgress.open(chapter.id, manga.id, manga.title, chapter.name, pages.size)
        pages.indices.forEach { DownloadUpscaleProgress.onPageQueued(chapter.id, it) }
        pages.forEachIndexed { index, files ->
            DownloadEnhancer.enhancePage(
                context,
                files,
                preferences,
                index,
                chapterId = chapter.id,
                alreadyEnhanced = enhanced,
                chapterDir = dir,
            ) { changed = true }
        }
        if (DownloadUpscaleProgress.mayWriteMarker(chapter.id)) {
            dir.listFiles().orEmpty().filter { DownloadEnhancer.isMarker(it.name) }.forEach { it.delete() }
            DownloadEnhancer.writeEnhancedMarker(dir, DownloadEnhancer.computeConfigHash(preferences))
            // The archive needs the marker too, even when every file was enhanced already.
            changed = true
        }
        return changed
    }

    /** Width of an image from its header alone, or null when it can't be read. */
    private fun imageWidth(file: UniFile): Int? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        file.openInputStream().use { BitmapFactory.decodeStream(it, null, bounds) }
        bounds.outWidth.takeIf { it > 0 }
    } catch (e: Exception) {
        null
    }

    /** Copies every file entry of [archive] into [workDir]; returns whether the archive was encrypted. */
    private fun unpack(context: Application, archive: UniFile, workDir: File): Boolean =
        archive.archiveReader(context).use { reader ->
            reader.useEntries { entries ->
                entries.filter { it.isFile }.forEach { entry ->
                    val out = File(workDir, entry.name.substringAfterLast('/'))
                    reader.getInputStream(entry.name)?.use { input ->
                        out.outputStream().use { input.copyTo(it) }
                    }
                }
            }
            reader.encrypted
        }

    /** Packs [dir] into a temporary archive next to [target], then swaps it in. */
    private fun repack(context: Application, target: UniFile, dir: UniFile, encrypted: Boolean) {
        val parent = target.parentFile ?: return
        val name = target.name ?: return
        val tmpName = "$name${Downloader.TMP_DIR_SUFFIX}"
        parent.findFile(tmpName)?.delete()
        val tmp = parent.createFile(tmpName) ?: return
        try {
            ZipWriter(context, tmp, encrypt = encrypted && CbzCrypto.isPasswordSet()).use { writer ->
                dir.listFiles().orEmpty().filter { it.isFile }.forEach { writer.write(it) }
            }
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
        target.delete()
        tmp.renameTo(name)
    }
}
// MIKO <--
