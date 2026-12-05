// MIKO --> Link: images for `/img/…`, streamed (never a whole chapter in memory).
package eu.kanade.tachiyomi.link.backend

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.graphics.drawable.toBitmap
import com.hippo.unifile.UniFile
import eu.kanade.domain.chapter.model.toSChapter
import eu.kanade.tachiyomi.data.cache.ChapterCache
import eu.kanade.tachiyomi.data.cache.CoverCache
import eu.kanade.tachiyomi.data.download.DownloadProvider
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import mihon.core.archive.ArchiveReader
import mihon.core.archive.archiveReader
import okhttp3.Response
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.ImageUtil
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.link.LinkImage
import tachiyomi.source.local.LocalSource
import tachiyomi.source.local.io.Format
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream

/**
 * Where every Link image comes from.
 *
 * - **Pages**: the downloaded chapter (folder or archive, through [DownloadProvider]), the local
 *   source's own folder/archive, otherwise the source: page list from [ChapterCache] or
 *   `getPageList`, image from [ChapterCache] or `HttpSource.getImage` with the source's own client
 *   (headers, Cloudflare interceptor). Fetched images land in [ChapterCache], as in the reader,
 *   and are streamed from there.
 * - **Covers**: the custom cover, then [CoverCache], then the source (stored in [CoverCache] for
 *   library titles, as the app's cover fetcher does).
 * - **Source icons**: the extension icon or the parser icon, as PNG.
 *
 * The resolved page list of the last few chapters is kept so `/img/page/{id}/{n}` does not list
 * a folder or archive, or ask the source, once per page.
 */
