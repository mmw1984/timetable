package com.timetable.wear.widgets

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * Foreground ticker: widgets have no tile-style freshness refresh, so this
 * pushes fresh countdown/schedule documents every 30s while it runs. Started
 * when a widget is added (or the app opens); personal-use only.
 */
class WidgetTickService : Service() {

    private val scope = CoroutineScope(Job() + Dispatchers.Default)
    private var tickJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        startForeground(
            NOTIFICATION_ID,
            Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("課表更新中")
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .build()
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (tickJob?.isActive != true) {
            tickJob = scope.launch {
                while (isActive) {
                    runCatching { CountdownWidget().triggerUpdateAll(this@WidgetTickService) }
                    runCatching { ScheduleWidget().triggerUpdateAll(this@WidgetTickService) }
                    delay(nextTickDelayMillis())
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        tickJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun nextTickDelayMillis(): Long {
        val day = LocalDate.now().dayOfWeek
        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) return OFF_HOURS_TICK_MILLIS
        val now = LocalTime.now()
        val minutes = now.hour * 60 + now.minute
        return if (minutes in SCHOOL_POLL_START_MIN..SCHOOL_POLL_END_MIN) {
            TICK_MILLIS
        } else {
            OFF_HOURS_TICK_MILLIS
        }
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "小工具更新", NotificationManager.IMPORTANCE_MIN)
            )
        }
    }

    companion object {
        private const val CHANNEL_ID = "widget_tick"
        private const val NOTIFICATION_ID = 1001
        private const val TICK_MILLIS = 30_000L
        private const val OFF_HOURS_TICK_MILLIS = 300_000L
        private const val SCHOOL_POLL_START_MIN = 7 * 60 + 15
        private const val SCHOOL_POLL_END_MIN = 17 * 60 + 30

        fun start(context: Context) {
            context.startForegroundService(Intent(context, WidgetTickService::class.java))
        }
    }
}
