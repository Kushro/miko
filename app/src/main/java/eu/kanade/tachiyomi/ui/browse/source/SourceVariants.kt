package eu.kanade.tachiyomi.ui.browse.source

import eu.kanade.domain.source.model.SourceKind
import tachiyomi.domain.source.model.Source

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
 * in [sorted], shows the variant [pickSourceVariant] picks and lists the rest, sorted by language.
 * Sources with a single variant come out unchanged, and so do same-name sources that share a
 * language (two different sites called alike): a language selector could not tell them apart.
 */
fun mergeSourceVariants(
    sorted: List<Pair<Source, SourceKind>>,
    preferredLangs: List<String>,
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
            val shown = pickSourceVariant(all, preferredLangs)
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
// MIKO <--
