package eu.kanade.presentation.category

import android.content.Context
import androidx.compose.runtime.Composable
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource

val Category.visualName: String
    @Composable
    get() = when {
        // MIKO --> R4.6: "Default" in every language (Spanish showed "Original", C1-24)
        isSystemCategory -> stringResource(MKMR.strings.category_default_name)
        // MIKO <--
        else -> name
    }

fun Category.visualName(context: Context): String =
    when {
        // MIKO --> R4.6
        isSystemCategory -> context.stringResource(MKMR.strings.category_default_name)
        // MIKO <--
        else -> name
    }
