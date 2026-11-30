package com.gmail.coutdowncalendar

/** One row of public."TasksAndDates". [dbDate] is yyyy-MM-dd as stored in Supabase. */
data class CalendarEvent(
    val id: Long,
    val name: String,
    val dbDate: String,
    val owner: String,
    val dayOfWeek: String?,
    val description: String
) {
    private val parts = dbDate.split("-")
    val year: Int = parts[0].toInt()
    val month: Int = parts[1].toInt()
    val day: Int = parts[2].toInt()

    /** Display format dd-MM-yyyy (original year kept only for display of the stored date). */
    val displayDate: String get() = "%02d-%02d-%04d".format(day, month, year)

    /** dd-MM only, the year is ignored for the calendar listing. */
    val displayDayMonth: String get() = "%02d-%02d".format(day, month)

    /** Sort key within a year (1 Jan .. 31 Dec). */
    val dayMonthKey: Int get() = month * 100 + day
}

