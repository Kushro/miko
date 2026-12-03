package eu.kanade.tachiyomi.data.coil

import coil3.Extras
import coil3.ImageLoader
import coil3.decode.BitmapFactoryDecoder
import coil3.decode.DecodeUtils
import coil3.decode.Decoder
import coil3.fetch.SourceFetchResult
import coil3.getExtra
import coil3.gif.isAnimatedWebP
import coil3.gif.isGif
import coil3.request.ImageRequest
import coil3.request.Options

// MIKO -->
/**
 * Decodes only the first frame of an animated GIF/WebP: an animated cover redraws the whole window
 * for as long as any part of it is on screen. The memory cache key is separate so that a request
 * that wants the animation never receives the still bitmap.
 */
fun ImageRequest.Builder.staticCover() = apply {
    extras[staticCoverKey] = true
    memoryCacheKeyExtra("static_cover", "true")
}

private val staticCoverKey = Extras.Key(default = false)

/**
 * Serves [staticCover] requests ahead of coil-gif's animated decoders. Every other format is left to
 * the rest of the registry.
 */
class StaticCoverDecoderFactory : Decoder.Factory {

    private val firstFrameFactory = BitmapFactoryDecoder.Factory()

    override fun create(result: SourceFetchResult, options: Options, imageLoader: ImageLoader): Decoder? {
        if (!options.getExtra(staticCoverKey)) return null
        val source = result.source.source()
        if (!DecodeUtils.isGif(source) && !DecodeUtils.isAnimatedWebP(source)) return null
        return firstFrameFactory.create(result, options, imageLoader)
    }
}
// MIKO <--
