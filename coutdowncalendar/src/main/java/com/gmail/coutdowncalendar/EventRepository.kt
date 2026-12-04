package com.gmail.coutdowncalendar

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar

/** Minimal Supabase PostgREST client for the "TasksAndDates" table. */
object EventRepository {

    private const val TABLE = "TasksAndDates"

    val isConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    /** Blocking call: run off the main thread. Returns events owned by [owner]. */
    fun fetchForOwner(owner: String): List<CalendarEvent> {
        val q = "select=*&owner=eq.${URLEncoder.encode(owner, "UTF-8")}&order=dates.asc"
        val json = JSONArray(request(q))
        val list = ArrayList<CalendarEvent>()
        for (i in 0 until json.length()) {
            val event = parse(json.getJSONObject(i)) ?: continue
            list.add(event)
        }
        return sortForYear(list)
    }

    /**
     * Ignores the original year. Events from today until 31 Dec come first (ascending),
     * followed by events from 1 Jan up to yesterday (ascending), so the most recent past
     * event is at the bottom.
     */
    fun sortForYear(events: List<CalendarEvent>): List<CalendarEvent> {
        val c = Calendar.getInstance()
        val todayKey = (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)
        val sorted = events.sortedWith(compareBy({ it.dayMonthKey }, { it.year }))
        val upcoming = sorted.filter { it.dayMonthKey >= todayKey }
        val past = sorted.filter { it.dayMonthKey < todayKey }
        return upcoming + past
    }

    /** Blocking call: inserts a row and returns it as stored. */
    fun insert(name: String, day: Int, month: Int, year: Int, weekday: String, owner: String): CalendarEvent {
        val body = JSONObject()
            .put("task_name", name)
            .put("dates", "%04d-%02d-%02d".format(year, month, day))
            .put("owner", owner)
            .put("day_of_the_week", weekday)
            .put("description", "")
        val arr = JSONArray(request("select=*", "POST", body.toString()))
        return parse(arr.getJSONObject(0)) ?: error("Unexpected response from Supabase")
    }

    private fun parse(o: JSONObject): CalendarEvent? {
        if (o.isNull("dates")) return null
        return try {
            CalendarEvent(
                id = o.getLong("id"),
                name = o.optString("task_name", ""),
                dbDate = o.getString("dates"),
                owner = o.optString("owner", ""),
                dayOfWeek = if (o.isNull("day_of_the_week")) null else o.getString("day_of_the_week"),
                description = o.optString("description", "")
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun request(query: String, method: String = "GET", body: String? = null): String {
        check(isConfigured) { "Supabase not configured. Add supabase.url and supabase.anonKey to local.properties." }
        val url = URL(BuildConfig.SUPABASE_URL.trimEnd('/') + "/rest/v1/$TABLE?$query")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15_000
            conn.readTimeout = 20_000
            conn.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
            if (!BuildConfig.SUPABASE_ANON_KEY.startsWith("sb_")) {
                conn.setRequestProperty("Authorization", "Bearer ${BuildConfig.SUPABASE_ANON_KEY}")
            }
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.setRequestProperty("Prefer", "return=representation")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error("Supabase error $code: $text")
            return text
        } finally {
            conn.disconnect()
        }
    }
}

