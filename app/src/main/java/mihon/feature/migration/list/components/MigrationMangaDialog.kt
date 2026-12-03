package mihon.feature.migration.list.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import mihon.domain.migration.models.MigrationFlag
import mihon.feature.common.utils.getLabel
import mihon.feature.migration.list.models.MigrationSummary
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun MigrationMangaDialog(
    onDismissRequest: () -> Unit,
    copy: Boolean,
    totalCount: Int,
    skippedCount: Int,
    // MIKO -->
    summary: MigrationSummary,
    // MIKO <--
    onMigrate: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                text = pluralStringResource(
                    resource = if (copy) {
                        MR.plurals.migrationListScreen_migrateDialog_copyTitle
                    } else {
                        MR.plurals.migrationListScreen_migrateDialog_migrateTitle
                    },
                    count = totalCount,
                    totalCount,
                ),
            )
        },
        text = {
            // MIKO -->
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            ) {
                MigrationSummaryText(summary)
                // MIKO <--
                if (skippedCount > 0) {
                    Text(
                        text = pluralStringResource(
                            resource = MR.plurals.migrationListScreen_migrateDialog_skipText,
                            count = skippedCount,
                            skippedCount,
                        ),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onMigrate) {
                Text(
                    text = stringResource(
                        resource = if (copy) {
                            MR.strings.migrationListScreen_migrateDialog_copyLabel
                        } else {
                            MR.strings.migrationListScreen_migrateDialog_migrateLabel
                        },
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.migrationListScreen_migrateDialog_cancelLabel))
            }
        },
    )
}

// MIKO -->
@Composable
private fun MigrationSummaryText(summary: MigrationSummary) {
    Text(
        text = if (summary.title != null) {
            stringResource(
                MKMR.strings.migration_summary_title_route,
                summary.title,
                summary.fromSources,
                summary.toSources,
            )
        } else {
            stringResource(MKMR.strings.migration_summary_route, summary.fromSources, summary.toSources)
        },
    )

    val copiedLabels = summary.copiedData.map { flag ->
        // "Chapters" alone could be read as the downloaded files, which are never copied
        stringResource(
            if (flag == MigrationFlag.CHAPTER) MKMR.strings.migration_summary_read_chapters else flag.getLabel(),
        )
    }
    Text(
        text = if (copiedLabels.isNotEmpty()) {
            stringResource(MKMR.strings.migration_summary_copied, copiedLabels.joinToString())
        } else {
            stringResource(MKMR.strings.migration_summary_nothing_copied)
        },
    )

    if (summary.deletedDownloads != null) {
        DeletedDownloadsWarning(count = summary.deletedDownloads, sources = summary.fromSources)
    }
}

/** Shown whenever downloads can be deleted, even if [count] is 0: the download index may still be loading. */
@Composable
internal fun DeletedDownloadsWarning(
    count: Int,
    sources: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = if (count > 0) {
            pluralStringResource(MKMR.plurals.migration_summary_deleted_downloads, count, count, sources)
        } else {
            stringResource(MKMR.strings.migration_summary_deleted_downloads_unknown, sources)
        },
        color = MaterialTheme.colorScheme.error,
        modifier = modifier,
    )
}
// MIKO <--
