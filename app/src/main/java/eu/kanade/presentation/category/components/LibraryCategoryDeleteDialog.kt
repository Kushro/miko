package eu.kanade.presentation.category.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import eu.kanade.presentation.category.CategoryDeleteImpact
import eu.kanade.presentation.category.categoryDeleteImpact
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * MIKO — R4.6 (C1-23, CAT-07): deleting a library category says what happens to its titles
 * ("The 21 titles in «Reading» will move to Default.") instead of only asking for a confirmation.
 * Until the count is known the dialog shows the old question, so it never waits on the database.
 */
@Composable
fun LibraryCategoryDeleteDialog(
    categoryId: Long,
    categoryName: String,
    onDismissRequest: () -> Unit,
    onDelete: () -> Unit,
) {
    val impact by produceState<CategoryDeleteImpact?>(initialValue = null, categoryId) {
        value = withIOContext {
            val library = Injekt.get<GetLibraryManga>().await()
            categoryDeleteImpact(library.map { it.id to it.categories }, categoryId)
        }
    }
    val defaultName = stringResource(MKMR.strings.category_default_name)
    val text = when (val known = impact) {
        null -> stringResource(MR.strings.delete_category_confirmation, categoryName)
        else -> categoryDeleteMessage(known, categoryName, defaultName)
    }
    CategoryDeleteDialog(
        onDismissRequest = onDismissRequest,
        onDelete = onDelete,
        category = categoryName,
        text = text,
    )
}

@Composable
private fun categoryDeleteMessage(impact: CategoryDeleteImpact, name: String, defaultName: String): String = when {
    impact.titles == 0 -> stringResource(MKMR.strings.category_delete_no_titles, name)
    impact.toDefault == impact.titles -> pluralStringResource(
        MKMR.plurals.category_delete_all_to_default,
        impact.titles,
        impact.titles,
        name,
        defaultName,
    )
    impact.toDefault == 0 -> pluralStringResource(
        MKMR.plurals.category_delete_titles_stay,
        impact.titles,
        impact.titles,
        name,
    )
    else -> pluralStringResource(MKMR.plurals.category_delete_titles_stay, impact.titles, impact.titles, name) +
        " " +
        pluralStringResource(MKMR.plurals.category_delete_some_to_default, impact.toDefault, impact.toDefault, defaultName)
}
