package eu.kanade.presentation.browse.components

import android.content.Context
import eu.kanade.domain.selection.fullNameList
import eu.kanade.domain.selection.shortNameList
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.miko.MKMR

/*
 * MIKO — annex Request 1: category names as one phrase. The rules are the pure `fullNameList` /
 * `shortNameList`; this only supplies the localised connectors.
 */

/** "Xianxia, Chinese and Murim": what TalkBack reads, never abbreviated. */
fun Context.categoryNamesFull(names: List<String>): String =
    fullNameList(names, separator = LIST_SEPARATOR) { first, last ->
        stringResource(MKMR.strings.add_button_list_pair, first, last)
    }

/** "Xianxia and Chinese", "Xianxia, Chinese and 1 more": the snackbar and the first-use button. */
fun Context.categoryNamesShort(names: List<String>): String =
    shortNameList(
        names,
        pair = { first, second -> stringResource(MKMR.strings.add_button_list_pair, first, second) },
        more = { first, second, rest ->
            pluralStringResource(MKMR.plurals.add_button_list_more, rest, first, second, rest)
        },
    )

/** Both languages Miko ships separate list items with a comma; the last pair uses a resource. */
private const val LIST_SEPARATOR = ", "
