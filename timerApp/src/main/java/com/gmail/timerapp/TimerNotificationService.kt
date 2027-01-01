package com.gmail.timerapp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun formatClockTime(timeMillis: Long): String {
    val formatter = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
    return formatter.format(Date(timeMillis))
}

internal fun formatShortClockTime(timeMillis: Long): String {
    val formatter = SimpleDateFormat("MMM d, yyyy, h:mm a", Locale.getDefault())
    return formatter.format(Date(timeMillis))
}

class TimerNotificationService : Service() {

    companion object {
        const val ACTION_START = "com.gmail.timerapp.action.START"
        const val ACTION_STOP = "com.gmail.timerapp.action.STOP"

        private const val CHANNEL_ID = "timer_app_clock"
        private const val NOTIFICATION_ID = 9201
        private const val REQUEST_CODE_OPEN = 1
        private const val REQUEST_CODE_STOP = 2

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, TimerNotificationService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, TimerNotificationService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun refreshIfRunning(context: Context) {
            if (_isRunning.value) {
                start(context)
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val timeFormatter = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
    private lateinit var notificationManager: NotificationManager

    private val ticker = object : Runnable {
        override fun run() {
            val now = System.currentTimeMillis()
            notificationManager.notify(NOTIFICATION_ID, buildNotification(now))
            val delayMs = 1000L - (now % 1000L)
            handler.postDelayed(this, delayMs)
        }
    }

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(NotificationManager::class.java)
        TimerStorage.loadTimer(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTickerAndSelf()
            return START_NOT_STICKY
        }

        TimerStorage.loadTimer(this)

        val now = System.currentTimeMillis()
        val notification = buildNotification(now)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        _isRunning.value = true
        handler.removeCallbacks(ticker)
        val initialDelayMs = 1000L - (now % 1000L)
        handler.postDelayed(ticker, initialDelayMs)

        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        _isRunning.value = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun stopTickerAndSelf() {
        handler.removeCallbacks(ticker)
        _isRunning.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.timer_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.timer_notification_channel_desc)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(timeMillis: Long): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            REQUEST_CODE_OPEN,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, TimerNotificationService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            REQUEST_CODE_STOP,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val activeTimer = TimerStorage.activeSession.value
        val title: String
        val contentText: String
        if (activeTimer != null) {
            val endFormatted = timeFormatter.format(Date(activeTimer.endTimeMillis))
            title = getString(R.string.timer_notification_remaining_title, endFormatted)
            contentText = formatRemainingTime(activeTimer.endTimeMillis - timeMillis)
        } else {
            title = getString(R.string.timer_app_title)
            contentText = timeFormatter.format(Date(timeMillis))
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openPendingIntent)
            .addAction(0, getString(R.string.timer_notification_stop), stopPendingIntent)
            .build()
    }
}
