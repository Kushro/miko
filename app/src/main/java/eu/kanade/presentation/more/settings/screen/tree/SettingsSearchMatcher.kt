package eu.kanade.presentation.more.settings.screen.tree

import java.text.Normalizer
import java.util.Locale

/**
 * MIKO — R3.4, how the settings search matches (proposal §3.11 "Búsqueda de ajustes", C3-21).
 *
 * - Accents and case are ignored: "categorias" finds "categorías".
 * - The query must start a word: "tema" finds "Tema" but not "Sistema".
 * - A screen beats a group, a group beats a row, and a title beats a summary, so "descargas" puts
 *   the Downloads screen first.
 *
 * Pure: the screens layer builds the [Entry] list; ranking and de-duplication are unit-tested.
 */
object SettingsSearchMatcher {

    enum class Kind { SCREEN, GROUP, ROW }

    data class Entry<R>(
        val route: R,
        val title: String,
        val summary: String?,
        val breadcrumbs: String,
        val kind: Kind,
        /** Title of the row to blink on arrival; null for a screen or a section. */
        val highlightKey: String?,
        /** Other names the entry answers to as if they began its title ("tema" for the theme). */
        val keywords: String? = null,
    )

    private val combiningMarks = Regex("\\p{Mn}+")
    private val separators = Regex("\\s+")

    /** Lower case, no accents, single spaces. */
    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(combiningMarks, "")
            .lowercase(Locale.ROOT)
            .replace(separators, " ")
            .trim()

    /** True when [query] (normalized) starts at the beginning of a word of [text] (normalized). */
    fun startsWord(text: String, query: String): Boolean {
        if (query.isEmpty()) return false
        var from = text.indexOf(query)
        while (from >= 0) {
            if (from == 0 || !text[from - 1].isLetterOrDigit()) return true
            from = text.indexOf(query, from + 1)
        }
        return false
    }

    /**
     * Rank of [entry] for [query] (normalized), lower is better; null when it does not match.
     * 0 exact title, 1 title (or a keyword) starts with it, 2 a word of the title does, 3 a word of
     * the summary.
     */
    fun rank(entry: Entry<*>, query: String): Int? {
        val title = normalize(entry.title)
        return when {
            title == query -> 0
            title.startsWith(query) -> 1
            entry.keywords?.let { startsWord(normalize(it), query) } == true -> 1
            startsWord(title, query) -> 2
            entry.summary?.let { startsWord(normalize(it), query) } == true -> 3
            else -> null
        }
    }

    /**
     * Matching entries, best first; ties keep the index order. Entries with the same title and
     * breadcrumbs (a cover row and the subpage it opens) appear once, the better-ranked one.
     */
    fun <R> search(entries: List<Entry<R>>, rawQuery: String, limit: Int = DEFAULT_LIMIT): List<Entry<R>> {
        val query = normalize(rawQuery)
        if (query.isEmpty()) return emptyList()
        return entries
            .asSequence()
            .mapIndexedNotNull { index, entry -> rank(entry, query)?.let { Ranked(entry, it, index) } }
            .sortedWith(compareBy<Ranked<R>>({ it.rank }, { it.entry.kind.ordinal }, { it.index }))
            .distinctBy { normalize(it.entry.title) to normalize(it.entry.breadcrumbs) }
            .take(limit)
            .map { it.entry }
            .toList()
    }

    /** "Reader > Paged > Zoom" left to right, "Zoom < Paged < Reader" right to left. */
    fun breadcrumbs(path: List<String>, isLtr: Boolean): String =
        if (isLtr) path.joinToString(" > ") else path.reversed().joinToString(" < ")

    private data class Ranked<R>(val entry: Entry<R>, val rank: Int, val index: Int)

    const val DEFAULT_LIMIT = 20
}
