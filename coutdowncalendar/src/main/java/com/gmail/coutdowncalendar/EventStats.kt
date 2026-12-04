package com.gmail.coutdowncalendar

import android.content.Context
import java.util.Calendar

/** Pure date math (proleptic Gregorian, no java.time so it works on minSdk 24). */
data class EventStats(
    /** Days from today to the original date; negative when it is in the past. */
    val originalDiff: Long,
    /** Days from today to this year's occurrence; negative when it already passed. */
    val thisYearDiff: Long,
    val isCurrentYear: Boolean,
    val dayOfYear: Int,
    val daysInYear: Int,
    val originalWeekday: String,
    val thisYearWeekday: String,
    val thisYearDay: Int,
    val monthName: String
) {
    companion object {
        private val WEEKDAYS = arrayOf(
            "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"
        )
        private val MONTHS = arrayOf(
            "January", "February", "March", "April", "May", "June", "July",
            "August", "September", "October", "November", "December"
        )

        fun compute(e: CalendarEvent, now: Calendar = Calendar.getInstance()): EventStats {
            val ty = now.get(Calendar.YEAR)
            val today = epochDay(ty, now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH))
            val original = epochDay(e.year, e.month, e.day)
            val thisDay = if (e.month == 2 && e.day == 29 && !isLeap(ty)) 28 else e.day
            val thisYear = epochDay(ty, e.month, thisDay)
            return EventStats(
                originalDiff = original - today,
                thisYearDiff = thisYear - today,
                isCurrentYear = e.year == ty,
                dayOfYear = (original - epochDay(e.year, 1, 1) + 1).toInt(),
                daysInYear = if (isLeap(e.year)) 366 else 365,
                originalWeekday = weekday(original),
                thisYearWeekday = weekday(thisYear),
                thisYearDay = thisDay,
                monthName = MONTHS[e.month - 1]
            )
        }

        fun isValidDate(y: Int, m: Int, d: Int): Boolean {
            if (y < 1 || m !in 1..12 || d < 1) return false
            val max = when (m) {
                2 -> if (isLeap(y)) 29 else 28
                4, 6, 9, 11 -> 30
                else -> 31
            }
            return d <= max
        }

        fun weekdayOf(y: Int, m: Int, d: Int) = weekday(epochDay(y, m, d))

        fun label(context: Context, diff: Long): String = when {
            diff == 0L -> context.getString(R.string.today)
            diff == 1L -> context.getString(R.string.tomorrow)
            diff == -1L -> context.getString(R.string.yesterday)
            diff > 0 -> context.getString(R.string.days_left, diff)
            else -> context.getString(R.string.days_ago, -diff)
        }

        private fun isLeap(y: Int) = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0

        private fun weekday(epochDay: Long) = WEEKDAYS[Math.floorMod(epochDay + 4, 7L).toInt()]

        private fun epochDay(year: Int, month: Int, day: Int): Long {
            val y = (if (month <= 2) year - 1 else year).toLong()
            val era = Math.floorDiv(y, 400L)
            val yoe = y - era * 400
            val doy = (153 * (if (month > 2) month - 3 else month + 9) + 2) / 5 + day - 1
            val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
            return era * 146097 + doe - 719468
        }
    }
}
