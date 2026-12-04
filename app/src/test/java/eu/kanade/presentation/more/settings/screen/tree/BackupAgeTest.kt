package eu.kanade.presentation.more.settings.screen.tree

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** MIKO — F-26: "Last backup: today, 22:28" in the Settings root. */
class BackupAgeTest {

    private val zone = ZoneId.of("Europe/Madrid")
    private val now = ZonedDateTime.of(2026, 12, 4, 9, 30, 0, 0, zone)

    private fun millis(at: ZonedDateTime) = at.toInstant().toEpochMilli()

    @Test
    fun `no backup is never`() {
        assertEquals(BackupAge.Never, BackupAge.of(0L, millis(now), zone))
    }

    @Test
    fun `a backup earlier today is today with its time`() {
        val last = now.withHour(0).withMinute(5)
        assertEquals(BackupAge.Today(LocalTime.of(0, 5)), BackupAge.of(millis(last), millis(now), zone))
    }

    @Test
    fun `a backup late yesterday is yesterday`() {
        val last = now.minusDays(1).withHour(22).withMinute(28)
        assertEquals(BackupAge.Yesterday(LocalTime.of(22, 28)), BackupAge.of(millis(last), millis(now), zone))
    }

    @Test
    fun `an older backup is its date`() {
        val last = now.minusDays(3)
        assertEquals(BackupAge.Earlier(LocalDate.of(2026, 12, 1)), BackupAge.of(millis(last), millis(now), zone))
    }

    @Test
    fun `a backup after now (clock set back) counts as today`() {
        val last = now.plusHours(2)
        assertEquals(BackupAge.Today(LocalTime.of(11, 30)), BackupAge.of(millis(last), millis(now), zone))
    }
}
