package eu.kanade.presentation.more.settings.screen.tree

import java.net.URI

// MIKO --> R3.3 leftovers: pure helpers behind the rows the tree draws differently.

/**
 * C3-36: true when [url] can reach a WebDAV server, i.e. an `http`/`https` address with a host.
 * "Sync now" stays disabled until it is, instead of inviting a failure that is certain.
 */
fun isUsableWebDavUrl(url: String): Boolean {
    val trimmed = url.trim()
    if (trimmed.isEmpty() || trimmed.any(Char::isWhitespace)) return false
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase() ?: return false
    return (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
}

/**
 * C3-36: true when "Sync now" must be drawn disabled with its reason: WebDAV is the sync service
 * and [url] is not usable. The row is never hidden; any other service leaves it as it is.
 */
fun isSyncNowBlocked(isWebDav: Boolean, url: String): Boolean = isWebDav && !isUsableWebDavUrl(url)

/**
 * C3-41: splits a choice label written as "Name — details" into its name and its supporting
 * text, so a dialog can draw them as a title and a second line. A label without the separator
 * is all name.
 */
fun splitChoiceLabel(label: String): Pair<String, String?> {
    val index = label.indexOf(CHOICE_LABEL_SEPARATOR)
    if (index <= 0) return label to null
    val name = label.substring(0, index).trim()
    val details = label.substring(index + CHOICE_LABEL_SEPARATOR.length).trim()
    return if (details.isEmpty()) name to null else name to details
}

private const val CHOICE_LABEL_SEPARATOR = " — "
// MIKO <--
