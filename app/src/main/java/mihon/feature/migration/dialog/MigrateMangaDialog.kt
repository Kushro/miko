package mihon.feature.migration.dialog

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.util.fastForEach
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.screen.Screen
import eu.kanade.domain.manga.model.hasCustomCover
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.data.cache.CoverCache
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.source.getNameForMangaInfo
import eu.kanade.tachiyomi.util.error.humanizeError
import eu.kanade.tachiyomi.util.system.toast
import exh.source.MERGED_SOURCE_ID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import mihon.domain.migration.models.MigrationFlag
import mihon.domain.migration.usecases.MigrateMangaUseCase
import mihon.feature.common.utils.getLabel
import mihon.feature.migration.list.components.DeletedDownloadsWarning
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.model.NoChaptersException
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

@Composable
internal fun Screen.MigrateMangaDialog(
    current: Manga,
    target: Manga,
    onClickTitle: () -> Unit,
    onDismissRequest: () -> Unit,
    onComplete: () -> Unit = onDismissRequest,
) {
    val scope = rememberCoroutineScope()
    // MIKO -->
    val context = LocalContext.current
    // MIKO <--

    val screenModel = rememberScreenModel { MigrateDialogScreenModel() }
    LaunchedEffect(current, target) {
        screenModel.init(current, target)
    }
    val state by screenModel.state.collectAsState()

    if (state.isMigrated) return

    if (state.isMigrating) {
        LoadingScreen(
            modifier = Modifier.background(MaterialTheme.colorScheme.background.copy(alpha = 0.7f)),
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(text = stringResource(MR.strings.migration_dialog_what_to_include))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                // MIKO -->
                if (state.current != null) {
                    Text(
                        text = stringResource(
                            MKMR.strings.migration_summary_title_route,
                            current.title,
                            state.fromSource,
                            state.toSource,
                        ),
                        modifier = Modifier.padding(bottom = MaterialTheme.padding.small),
                    )
                }
                // MIKO <--
                state.applicableFlags.fastForEach { flag ->
                    LabeledCheckbox(
                        label = stringResource(flag.getLabel()),
                        checked = flag in state.selectedFlags,
                        onCheckedChange = { screenModel.toggleSelection(flag) },
                    )
                }
                // MIKO -->
                if (MigrationFlag.REMOVE_DOWNLOAD in state.selectedFlags) {
                    DeletedDownloadsWarning(
                        count = state.downloadCount,
                        sources = state.fromSource,
                        modifier = Modifier.padding(top = MaterialTheme.padding.small),
                    )
                }
                // MIKO <--
            }
        },
        confirmButton = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
            ) {
                TextButton(
                    onClick = {
                        // KMK -->
                        // Allow `migrate` mangas when using `Bulk-favorite`
                        // onDismissRequest()
                        // KMK <--
                        onClickTitle()
                    },
                ) {
                    Text(text = stringResource(MR.strings.action_show_manga))
                }

                Spacer(modifier = Modifier.weight(1f))

                TextButton(
                    onClick = {
                        scope.launchIO {
                            // MIKO --> R0.5: on failure keep the dialog and say why
                            val error = screenModel.migrateManga(replace = false)
                            withUIContext {
                                if (error == null) onComplete() else context.toast(context.migrationErrorMessage(error))
                            }
                            // MIKO <--
                        }
                    },
                    // MIKO -->
                    enabled = state.current != null,
                    // MIKO <--
                ) {
                    Text(text = stringResource(MR.strings.copy))
                }
                TextButton(
                    onClick = {
                        scope.launchIO {
                            // MIKO --> R0.5: on failure keep the dialog and say why
                            val error = screenModel.migrateManga(replace = true)
                            withUIContext {
                                if (error == null) onComplete() else context.toast(context.migrationErrorMessage(error))
                            }
                            // MIKO <--
                        }
                    },
                    // MIKO -->
                    enabled = state.current != null,
                    // MIKO <--
                ) {
                    Text(text = stringResource(MR.strings.migrate))
                }
            }
        },
    )
}

