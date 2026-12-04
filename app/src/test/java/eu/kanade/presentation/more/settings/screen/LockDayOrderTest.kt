package eu.kanade.presentation.more.settings.screen

import eu.kanade.presentation.more.settings.screen.SettingsSecurityScreen.DayOption
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.temporal.WeekFields
import java.util.Locale

/** MIKO — F-28: the lock days start on the locale's first weekday. */
class LockDayOrderTest {

    @Test
    fun `a Monday-first week puts Sunday last`() {
        assertEquals(
            listOf(
                DayOption.Monday,
                DayOption.Tuesday,
                DayOption.Wednesday,
                DayOption.Thursday,
                DayOption.Friday,
                DayOption.Saturday,
                DayOption.Sunday,
            ),
            lockDaysInWeekOrder(DayOfWeek.MONDAY),
        )
    }

    @Test
    fun `a Sunday-first week keeps the declared order`() {
        assertEquals(DayOption.entries.toList(), lockDaysInWeekOrder(DayOfWeek.SUNDAY))
    }

    @Test
    fun `a Saturday-first week starts on Saturday and keeps all seven days`() {
        val days = lockDaysInWeekOrder(DayOfWeek.SATURDAY)
        assertEquals(DayOption.Saturday, days.first())
        assertEquals(DayOption.Friday, days.last())
        assertEquals(DayOption.entries.toSet(), days.toSet())
    }

    @Test
    fun `Spain starts on Monday and the US on Sunday`() {
        assertEquals(
            DayOption.Monday,
            lockDaysInWeekOrder(WeekFields.of(Locale.forLanguageTag("es-ES")).firstDayOfWeek).first(),
        )
        assertEquals(
            DayOption.Sunday,
            lockDaysInWeekOrder(WeekFields.of(Locale.US).firstDayOfWeek).first(),
        )
    }
}
