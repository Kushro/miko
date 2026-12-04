package eu.kanade.presentation.manga.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.DropdownMenu
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.i18n.stringResource

// MIKO --> R4.3 (C1-29, MNG-19): the title's "⋮" menu had up to 14 entries in one flat list, two
// of them in English. It now shows at most nine: "Manage", then "Share and source", then one
// "More options" entry that opens the less used ones, then "Clear title data" alone at the end in
// the error colour. MangaToolbar still builds its list exactly as upstream does; this regroups it.

/** Every entry MangaToolbar can put in the overflow menu, in the order each group lists them. */
enum class MangaOverflowKey {
    CATEGORIES,
    MIGRATE,
    EDIT_INFO,
    NOTES,
    SHARE,
    SOURCE_SETTINGS,
    REFRESH,
    MERGE,
    MERGED_SETTINGS,
    RELATED,
    RECOMMEND,
    OPEN_FOLDER,
    CLEAR,
    PALETTE,

    /** An entry this file doesn't know yet (added upstream later): it goes to "More options". */
    OTHER,
}

enum class MangaOverflowGroup { MANAGE, SHARE_AND_SOURCE, MORE, DANGER, DEVELOPER }

fun MangaOverflowKey.group(): MangaOverflowGroup = when (this) {
    MangaOverflowKey.CATEGORIES,
    MangaOverflowKey.MIGRATE,
    MangaOverflowKey.EDIT_INFO,
    MangaOverflowKey.NOTES,
    -> MangaOverflowGroup.MANAGE
    MangaOverflowKey.SHARE,
    MangaOverflowKey.SOURCE_SETTINGS,
    -> MangaOverflowGroup.SHARE_AND_SOURCE
    MangaOverflowKey.CLEAR -> MangaOverflowGroup.DANGER
    MangaOverflowKey.PALETTE -> MangaOverflowGroup.DEVELOPER
    MangaOverflowKey.REFRESH,
    MangaOverflowKey.MERGE,
    MangaOverflowKey.MERGED_SETTINGS,
    MangaOverflowKey.RELATED,
    MangaOverflowKey.RECOMMEND,
    MangaOverflowKey.OPEN_FOLDER,
    MangaOverflowKey.OTHER,
    -> MangaOverflowGroup.MORE
}

/**
 * The menu as drawn: [sections] are shown in order with a divider between them; [more] is what
 * the "More options" entry opens (empty means that entry is not shown). Values are indices into
 * the list given to [layoutMangaOverflow].
 */
data class MangaOverflowLayout(
    val sections: List<List<Int>>,
    val more: List<Int>,
    val moreSectionIndex: Int,
)

/**
 * Pure: groups [keys] (one per entry, in the order MangaToolbar added them). Inside a group the
 * entries follow [MangaOverflowKey]'s order, except "More options", which keeps the toolbar's order.
 * [MangaOverflowLayout.moreSectionIndex] is where the "More options" entry goes among [sections].
 */
fun layoutMangaOverflow(keys: List<MangaOverflowKey>): MangaOverflowLayout {
    fun indicesOf(group: MangaOverflowGroup) = keys.indices
        .filter { keys[it].group() == group }
        .sortedBy { keys[it].ordinal }
    val manage = indicesOf(MangaOverflowGroup.MANAGE)
    val share = indicesOf(MangaOverflowGroup.SHARE_AND_SOURCE)
    val more = keys.indices.filter { keys[it].group() == MangaOverflowGroup.MORE }
    val danger = indicesOf(MangaOverflowGroup.DANGER)
    val developer = indicesOf(MangaOverflowGroup.DEVELOPER)
    val before = listOf(manage, share).filter { it.isNotEmpty() }
    val after = listOf(danger, developer).filter { it.isNotEmpty() }
    return MangaOverflowLayout(
        sections = before + after,
        more = more,
        moreSectionIndex = before.size,
    )
}

/**
 * Replaces the overflow entries of [actions] with one grouped menu. The entries are recognised by
 * the same titles MangaToolbar gives them; one this file doesn't recognise goes to "More options"
 * rather than disappearing.
 */