private class MigrateDialogScreenModel(
    val sourcePreference: SourcePreferences = Injekt.get(),
    private val coverCache: CoverCache = Injekt.get(),
    private val downloadManager: DownloadManager = Injekt.get(),
    private val migrateManga: MigrateMangaUseCase = Injekt.get(),
    // MIKO -->
    private val sourceManager: SourceManager = Injekt.get(),
    // MIKO <--
) : StateScreenModel<MigrateDialogScreenModel.State>(State()) {

    // MIKO --> suspend, so that the downloads are counted off the main thread
    suspend fun init(current: Manga, target: Manga) {
        // The model outlives the dialog: drop the previous pair while this one loads
        mutableState.update { State() }
        val downloadCount = withIOContext { downloadManager.getDownloadCount(current) }
        val fromSource = withIOContext {
            val mergedSources = if (current.source == MERGED_SOURCE_ID) {
                sourceManager.getMergedSources(current.id)
            } else {
                null
            }
            sourceManager.getOrStub(current.source).getNameForMangaInfo(mergedSources)
        }
        val toSource = withIOContext { sourceManager.getOrStub(target.source).getNameForMangaInfo() }
        // MIKO <--
        val applicableFlags = buildList {
            MigrationFlag.entries.forEach {
                val applicable = when (it) {
                    MigrationFlag.CHAPTER -> true
                    MigrationFlag.CATEGORY -> true
                    // KMK -->
                    MigrationFlag.TRACK -> true
                    // KMK <--
                    MigrationFlag.CUSTOM_COVER -> current.hasCustomCover(coverCache)
                    MigrationFlag.NOTES -> current.notes.isNotBlank()
                    // MIKO --> always offered: a saved choice applies even when the count is 0
                    MigrationFlag.REMOVE_DOWNLOAD -> true
                    // MIKO <--
                    // KMK -->
                    MigrationFlag.EXTRA -> true
                    // KMK <--
                }
                if (applicable) add(it)
            }
        }
        val selectedFlags = sourcePreference.migrationFlags().get()
        mutableState.update {
            State(
                current = current,
                target = target,
                applicableFlags = applicableFlags,
                selectedFlags = selectedFlags,
                // MIKO -->
                fromSource = fromSource,
                toSource = toSource,
                downloadCount = downloadCount,
                // MIKO <--
            )
        }
    }

    fun toggleSelection(flag: MigrationFlag) {
        mutableState.update {
            val selectedFlags = it.selectedFlags.toMutableSet()
                .apply { if (contains(flag)) remove(flag) else add(flag) }
                .toSet()
            it.copy(selectedFlags = selectedFlags)
        }
    }

    // MIKO --> R0.5: returns the failure instead of swallowing it; null means migrated (or nothing to do)
    suspend fun migrateManga(replace: Boolean): Throwable? {
        val state = state.value
        val current = state.current ?: return null
        val target = state.target ?: return null
        // MIKO <--
        // KMK -->
        // sourcePreference.migrationFlags().set(state.selectedFlags)
        // KMK <--
        mutableState.update { it.copy(isMigrating = true) }
        try {
            migrateManga(
                current,
                target,
                replace,
                /* KMK --> */ state.selectedFlags /* KMK <-- */,
                // MIKO -->
                rethrowErrors = true,
                // MIKO <--
            )
            mutableState.update { it.copy(isMigrating = false, isMigrated = true) }
            // MIKO -->
            return null
            // MIKO <--
            // KMK -->
        } catch (e: Throwable) {
            mutableState.update { it.copy(isMigrating = false, isMigrated = false) }
            // KMK <--
            // MIKO -->
            if (e is CancellationException) throw e
            logcat(LogPriority.WARN, e) { "Migration of ${current.id} to ${target.id} failed" }
            return e
            // MIKO <--
        }
    }

    data class State(
        val current: Manga? = null,
        val target: Manga? = null,
        val applicableFlags: List<MigrationFlag> = emptyList(),
        val selectedFlags: Set<MigrationFlag> = emptySet(),
        // MIKO -->
        val fromSource: String = "",
        val toSource: String = "",
        val downloadCount: Int = 0,
        // MIKO <--
        val isMigrating: Boolean = false,
        val isMigrated: Boolean = false,
    )
}

// MIKO --> R0.5: a target with no chapters gets its own sentence; everything else is humanized.
private fun Context.migrationErrorMessage(error: Throwable): String = when (error) {
    is NoChaptersException -> stringResource(MKMR.strings.migration_error_no_chapters)
    else -> humanizeError(error)
}
// MIKO <--
