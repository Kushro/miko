package eu.kanade.tachiyomi.extension

// MIKO -->
/**
 * Sources of a freshly installed multilingual extension to switch off, so the extension starts
 * with only the languages the user reads (by default "all", English and the device language)
 * instead of every language it ships (MangaDex has dozens).
 *
 * @param sourceLanguages one `(sourceId, lang)` pair per source of the extension.
 * @param enabledLanguages the user's `source_languages` preference.
 * @return the ids, as stored in `hidden_catalogues`, to add to the disabled set. Empty for a
 * single-language extension: hiding its only language would make the install look broken.
 */
fun sourcesToDisableOnInstall(
    sourceLanguages: List<Pair<Long, String>>,
    enabledLanguages: Set<String>,
): Set<String> {
    if (sourceLanguages.distinctBy { it.second }.size < 2) return emptySet()
    return sourceLanguages
        .filter { (_, lang) -> lang !in enabledLanguages }
        .mapTo(mutableSetOf()) { (id, _) -> id.toString() }
}
// MIKO <--
