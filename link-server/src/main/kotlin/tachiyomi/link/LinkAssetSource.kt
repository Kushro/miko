// MIKO --> Link: where the built web app comes from (APK assets under `link/`).
package tachiyomi.link

import java.io.InputStream

/** Opens files of the built web app by path relative to `link/` (e.g. `index.html`); null if absent. */
fun interface LinkAssetSource {
    fun open(path: String): InputStream?
}
// MIKO <--
