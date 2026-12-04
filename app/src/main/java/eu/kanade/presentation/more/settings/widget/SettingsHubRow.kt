package eu.kanade.presentation.more.settings.widget

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import tachiyomi.presentation.core.components.SettingRow
import tachiyomi.presentation.core.components.SettingRowControl
import tachiyomi.presentation.core.components.SettingRowDefaults

// MIKO --> Batch K (mockups 18, 19): a row of a Settings hub (the root, the Lector cover). Neutral
// icon (onSurfaceVariant), 16 sp title, 14 sp summary (bodyMedium) and about 66 dp per row with a
// one-line summary; the inherited rows keep their 12 sp summary and primary icon.

@Composable
fun SettingsHubRow(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    SettingRow(
        title = title,
        summary = subtitle,
        modifier = modifier,
        control = SettingRowControl.Navigation,
        onClick = onClick,
        style = SettingRowDefaults.style(hasSummary = !subtitle.isNullOrBlank())
            .copy(rowPadding = PaddingValues(horizontal = 16.dp, vertical = HubRowVerticalPadding)),
        leading = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailing = trailing,
    )
}

/** 24 sp title line + 20 sp summary line + 2 × 11 dp ≈ 66 dp. */
private val HubRowVerticalPadding = 11.dp
// MIKO <--
