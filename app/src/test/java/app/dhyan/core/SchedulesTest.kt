package app.dhyan.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class SchedulesTest {

    private val zone = ZoneId.systemDefault()

    private fun millis(date: LocalDate, hour: Int, minute: Int): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun schedule(daysMask: Int, startMinute: Int) = Schedule(
        id = 1,
        name = "Study",
        daysMask = daysMask,
        startMinute = startMinute,
        durationMin = 45,
        enabled = true,
        strict = false,
    )

    // 2026-11-23 is a Monday.
    private val monday = LocalDate.of(2026, 11, 23)

    @Test
    fun `fires later the same day`() {
        val from = millis(monday, 9, 0)
        val expected = millis(monday, 10, 0)
        val actual = Schedules.nextTrigger(schedule(daysMask = 0b0000001, startMinute = 600), from)
        assertEquals(expected, actual)
    }

    @Test
    fun `rolls to next week when the time has passed`() {
        val from = millis(monday, 11, 0)
        val expected = millis(monday.plusWeeks(1), 10, 0)
        val actual = Schedules.nextTrigger(schedule(daysMask = 0b0000001, startMinute = 600), from)
        assertEquals(expected, actual)
    }

    @Test
    fun `rolls to the next selected day`() {
        val from = millis(monday, 11, 0)
        val expected = millis(monday.plusDays(1), 8, 30)
        val actual = Schedules.nextTrigger(schedule(daysMask = 0b0000010, startMinute = 510), from)
        assertEquals(expected, actual)
    }

    @Test
    fun `weekday mask skips the weekend`() {
        val friday = LocalDate.of(2026, 11, 27)
        val from = millis(friday, 23, 0)
        val expected = millis(friday.plusDays(3), 7, 0)
        val actual = Schedules.nextTrigger(schedule(daysMask = 0b0011111, startMinute = 420), from)
        assertEquals(expected, actual)
    }

    @Test
    fun `empty mask has no next trigger`() {
        assertNull(Schedules.nextTrigger(schedule(daysMask = 0, startMinute = 600), millis(monday, 9, 0)))
    }
}

class TimeFormatTest {

    @Test
    fun `formats hours and minutes`() {
        assertEquals("1h 30m", formatDuration(90 * 60_000L))
        assertEquals("2h", formatDuration(120 * 60_000L))
        assertEquals("45m", formatDuration(45 * 60_000L))
        assertEquals("30s", formatDuration(30_000L))
    }

    @Test
    fun `formats a countdown clock`() {
        assertEquals("25:00", formatClock(25 * 60_000L))
        assertEquals("1:05:09", formatClock(3_909_000L))
        assertEquals("00:00", formatClock(-5_000L))
    }
}
