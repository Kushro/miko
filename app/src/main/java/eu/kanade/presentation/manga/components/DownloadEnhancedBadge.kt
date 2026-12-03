package eu.kanade.presentation.manga.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.util.waifu2x.progress.DownloadEnhancementLedger
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource

// MIKO --> R2.5: a chapter enhanced while downloading is recognisable in the list (design 2.4.6).

/** Whether every page of [chapterId] was enhanced while it downloaded. */
@Composable
fun rememberEnhancedAtDownload(chapterId: Long): Boolean {
    val enhanced by remember { DownloadEnhancementLedger.fullyEnhanced }.collectAsState()
    return chapterId in enhanced
}

/** The "Enhanced" mark next to the downloaded indicator. Never color alone: it has its own glyph and name. */
@Composable
fun DownloadEnhancedBadge(modifier: Modifier = Modifier) {
    Icon(
        imageVector = Icons.Outlined.AutoAwesome,
        contentDescription = stringResource(MKMR.strings.chapter_enhanced_at_download),
        tint = MaterialTheme.colorScheme.primary,
        modifier = modifier.size(16.dp),
    )
}
// MIKO <--
