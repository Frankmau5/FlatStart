package com.knrf.flatstart.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class CalendarRepositoryTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val ny = TimeZone.getTimeZone("America/New_York") // UTC-5 in December
    private val tokyo = TimeZone.getTimeZone("Asia/Tokyo") // UTC+9

    private fun ts(tz: TimeZone, year: Int, month: Int, day: Int, hour: Int, min: Int = 0): Long =
        Calendar.getInstance(tz).apply {
            clear()
            set(year, month - 1, day, hour, min, 0)
        }.timeInMillis

    @Test fun allDayEventWestOfUtcDoesNotShiftDay() {
        // Dec 21, 8:00 PM New York = Dec 22, 01:00 UTC
        val now = ts(ny, 2026, 12, 21, 20, 0)
        val tomorrowAllDay = CalendarEvent(
            title = "Holiday",
            startMillis = ts(utc, 2026, 12, 22, 0, 0),
            endMillis = ts(utc, 2026, 12, 23, 0, 0),
            allDay = true,
        )
        assertEquals(
            "tomorrow · all day",
            CalendarRepository.formatWhen(tomorrowAllDay, now, is24 = false, locale = Locale.US, localTz = ny),
        )
    }

    @Test fun todayAllDayEventWestOfUtcStaysActivePast7pm() {
        // Dec 21, 8:00 PM New York (past Dec 22 00:00 UTC)
        val now = ts(ny, 2026, 12, 21, 20, 0)
        val todayAllDay = CalendarEvent(
            title = "Birthday",
            startMillis = ts(utc, 2026, 12, 21, 0, 0),
            endMillis = ts(utc, 2026, 12, 22, 0, 0),
            allDay = true,
        )
        val picked = CalendarRepository.pickNext(listOf(todayAllDay), now, ny)
        assertEquals("Birthday", picked?.title)
        assertEquals(
            "today · all day",
            CalendarRepository.formatWhen(todayAllDay, now, is24 = false, locale = Locale.US, localTz = ny),
        )
    }

    @Test fun allDayEventEastOfUtcFormatsCorrectly() {
        // Dec 21, 2:00 AM Tokyo = Dec 20, 17:00 UTC
        val now = ts(tokyo, 2026, 12, 21, 2, 0)
        val todayAllDay = CalendarEvent(
            title = "Conference",
            startMillis = ts(utc, 2026, 12, 21, 0, 0),
            endMillis = ts(utc, 2026, 12, 22, 0, 0),
            allDay = true,
        )
        assertEquals("Conference", CalendarRepository.pickNext(listOf(todayAllDay), now, tokyo)?.title)
        assertEquals(
            "today · all day",
            CalendarRepository.formatWhen(todayAllDay, now, is24 = true, locale = Locale.US, localTz = tokyo),
        )
    }

    @Test fun endedTimedEventsAreSkippedAndEarliestPicked() {
        val now = ts(ny, 2026, 12, 21, 14, 0)
        val ended = CalendarEvent("Past", ts(ny, 2026, 12, 21, 12, 0), ts(ny, 2026, 12, 21, 13, 0), false)
        val later = CalendarEvent("Dinner", ts(ny, 2026, 12, 21, 19, 0), ts(ny, 2026, 12, 21, 20, 0), false)
        val sooner = CalendarEvent("Dentist", ts(ny, 2026, 12, 21, 15, 30), ts(ny, 2026, 12, 21, 16, 0), false)

        val picked = CalendarRepository.pickNext(listOf(ended, later, sooner), now, ny)
        assertEquals("Dentist", picked?.title)
        assertEquals(
            "today · 3:30 pm",
            CalendarRepository.formatWhen(sooner, now, is24 = false, locale = Locale.US, localTz = ny),
        )
        assertNull(CalendarRepository.pickNext(listOf(ended), now, ny))
    }
}
