package com.manuv.winterchime.alarm

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.manuv.winterchime.MainActivity
import com.manuv.winterchime.data.ChimePreferences
import com.manuv.winterchime.data.ChimeSound
import androidx.core.app.NotificationCompat

object ChimeScheduler {

    private const val ALARM_REQUEST_CODE = 1001
    private const val PAUSE_REQUEST_CODE = 1002
    private const val LEGACY_CHANNEL_ID = "winter_chime_status"
    private const val CHANNEL_ID = "winter_chime_lockscreen_v2"
    private const val NOTIFICATION_ID = 2001
    const val ACTION_PAUSE = "com.manuv.winterchime.ACTION_PAUSE"

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return alarmManager.canScheduleExactAlarms()
    }

    suspend fun scheduleNext(context: Context, intervalMinutes: Int): Long {
        val triggerAtMs = System.currentTimeMillis() + intervalMinutes * 60_000L
        scheduleAt(context, triggerAtMs)
        val prefs = ChimePreferences(context)
        prefs.setActiveState(isActive = true, nextChimeEpochMs = triggerAtMs)
        val settings = prefs.getCurrent()
        showOngoingCountdownNotification(
            context = context,
            sound = settings.chimeSound,
            intervalMinutes = intervalMinutes,
            nextChimeEpochMs = triggerAtMs
        )
        return triggerAtMs
    }

    fun scheduleAt(context: Context, triggerAtMs: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildPendingIntent(context)

        if (canScheduleExact(context)) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMs,
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMs,
                pendingIntent
            )
        }
    }

    suspend fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildPendingIntent(context))
        ChimePreferences(context).setActiveState(isActive = false, nextChimeEpochMs = 0L)
        cancelOngoingNotification(context)
    }

    fun cancelOngoingNotification(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(NOTIFICATION_ID)
    }

    fun showOngoingCountdownNotification(
        context: Context,
        sound: ChimeSound,
        intervalMinutes: Int,
        nextChimeEpochMs: Long
    ) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        // Remove old IMPORTANCE_LOW channel so lockscreen visibility takes effect immediately
        runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_ID) }

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Active Chime Timer",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Shows the live countdown to the next chime on the lockscreen and notification shade"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)

        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = PendingIntent.getBroadcast(
            context,
            PAUSE_REQUEST_CODE,
            Intent(context, ChimeReceiver::class.java).setAction(ACTION_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val label = if (intervalMinutes >= 60 && intervalMinutes % 60 == 0) {
            val h = intervalMinutes / 60
            if (h == 1) "1 hour" else "$h hours"
        } else {
            "$intervalMinutes min"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Winter Chime · Every $label")
            .setContentText("Next chime (${sound.displayName})")
            .setWhen(nextChimeEpochMs)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openAppIntent)
            .addAction(0, "Pause", pauseIntent)
            .build()

        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ChimeReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
