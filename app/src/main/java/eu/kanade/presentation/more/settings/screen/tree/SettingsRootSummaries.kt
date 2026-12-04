package eu.kanade.presentation.more.settings.screen.tree

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.os.ConfigurationCompat
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.data.preference.MikoAppStatePreferences
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

// MIKO --> F-26 (proposal §3.11, mockup 19): "the summary says the state". The rows of the
// Settings root that have a state worth reading show it: theme, default reading mode, connected
// accounts, last backup and app lock. The rest keep a short list of what is inside.

/** How long ago the last backup was, told the way the summary says it. */
sealed interface BackupAge {
    data object Never : BackupAge
    data class Today(val time: LocalTime) : BackupAge
    data class Yesterday(val time: LocalTime) : BackupAge
    data class Earlier(val date: LocalDate) : BackupAge

    companion object {
        /** [lastMillis] ≤ 0 means no backup was ever written. A clock set back counts as today. */
        fun of(lastMillis: Long, nowMillis: Long, zone: ZoneId): BackupAge {
            if (lastMillis <= 0L) return Never
            val last = Instant.ofEpochMilli(lastMillis).atZone(zone)
            val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
            val day = last.toLocalDate()
            return when {
                !day.isBefore(today) -> Today(last.toLocalTime())
                day == today.minusDays(1) -> Yesterday(last.toLocalTime())
                else -> Earlier(day)
            }
        }
    }
}

@Composable
private fun currentLocale(): Locale =
    ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()

/** "Theme Original · light". */
@Composable
internal fun appearanceSummary(): String {
    val preferences = remember { Injekt.get<UiPreferences>() }
    val theme by preferences.appTheme().collectAsState()
    val mode by preferences.themeMode().collectAsState()
    val themeName = theme.titleRes?.let { stringResource(it) } ?: theme.name
    val modeName = stringResource(
        when (mode) {
            ThemeMode.LIGHT -> MR.strings.theme_light
            ThemeMode.DARK -> MR.strings.theme_dark
            ThemeMode.SYSTEM -> MR.strings.theme_system
        },
    ).lowercase(currentLocale())
    return stringResource(MKMR.strings.settings_root_appearance_state, themeName, modeName)
}

/** "Vertical strip by default". */
@Composable
internal fun readerSummary(): String {
    val preferences = remember { Injekt.get<ReaderPreferences>() }
    val mode by preferences.defaultReadingMode().collectAsState()
    return stringResource(
        MKMR.strings.settings_root_reader_state,
        stringResource(ReadingMode.fromPreference(mode).stringRes),
    )
}

/** "No accounts connected" or "2 accounts connected" (trackers signed in). */
@Composable
internal fun trackingSummary(): String {
    val trackerManager = remember { Injekt.get<TrackerManager>() }
    val loggedIn by remember(trackerManager) { trackerManager.loggedInTrackersFlow() }
        .collectAsState(initial = trackerManager.loggedInTrackers())
    val count = loggedIn.size
    return if (count == 0) {
        stringResource(MKMR.strings.settings_root_tracking_none)
    } else {
        pluralStringResource(MKMR.plurals.settings_root_tracking_accounts, count, count)
    }
}

/** "Last backup: today, 22:28", manual or automatic, whichever is newer. */
@Composable
internal fun dataSummary(): String {
    val backupPreferences = remember { Injekt.get<BackupPreferences>() }
    val appState = remember { MikoAppStatePreferences() }
    val lastAuto by backupPreferences.lastAutoBackupTimestamp().collectAsState()
    val lastManual by appState.lastManualBackupTimestamp().collectAsState()
    val locale = currentLocale()
    val age = BackupAge.of(maxOf(lastAuto, lastManual), System.currentTimeMillis(), ZoneId.systemDefault())
    val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
    val whenText = when (age) {
        BackupAge.Never -> return stringResource(MKMR.strings.last_backup_never)
        is BackupAge.Today -> stringResource(MKMR.strings.settings_root_backup_today, age.time.format(time))
        is BackupAge.Yesterday -> stringResource(MKMR.strings.settings_root_backup_yesterday, age.time.format(time))
        is BackupAge.Earlier ->
            age.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    }
    return stringResource(MKMR.strings.settings_root_backup_last, whenText)
}

/** "Lock on" / "Lock off". */
@Composable
internal fun securitySummary(): String {
    val preferences = remember { Injekt.get<SecurityPreferences>() }
    val locked by preferences.useAuthenticator().collectAsState()
    return stringResource(
        if (locked) MKMR.strings.settings_root_security_lock_on else MKMR.strings.settings_root_security_lock_off,
    )
}
// MIKO <--
