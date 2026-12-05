// MIKO --> Link: the built web app, from the APK assets folder `link/`.
package eu.kanade.tachiyomi.link.backend

import android.content.res.AssetManager
import tachiyomi.link.LinkAssetSource
import java.io.FileNotFoundException
import java.io.InputStream

/**
 * Opens `link/<path>` from the APK assets. Paths that try to leave the folder (`..`, absolute,
 * backslashes, empty segments) are refused, so the server cannot be tricked into serving other
 * assets.
 */
class AndroidLinkAssetSource(
    private val assets: AssetManager,
) : LinkAssetSource {

    override fun open(path: String): InputStream? {
        val clean = sanitizeAssetPath(path) ?: return null
        return try {
            assets.open("$ROOT/$clean")
        } catch (_: FileNotFoundException) {
            null
        } catch (_: java.io.IOException) {
            null
        }
    }

    companion object {
        const val ROOT = "link"

        /** The path relative to [ROOT], or null when it is unsafe or empty. */
        fun sanitizeAssetPath(path: String): String? {
            val trimmed = path.trimStart('/')
            if (trimmed.isEmpty() || '\\' in trimmed || '\u0000' in trimmed) return null
            val segments = trimmed.split('/')
            if (segments.any { it.isEmpty() || it == "." || it == ".." }) return null
            return trimmed
        }
    }
}
// MIKO <--
