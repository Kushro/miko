package eu.kanade.tachiyomi.ui.browse.source

import eu.kanade.domain.source.model.SourceKind
import tachiyomi.domain.source.model.Source
import java.util.Locale

// MIKO --> F-25 (proposal §3.2 (1), C1-32): four "Asura" and five "MangaDex" rows, one per
// language. Variants of the same site — same name and same kind — now share one row that opens the
// language the user most likely wants, with a language selector for the others. Pure; used by
// `groupAndSortSources` inside each group, so the pinned / last used / preset buckets and the
// language groupings (where every variant sits in its own group) behave as before.

/** One row of the Sources list: [source] opens by default, [variants] are its other languages. */
data class MergedSourceRow(
    val source: Source,
    val kind: SourceKind,
    val variants: List<Source>,
)

/** Two sources are variants of one site when they share kind and name (case and spaces ignored). */
fun sourceVariantKey(source: Source, kind: SourceKind): String =
    "${kind.name}:${source.name.trim().lowercase()}"

/**
 * The variant a merged row opens. Languages earlier in [preferredLangs] win; an exact code beats
 * a regional one with the same base ("es" before "es-419" when "es" is asked for). Without a match
 * the first language alphabetically wins, so the choice is stable.
 */
fun pickSourceVariant(variants: List<Source>, preferredLangs: List<String>): Source {
    require(variants.isNotEmpty())
    return variants.minWith(
        compareBy<Source> { languageRank(it.lang, preferredLangs) }
            .thenBy { it.lang }
            .thenBy { it.id },
    )
}

private fun languageRank(lang: String, preferredLangs: List<String>): Int {
    val code = lang.lowercase()
    preferredLangs.forEachIndexed { index, wanted ->
        val want = wanted.lowercase()
        if (code == want) return index * 2
        if (code.substringBefore('-') == want.substringBefore('-')) return index * 2 + 1
    }
    return Int.MAX_VALUE
}

/**
 * Merges the variants of one group, already sorted: each site keeps the place of its first variant
 * in [sorted], shows the variant the user [chosen] for it, else the one [pickSourceVariant] picks,
 * and lists the rest, sorted by language.
 * Sources with a single variant come out unchanged, and so do same-name sources that share a
 * language (two different sites called alike): a language selector could not tell them apart.
 */
fun mergeSourceVariants(
    sorted: List<Pair<Source, SourceKind>>,
    preferredLangs: List<String>,
    // F-25 (batch E): the language the user chose for a site ([sourceVariantKey] to source id)
    chosen: Map<String, Long> = emptyMap(),
): List<MergedSourceRow> {
    val bySite = sorted
        .groupBy({ (source, kind) -> sourceVariantKey(source, kind) }, { it.first })
        .mapValues { (_, sources) -> sources.distinctBy { it.id } }
        .filterValues { sources -> sources.size > 1 && sources.distinctBy { it.lang }.size == sources.size }
    val emitted = mutableSetOf<String>()
    return buildList {
        sorted.forEach { (source, kind) ->
            val key = sourceVariantKey(source, kind)
            val all = bySite[key]
            if (all == null) {
                add(MergedSourceRow(source, kind, emptyList()))
                return@forEach
            }
            if (!emitted.add(key)) return@forEach
            val shown = all.firstOrNull { it.id == chosen[key] } ?: pickSourceVariant(all, preferredLangs)
            add(
                MergedSourceRow(
                    source = shown,
                    kind = kind,
                    variants = all.filter { it.id != shown.id }.sortedBy { it.lang },
                ),
            )
        }
    }
}

// F-25 (batch E) ---------------------------------------------------------------------------------

/** The languages a merged row opens first: the device's, then the multilingual "all", then English. */
fun preferredVariantLanguages(): List<String> = listOf(Locale.getDefault().language, "all", "en")

private const val CHOICE_SEPARATOR = '='

/** `source_variant_choices` entries ("key=sourceId") as a map; unreadable entries are skipped. */
fun parseVariantChoices(entries: Set<String>): Map<String, Long> = entries.mapNotNull { entry ->
    val at = entry.lastIndexOf(CHOICE_SEPARATOR)
    if (at <= 0) return@mapNotNull null
    entry.substring(at + 1).toLongOrNull()?.let { entry.substring(0, at) to it }
}.toMap()

/** [entries] with the choice for [key] replaced by [sourceId]. */
fun withVariantChoice(entries: Set<String>, key: String, sourceId: Long): Set<String> =
    entries.filterNot { it.substringBeforeLast(CHOICE_SEPARATOR, missingDelimiterValue = "") == key }
        .toSet() + "$key$CHOICE_SEPARATOR$sourceId"

/**
 * Global search: one source per site, the variant a merged row would open, so a search asks a
 * site once in the language the user reads it in. Order follows [sources].
 */
fun collapseToShownVariants(
    sources: List<Pair<Source, SourceKind>>,
    preferredLangs: List<String>,
    chosen: Map<String, Long>,
): List<Source> = mergeSourceVariants(sources, preferredLangs, chosen).map { it.source }

/**
 * Pick lists (the migration sources): a variant the user already selected never disappears into a
 * merged row. A site with selected variants shows each of them, the first carrying the unselected
 * languages; a site with none keeps its merged row.
 */
fun keepSelectedVariants(rows: List<MergedSourceRow>, isSelected: (Long) -> Boolean): List<MergedSourceRow> =
    rows.flatMap { row ->
        val all = listOf(row.source) + row.variants
        val selected = all.filter { isSelected(it.id) }
        if (selected.isEmpty() || (selected.size == 1 && selected.first().id == row.source.id)) {
            listOf(row)
        } else {
            val rest = all.filterNot { isSelected(it.id) }.sortedBy { it.lang }
            selected.mapIndexed { index, source ->
                MergedSourceRow(source, row.kind, if (index == 0) rest else emptyList())
            }
        }
    }

/**
 * [collapseToShownVariants] for any list (runtime sources in global search): keeps, in order, the
 * items whose source a merged row would open. [toVariant] gives each item's identity and kind.
 */
fun <T> collapseVariantsBy(
    items: List<T>,
    toVariant: (T) -> Pair<Source, SourceKind>,
    preferredLangs: List<String>,
    chosen: Map<String, Long>,
): List<T> {
    val pairs = items.map { it to toVariant(it) }
    val shown = collapseToShownVariants(pairs.map { it.second }, preferredLangs, chosen)
        .mapTo(HashSet()) { it.id }
    return pairs.filter { (_, variant) -> variant.first.id in shown }.map { it.first }
}
// MIKO <--
