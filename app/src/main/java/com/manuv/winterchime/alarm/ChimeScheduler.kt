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
    private const val CHANNEL_ID = "winter_chime_alerts"
    private const val NOTIFICATION_ID = 2001

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return alarmManager.canScheduleExactAlarms()
    }

    suspend fun scheduleNext(context: Context, intervalMinutes: Int): Long {
        val triggerAtMs = System.currentTimeMillis() + intervalMinutes * 60_000L
        scheduleAt(context, triggerAtMs)
        ChimePreferences(context).setActiveState(isActive = true, nextChimeEpochMs = triggerAtMs)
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
    }

    fun postChimeNotification(context: Context, sound: ChimeSound, intervalMinutes: Int) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Hourly Chimes",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Silent status alert when a scheduled chime rings"
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)

        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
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
            .setContentTitle("Winter Chime")
            .setContentText("${sound.displayName} · Every $label")
            .setContentIntent(openAppIntent)
            .setAutoCancel(true)
            .setSilent(true)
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