@Composable
fun groupMangaOverflow(actions: ImmutableList<AppBar.AppBarAction>): ImmutableList<AppBar.AppBarAction> {
    val overflow = actions.filterIsInstance<AppBar.OverflowAction>()
    if (overflow.isEmpty()) return actions
    val keysByTitle = mapOf(
        stringResource(MR.strings.action_webview_refresh) to MangaOverflowKey.REFRESH,
        stringResource(MR.strings.action_edit_categories) to MangaOverflowKey.CATEGORIES,
        stringResource(MR.strings.action_migrate) to MangaOverflowKey.MIGRATE,
        stringResource(MR.strings.action_share) to MangaOverflowKey.SHARE,
        stringResource(MR.strings.action_notes) to MangaOverflowKey.NOTES,
        stringResource(SYMR.strings.merge) to MangaOverflowKey.MERGE,
        stringResource(SYMR.strings.action_edit_info) to MangaOverflowKey.EDIT_INFO,
        stringResource(KMR.strings.pref_source_related_mangas) to MangaOverflowKey.RELATED,
        stringResource(SYMR.strings.az_recommends) to MangaOverflowKey.RECOMMEND,
        stringResource(SYMR.strings.merge_settings) to MangaOverflowKey.MERGED_SETTINGS,
        stringResource(KMR.strings.action_open_folder) to MangaOverflowKey.OPEN_FOLDER,
        stringResource(KMR.strings.action_clear_manga) to MangaOverflowKey.CLEAR,
        stringResource(MR.strings.source_settings) to MangaOverflowKey.SOURCE_SETTINGS,
        MANGA_OVERFLOW_PALETTE_TITLE to MangaOverflowKey.PALETTE,
    )
    val keys = overflow.map { keysByTitle[it.title] ?: MangaOverflowKey.OTHER }
    // The two entries that showed in English get Miko's words.
    val titles = overflow.mapIndexed { index, action ->
        when (keys[index]) {
            MangaOverflowKey.CLEAR -> stringResource(MKMR.strings.manga_overflow_clear_data)
            MangaOverflowKey.PALETTE -> stringResource(MKMR.strings.manga_overflow_palette)
            else -> action.title
        }
    }
    val layout = layoutMangaOverflow(keys)
    val menuLabel = stringResource(MR.strings.action_menu_overflow_description)
    return (
        actions.filterNot { it is AppBar.OverflowAction } +
            AppBar.ActionCompose(
                title = menuLabel,
                content = { MangaOverflowMenu(overflow, keys, titles, layout, menuLabel) },
            )
        ).toImmutableList()
}

/** The title MangaToolbar gives its debug-only palette entry (a literal upstream, not a string). */
const val MANGA_OVERFLOW_PALETTE_TITLE = "Colors Palette"

@Composable
private fun MangaOverflowMenu(
    entries: List<AppBar.OverflowAction>,
    keys: List<MangaOverflowKey>,
    titles: List<String>,
    layout: MangaOverflowLayout,
    menuLabel: String,
) {
    var expanded by remember { mutableStateOf(false) }
    var showingMore by remember { mutableStateOf(false) }
    val close = {
        expanded = false
        showingMore = false
    }
    Box {
        IconButton(onClick = { expanded = !expanded }) {
            Icon(imageVector = Icons.Outlined.MoreVert, contentDescription = menuLabel)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = close) {
            val entry: @Composable (Int) -> Unit = { index ->
                OverflowEntry(
                    title = titles[index],
                    danger = keys[index] == MangaOverflowKey.CLEAR,
                    onClick = {
                        close()
                        entries[index].onClick()
                    },
                )
            }
            if (showingMore) {
                DropdownMenuItem(
                    text = { MenuText(stringResource(MKMR.strings.manga_overflow_more)) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null) },
                    onClick = { showingMore = false },
                )
                HorizontalDivider()
                layout.more.forEach { entry(it) }
            } else {
                var drawn = 0
                layout.sections.forEachIndexed { sectionIndex, section ->
                    if (sectionIndex == layout.moreSectionIndex && layout.more.isNotEmpty()) {
                        if (drawn > 0) HorizontalDivider()
                        MoreEntry(onClick = { showingMore = true })
                        drawn++
                    }
                    if (drawn > 0) HorizontalDivider()
                    section.forEach { entry(it) }
                    drawn++
                }
                if (layout.moreSectionIndex >= layout.sections.size && layout.more.isNotEmpty()) {
                    if (drawn > 0) HorizontalDivider()
                    MoreEntry(onClick = { showingMore = true })
                }
            }
        }
    }
}

@Composable
private fun OverflowEntry(title: String, danger: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { MenuText(title) },
        onClick = onClick,
        colors = if (danger) {
            MenuDefaults.itemColors(textColor = MaterialTheme.colorScheme.error)
        } else {
            MenuDefaults.itemColors()
        },
    )
}

@Composable
private fun MenuText(text: String) {
    Text(text = text, fontWeight = FontWeight.Normal)
}

@Composable
private fun MoreEntry(onClick: () -> Unit) {
    DropdownMenuItem(
        text = { MenuText(stringResource(MKMR.strings.manga_overflow_more)) },
        trailingIcon = { Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null) },
        onClick = onClick,
    )
}
// MIKO <--
