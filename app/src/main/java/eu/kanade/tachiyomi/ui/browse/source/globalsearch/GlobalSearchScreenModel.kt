package eu.kanade.tachiyomi.ui.browse.source.globalsearch

import eu.kanade.domain.source.model.kind
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.ui.browse.source.collapseVariantsBy
import eu.kanade.tachiyomi.ui.browse.source.parseVariantChoices
import eu.kanade.tachiyomi.ui.browse.source.preferredVariantLanguages
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import tachiyomi.domain.source.model.Source as DomainSource

class GlobalSearchScreenModel(
    initialQuery: String = "",
    initialExtensionFilter: String? = null,
) : SearchScreenModel(State(searchQuery = initialQuery)) {

    init {
        extensionFilter = initialExtensionFilter
        if (initialQuery.isNotBlank() || !initialExtensionFilter.isNullOrBlank()) {
            if (extensionFilter != null) {
                // we're going to use custom extension filter instead
                // MIKO --> R1.8: for this screen only; saving it would replace the user's own filter
                useSourceFilterForSession(SourceFilter.All)
                // MIKO <--
            }
            search()
        }

        // KMK -->
        shouldPinnedSourcesHidden()
        // KMK <--
    }

    override fun getEnabledSources(): List<Source> {
        // MIKO -->
        val filter = state.value.sourceFilter
        val filtered = super.getEnabledSources().filter { source ->
            when (filter) {
                SourceFilter.PinnedOnly -> "${source.id}" in pinnedSources
                SourceFilter.All -> true
                // Already applied by the base implementation, which swaps the active preset for it.
                is SourceFilter.Preset -> true
            }
        }
        // F-25 (batch E): a site whose languages share one row in Sources is asked once, in the
        // language that row opens. A search inside one extension still asks all its languages.
        if (!extensionFilter.isNullOrEmpty()) return filtered
        return collapseVariantsBy(
            items = filtered,
            toVariant = { source ->
                DomainSource(source.id, source.lang, source.name, supportsLatest = false, isStub = false) to source.kind
            },
            preferredLangs = preferredVariantLanguages(),
            chosen = parseVariantChoices(Injekt.get<SourcePreferences>().sourceVariantChoices().get()),
        )
        // MIKO <--
    }
}
