package com.gmail.timerapp

import org.junit.Assert.assertEquals
import org.junit.Test
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class ExampleUnitTest {
    @Test
    fun formatClockTime_formatsExactHhMmSsPm() {
        val calendar = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 5)
            set(Calendar.SECOND, 9)
            set(Calendar.MILLISECOND, 0)
        }
        val pm = DateFormatSymbols.getInstance(Locale.getDefault()).amPmStrings[Calendar.PM]
        assertEquals("02:05:09 $pm", formatClockTime(calendar.timeInMillis))
    }

    @Test
    fun formatClockTime_handlesMidnightAsTwelveAm() {
        val calendar = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val am = DateFormatSymbols.getInstance(Locale.getDefault()).amPmStrings[Calendar.AM]
        assertEquals("12:00:00 $am", formatClockTime(calendar.timeInMillis))
    }

    @Test
    fun formatRemainingTime_formatsPositiveDuration() {
        assertEquals("01:23:45", formatRemainingTime((1 * 3600 + 23 * 60 + 45) * 1000L))
        assertEquals("00:01:00", formatRemainingTime(59_001L))
        assertEquals("00:00:01", formatRemainingTime(1L))
    }

    @Test
    fun formatRemainingTime_formatsZeroAndMinusOverdue() {
        assertEquals("00:00:00", formatRemainingTime(0L))
        assertEquals("00:00:00", formatRemainingTime(-999L))
        assertEquals("-00:00:01", formatRemainingTime(-1_000L))
        assertEquals("-01:05:09", formatRemainingTime(-((1 * 3600 + 5 * 60 + 9) * 1000L)))
    }

    @Test
    fun formatDurationText_handlesSingularPluralAndCombinations() {
        assertEquals("6 hrs and 10 mins", formatDurationText((6 * 60 + 10) * 60_000L))
        assertEquals("1 hr and 1 min", formatDurationText((1 * 60 + 1) * 60_000L))
        assertEquals("2 hrs", formatDurationText(2 * 60 * 60_000L))
        assertEquals("45 mins", formatDurationText(45 * 60_000L))
    }

    @Test
    fun formatShortClockTime_formatsHourMinuteAmPm() {
        val calendar = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(Calendar.HOUR_OF_DAY, 17)
            set(Calendar.MINUTE, 10)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val pm = DateFormatSymbols.getInstance(Locale.getDefault()).amPmStrings[Calendar.PM]
        assertEquals("5:10 $pm", formatShortClockTime(calendar.timeInMillis))
    }

    @Test
    fun resolveStartTimeMillis_usesNowWhenEmpty() {
        val now = 1_700_000_000_123L
        assertEquals(now, resolveStartTimeMillis(now, null, null))
    }

    @Test
    fun resolveStartTimeMillis_usesPastTimeSameDayOrPreviousDay() {
        val nowCal = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 2, 1, 15, 30)
            set(Calendar.MILLISECOND, 0)
        }
        // Same day past time: 00:30 on Jan 2
        val sameDayExpected = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 2, 0, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals(
            sameDayExpected.timeInMillis,
            resolveStartTimeMillis(nowCal.timeInMillis, 0, 30)
        )

        // Future time relative to 01:15 on Jan 2 rolls back to previous day: 23:00 on Jan 1
        val prevDayExpected = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 1, 23, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals(
            prevDayExpected.timeInMillis,
            resolveStartTimeMillis(nowCal.timeInMillis, 23, null)
        )
    }
}