class LinkImageProvider(
    private val context: Application,
    private val sourceManager: SourceManager,
    private val downloadProvider: DownloadProvider,
    private val chapterCache: ChapterCache,
    private val coverCache: CoverCache,
    private val extensionManager: ExtensionManager,
    private val networkHelper: NetworkHelper,
) {

    /** A chapter's pages once resolved. */
    private sealed interface ChapterPages {
        val size: Int

        class Files(val files: List<UniFile>) : ChapterPages {
            override val size get() = files.size
        }

        class Archive(val file: UniFile, val entries: List<String>) : ChapterPages {
            override val size get() = entries.size
        }

        class Online(val source: HttpSource, val pages: List<Page>) : ChapterPages {
            override val size get() = pages.size
        }
    }

    private val pagesMutex = Mutex()
    private val recentPages = object : LinkedHashMap<Long, ChapterPages>(RECENT_CHAPTERS, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, ChapterPages>?) = size > RECENT_CHAPTERS
    }

    /** Number of pages of [chapter]; may hit the network. Failures propagate (the caller maps them). */
    suspend fun pageCount(manga: Manga, chapter: Chapter): Int = resolvePages(manga, chapter, fresh = true).size

    /** Page [index] of [chapter], or null when it does not exist. */
    suspend fun openPage(manga: Manga, chapter: Chapter, index: Int): LinkImage? = withIOContext {
        val pages = resolvePages(manga, chapter, fresh = false)
        if (index !in 0..<pages.size) return@withIOContext null
        when (pages) {
            is ChapterPages.Files -> {
                val file = pages.files[index]
                val stream = file.openInputStream() ?: return@withIOContext null
                sniffed(stream, file.length().takeIf { it > 0 })
            }
            is ChapterPages.Archive -> openArchiveEntry(pages.file, pages.entries[index])
            is ChapterPages.Online -> openOnlinePage(pages.source, pages.pages[index])
        }
    }

    private suspend fun resolvePages(manga: Manga, chapter: Chapter, fresh: Boolean): ChapterPages = withIOContext {
        if (!fresh) pagesMutex.withLock { recentPages[chapter.id] }?.let { return@withIOContext it }
        val source = sourceManager.getOrStub(manga.source)
        val pages = localPages(source, manga, chapter)
            ?: downloadedPages(source, manga, chapter)
            ?: onlinePages(source, chapter)
        pagesMutex.withLock { recentPages[chapter.id] = pages }
        pages
    }

    private fun localPages(source: Source, manga: Manga, chapter: Chapter): ChapterPages? {
        if (source !is LocalSource) return null
        return when (val format = source.getFormat(chapter.toSChapter())) {
            is Format.Directory -> ChapterPages.Files(imageFiles(format.file, natural = true))
            is Format.Archive -> ChapterPages.Archive(format.file, archiveEntries(format.file))
            is Format.Epub -> error("EPUB chapters can only be read on the phone")
        }.also { if (it.size == 0) error("No pages in ${manga.ogTitle} / ${chapter.name}") }
    }

    private fun downloadedPages(source: Source, manga: Manga, chapter: Chapter): ChapterPages? {
        val dir = downloadProvider.findChapterDir(
            chapter.name,
            chapter.scanlator,
            chapter.url,
            manga.ogTitle,
            source,
        ) ?: return null
        val pages = if (dir.isFile) {
            ChapterPages.Archive(dir, archiveEntries(dir))
        } else {
            // Same order as DownloadManager.buildPageList.
            ChapterPages.Files(imageFiles(dir, natural = false))
        }
        return pages.takeIf { it.size > 0 }
    }

    private suspend fun onlinePages(source: Source, chapter: Chapter): ChapterPages {
        val httpSource = source as? HttpSource ?: error("Source not installed")
        val pages = try {
            chapterCache.getPageListFromCache(chapter)
        } catch (_: Exception) {
            httpSource.getPageList(chapter.toSChapter()).also { chapterCache.putPageListToCache(chapter, it) }
        }
        // Don't trust sources: our own indexing, as the reader does.
        return ChapterPages.Online(httpSource, pages.mapIndexed { i, page -> Page(i, page.url, page.imageUrl) })
    }

    private fun imageFiles(dir: UniFile, natural: Boolean): List<UniFile> {
        val files = dir.listFiles().orEmpty()
            .filter { it.isFile && ImageUtil.isImage(it.name) { it.openInputStream() } }
        return if (natural) {
            files.sortedWith { a, b -> a.name.orEmpty().compareToCaseInsensitiveNaturalOrder(b.name.orEmpty()) }
        } else {
            files.sortedBy { it.name }
        }
    }

    private fun archiveEntries(file: UniFile): List<String> = file.archiveReader(context).use { reader ->
        reader.useEntries { entries ->
            entries
                .filter { it.isFile && ImageUtil.isImage(it.name) { reader.getInputStream(it.name)!! } }
                .map { it.name }
                .sortedWith { a, b -> a.compareToCaseInsensitiveNaturalOrder(b) }
                .toList()
        }
    }

    /** The archive stays mapped until the server closes the stream. */
    private fun openArchiveEntry(file: UniFile, entry: String): LinkImage? {
        val reader = file.archiveReader(context)
        val stream = reader.getInputStream(entry)
        if (stream == null) {
            reader.close()
            return null
        }
        return sniffed(ClosingInputStream(stream, reader), null)
    }

    private suspend fun openOnlinePage(source: HttpSource, page: Page): LinkImage {
        if (page.imageUrl.isNullOrEmpty()) {
            page.imageUrl = source.getImageUrl(page)
        }
        val imageUrl = page.imageUrl!!
        if (!chapterCache.isImageInCache(imageUrl)) {
            chapterCache.putImageToCache(imageUrl, source.getImage(page))
        }
        val file = chapterCache.getImageFile(imageUrl)
        return sniffed(file.inputStream(), file.length())
    }

    /** Cover of [manga]: custom cover, cover cache, then the source. Null when it has none. */
    suspend fun openCover(manga: Manga): LinkImage? = withIOContext {
        coverCache.getCustomCoverFile(manga.id).takeIf { it.exists() }?.let { return@withIOContext fileImage(it) }
        val url = manga.thumbnailUrl?.takeIf { it.isNotBlank() } ?: return@withIOContext null
        coverCache.getCoverFile(url)?.takeIf { it.exists() }?.let { return@withIOContext fileImage(it) }
        when {
            url.startsWith("/") || url.startsWith("file://") ->
                File(url.substringAfter("file://")).takeIf { it.exists() }?.let(::fileImage)
            url.startsWith("content") ->
                context.contentResolver.openInputStream(Uri.parse(url))?.let { sniffed(it, null) }
            else -> fetchCover(manga, url)
        }
    }

    private suspend fun fetchCover(manga: Manga, url: String): LinkImage {
        val source = sourceManager.get(manga.source) as? HttpSource
        val client = source?.client ?: networkHelper.client
        val request = if (source != null) GET(url, source.headers) else GET(url)
        val response = client.newCall(request).awaitSuccess()
        // Library covers are kept, as the app's cover fetcher keeps them; others are just passed through.
        val cacheFile = if (manga.favorite) coverCache.getCoverFile(url) else null
        if (cacheFile != null) {
            try {
                cacheFile.parentFile?.mkdirs()
                response.body.byteStream().use { input -> cacheFile.outputStream().use { input.copyTo(it) } }
                return fileImage(cacheFile)
            } catch (e: Exception) {
                cacheFile.delete()
                throw e
            }
        }
        return responseImage(response)
    }

    /** Icon of a source as PNG: the extension's icon, or the bundled parser/built-in icon. */
    suspend fun openSourceIcon(sourceId: Long): LinkImage? = withIOContext {
        val drawable = extensionManager.getAppIconForSource(sourceId) ?: return@withIOContext null
        val bitmap = drawable.toBitmap(ICON_SIZE_PX, ICON_SIZE_PX)
        val bytes = ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        }
        LinkImage(contentType = "image/png", contentLength = bytes.size.toLong(), stream = ByteArrayInputStream(bytes))
    }

    private fun fileImage(file: File): LinkImage = sniffed(file.inputStream(), file.length())

    private fun responseImage(response: Response): LinkImage {
        val body = response.body
        val declared = body.contentType()?.toString()?.takeIf { it.startsWith("image/") }
        val length = body.contentLength().takeIf { it >= 0 }
        return if (declared != null) {
            LinkImage(contentType = declared, contentLength = length, stream = body.byteStream())
        } else {
            sniffed(body.byteStream(), length)
        }
    }

    /** Content type from the first bytes (the stream is buffered, so nothing is consumed). */
    private fun sniffed(stream: InputStream, length: Long?): LinkImage {
        val buffered = stream as? BufferedInputStream ?: BufferedInputStream(stream)
        val type = try {
            ImageUtil.findImageType(buffered)?.mime
        } catch (_: Exception) {
            null
        }
        return LinkImage(contentType = type ?: "application/octet-stream", contentLength = length, stream = buffered)
    }

    /** Closes the archive mapping together with the entry stream. */
    private class ClosingInputStream(
        stream: InputStream,
        private val owner: ArchiveReader,
    ) : FilterInputStream(stream) {
        override fun close() {
            try {
                super.close()
            } finally {
                owner.close()
            }
        }
    }

    private companion object {
        const val RECENT_CHAPTERS = 6
        const val ICON_SIZE_PX = 96
    }
}
// MIKO <--
