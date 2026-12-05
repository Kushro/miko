package eu.kanade.presentation.browse.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.SelectableCard
import tachiyomi.presentation.core.components.useSelectableCards
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.icons.FlagEmoji

// MIKO -->
/**
 * F-25 (batch E, proposal §3.2 (1)): the language a merged site opens. Shown the first time the
 * site is opened ([opensCatalogue], confirm says "Open") and from its long-press menu (confirm says
 * "Save"). One radio row per language, 48 dp, one TalkBack stop each.
 */
@Composable
fun SourceVariantLanguageDialog(
    siteName: String,
    variants: List<Source>,
    current: Source,
    opensCatalogue: Boolean,
    onConfirm: (Source) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    var selectedId by remember(current.id) { mutableLongStateOf(current.id) }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(MKMR.strings.source_variant_language_title, siteName)) },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .selectableGroup(),
            ) {
                Text(
                    text = stringResource(MKMR.strings.source_variant_language_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val cards = useSelectableCards()
                variants.forEach { variant ->
                    val selected = variant.id == selectedId
                    // Selectable cards; Classic keeps the radio row below.
                    if (cards) {
                        SelectableCard(
                            title = FlagEmoji.getEmojiLangFlag(variant.lang) + " " +
                                LocaleHelper.getSourceDisplayName(variant.lang, context),
                            selected = selected,
                            onClick = { selectedId = variant.id },
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        return@forEach
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = { selectedId = variant.id },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Text(
                            text = FlagEmoji.getEmojiLangFlag(variant.lang) + " " +
                                LocaleHelper.getSourceDisplayName(variant.lang, context),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { variants.firstOrNull { it.id == selectedId }?.let(onConfirm) },
            ) {
                Text(
                    stringResource(
                        if (opensCatalogue) MKMR.strings.source_variant_language_open else MR.strings.action_save,
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(MR.strings.action_cancel))
            }
        },
    )
}
// MIKO <--
