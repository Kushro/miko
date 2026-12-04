package eu.kanade.presentation.more.settings.screen.tree

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ChromeReaderMode
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.more.settings.screen.SettingsLibraryScreen
import eu.kanade.presentation.more.settings.screen.SettingsSecurityScreen
import eu.kanade.presentation.more.settings.screen.UpscalingHubScreen
import eu.kanade.presentation.more.settings.screen.about.AboutScreen
import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsCoverScreen
import eu.kanade.presentation.more.settings.screen.upscaleSettingsSummary
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource
import cafe.adriel.voyager.core.screen.Screen as VoyagerScreen

/** One row of the Settings root. */
data class SettingsRootEntry(
    val root: SettingsRoot,
    val titleRes: StringResource,
    val formatSubtitle: @Composable () -> String,
    val icon: ImageVector,
    val screen: VoyagerScreen,
)

/**
 * The eleven root rows, in [SettingsTree.ROOTS] order (proposal §3.11). F-26 (mockup 19): rows
 * with a state show it in the summary ([appearanceSummary] and the rest in SettingsRootSummaries).
 */
val settingsRootEntries: List<SettingsRootEntry> = SettingsTree.ROOTS.map { root ->
    when (root) {
        SettingsRoot.APPEARANCE -> SettingsRootEntry(
            root = root,
            titleRes = root.titleRes,
            formatSubtitle = { appearanceSummary() },
            icon = Icons.Outlined.Palette,
            screen = SettingsAppearanceTreeScreen,
        )
        SettingsRoot.LIBRARY -> SettingsRootEntry(
            root = root,
            titleRes = root.titleRes,
            formatSubtitle = { stringResource(MKMR.strings.settings_root_library_summary) },
            icon = Icons.Outlined.CollectionsBookmark,
            screen = SettingsLibraryScreen,
        )
        SettingsRoot.READER -> SettingsRootEntry(
            root = root,
            titleRes = root.titleRes,
            formatSubtitle = { readerSummary() },
            icon = Icons.AutoMirrored.Outlined.ChromeReaderMode,
            screen = ReaderSettingsCoverScreen,
        )
        SettingsRoot.ENHANCEMENT -> SettingsRootEntry(
            root = root,
            titleRes = root.titleRes,
            formatSubtitle = { upscaleSettingsSummary() },
            icon = Icons.Outlined.Image,
            screen = UpscalingHubScreen(),
        )
        SettingsRoot.DOWNLOADS -> SettingsRootEntry(
            root = root,
            titleRes = root.titleRes,
            formatSubtitle = { stringResource(MKMR.strings.settings_root_downloads_summary) },
            icon = Icons.Outlined.Download,
            screen = SettingsDownloadsTreeScreen,
        )
        SettingsRoot.BROWSE -> SettingsRootEntry(
            root = root,
            titleRes = root.titleRes,
            formatSubtitle = { stringResource(MKMR.strings.settings_root_browse_summary) },
            icon = Icons.Outlined.Explore,
            screen = SettingsBrowseTreeScreen,
        )
        SettingsRoot.TRACKING -> SettingsRootEntry(
            root = root,
            titleRes = root.titleRes,
            formatSubtitle = { trackingSummary() },
            icon = Icons.Outlined.Sync,
            screen = SettingsTrackingTreeScreen,
        )
        SettingsRoot.DATA -> SettingsRootEntry(
            root = root,
            titleRes = root.titleRes,
            formatSubtitle = { dataSummary() },
            icon = Icons.Outlined.Backup,
            screen = SettingsDataTreeScreen,
        )
        SettingsRoot.SECURITY -> SettingsRootEntry(
            root = root,
            titleRes = root.titleRes,
            formatSubtitle = { securitySummary() },
            icon = Icons.Outlined.Shield,
            screen = SettingsSecurityScreen,
        )
        SettingsRoot.ADVANCED -> SettingsRootEntry(
            root = root,
            titleRes = root.titleRes,
            formatSubtitle = { stringResource(MKMR.strings.settings_root_advanced_summary) },
            icon = Icons.Outlined.Build,
            screen = SettingsAdvancedTreeScreen,
        )
        SettingsRoot.ABOUT -> SettingsRootEntry(
            root = root,
            titleRes = root.titleRes,
            formatSubtitle = {
                "${stringResource(MR.strings.app_name)} ${AboutScreen.getVersionName(withBuildDate = false)}"
            },
            icon = Icons.Outlined.Info,
            screen = AboutScreen(),
        )
    }
}
