package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.os.ConfigurationCompat
import java.time.DayOfWeek
import java.time.temporal.WeekFields
import java.util.Locale

// MIKO --> F-28 (proposal §3.12): the lock days follow the week of the user's locale (Monday
// first in Spain, Sunday first in the US) in the dialog and in the row's summary alike.

/** The seven [SettingsSecurityScreen.DayOption]s starting at [firstDayOfWeek]. */
internal fun lockDaysInWeekOrder(firstDayOfWeek: DayOfWeek): List<SettingsSecurityScreen.DayOption> {
    // DayOption is declared Sunday first; DayOfWeek numbers Monday 1 … Sunday 7.
    val days = SettingsSecurityScreen.DayOption.entries
    val offset = firstDayOfWeek.value % days.size
    return days.drop(offset) + days.take(offset)
}

/** [lockDaysInWeekOrder] for the locale the UI is shown in. */
@Composable
@ReadOnlyComposable
internal fun lockDaysInLocaleOrder(): List<SettingsSecurityScreen.DayOption> {
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()
    return lockDaysInWeekOrder(WeekFields.of(locale).firstDayOfWeek)
}
// MIKO <--
