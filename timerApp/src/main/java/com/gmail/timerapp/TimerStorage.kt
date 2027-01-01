package com.gmail.timerapp

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar
import java.util.Locale

data class TimerSession(
    val startTimeMillis: Long,
    val endTimeMillis: Long
)

object TimerStorage {
    private const val PREFS_NAME = "timer_app_prefs"
    private const val KEY_START_TIME_MILLIS = "timer_start_time_millis"
    private const val KEY_END_TIME_MILLIS = "timer_end_time_millis"

    private val _activeSession = MutableStateFlow<TimerSession?>(null)
    val activeSession: StateFlow<TimerSession?> = _activeSession.asStateFlow()

    fun loadTimer(context: Context): TimerSession? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val start = prefs.getLong(KEY_START_TIME_MILLIS, 0L)
        val end = prefs.getLong(KEY_END_TIME_MILLIS, 0L)
        val session = if (start > 0L && end >= start) {
            TimerSession(startTimeMillis = start, endTimeMillis = end)
        } else {
            null
        }
        _activeSession.value = session
        return session
    }

    fun saveTimer(context: Context, startTimeMillis: Long, endTimeMillis: Long): TimerSession {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit(commit = true) {
            putLong(KEY_START_TIME_MILLIS, startTimeMillis)
            putLong(KEY_END_TIME_MILLIS, endTimeMillis)
        }
        val session = TimerSession(startTimeMillis = startTimeMillis, endTimeMillis = endTimeMillis)
        _activeSession.value = session
        return session
    }

    fun clearTimer(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit(commit = true) {
            remove(KEY_START_TIME_MILLIS)
            remove(KEY_END_TIME_MILLIS)
        }
        _activeSession.value = null
    }
}

internal fun resolveStartTimeMillis(
    nowMillis: Long,
    startHourInput: Int?,
    startMinuteInput: Int?
): Long {
    if (startHourInput == null) return nowMillis
    val minute = startMinuteInput ?: 0
    val calendar = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, startHourInput)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        if (timeInMillis > nowMillis) {
            add(Calendar.DAY_OF_YEAR, -1)
        }
    }
    return calendar.timeInMillis
}

internal fun formatRemainingTime(remainingMillis: Long): String {
    val totalSeconds = if (remainingMillis > 0L) {
        (remainingMillis + 999L) / 1000L
    } else {
        remainingMillis / 1000L
    }
    val sign = if (totalSeconds < 0L) "-" else ""
    val absSeconds = if (totalSeconds < 0L) -totalSeconds else totalSeconds
    val hours = absSeconds / 3600L
    val minutes = (absSeconds % 3600L) / 60L
    val seconds = absSeconds % 60L
    return String.format(Locale.getDefault(), "%s%02d:%02d:%02d", sign, hours, minutes, seconds)
}

internal fun formatDurationText(durationMillis: Long): String {
    val totalMinutes = (durationMillis / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    val hoursPart = when (hours) {
        0L -> null
        1L -> "1 hr"
        else -> "$hours hrs"
    }
    val minutesPart = when (minutes) {
        0L -> null
        1L -> "1 min"
        else -> "$minutes mins"
    }
    return when {
        hoursPart != null && minutesPart != null -> "$hoursPart and $minutesPart"
        hoursPart != null -> hoursPart
        minutesPart != null -> minutesPart
        else -> "0 mins"
    }
}
