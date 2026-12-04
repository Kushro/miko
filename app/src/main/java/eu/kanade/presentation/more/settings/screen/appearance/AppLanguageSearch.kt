package eu.kanade.presentation.more.settings.screen.appearance

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.more.settings.screen.tree.SettingsSearchMatcher
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource

// MIKO --> C3-42: the app language list can be searched (50+ rows) and carries no flags.

/**
 * True when [query] starts a word of one of [names] (the language in its own name, in the app's
 * language, or its tag), ignoring accents and capitals, so "espa" finds "Español" and
 * "catala" finds "Català". An empty query matches everything.
 */
fun languageMatches(query: String, names: List<String?>): Boolean {
    val normalized = SettingsSearchMatcher.normalize(query)
    if (normalized.isEmpty()) return true
    return names.any { name ->
        name != null && SettingsSearchMatcher.startsWord(SettingsSearchMatcher.normalize(name), normalized)
    }
}

@Composable
internal fun AppLanguageSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(text = stringResource(MKMR.strings.app_language_search_hint)) },
        leadingIcon = { Icon(imageVector = Icons.Outlined.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}
// MIKO <--
