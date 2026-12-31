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
import com.manuv.winterchime.data.ChimeSettings
import com.manuv.winterchime.data.ChimeSound
import androidx.core.app.NotificationCompat
import java.text.SimpleDateFormat
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale

data class TriggerPlan(
    val triggerAtMs: Long,
    val isQuietSleeping: Boolean
)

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

    private fun nextMidnightAnchoredSlot(
        reference: ZonedDateTime,
        intervalMinutes: Int,
        minLeadSeconds: Long
    ): ZonedDateTime {
        val dayStart = reference.truncatedTo(ChronoUnit.DAYS)
        val minutesSinceMidnight = Duration.between(dayStart, reference).toMinutes()
        val nextSlotMinutes = ((minutesSinceMidnight / intervalMinutes) + 1) * intervalMinutes
        var candidate = if (nextSlotMinutes >= 24L * 60L) {
            dayStart.plusDays(1)
        } else {
            dayStart.plusMinutes(nextSlotMinutes)
        }
        if (minLeadSeconds > 0L && Duration.between(reference, candidate).seconds < minLeadSeconds) {
            val nextAfter = candidate.plusMinutes(intervalMinutes.toLong())
            val candDayStart = candidate.truncatedTo(ChronoUnit.DAYS)
            candidate = if (Duration.between(candDayStart, nextAfter).toMinutes() >= 24L * 60L) {
                candDayStart.plusDays(1)
            } else {
                nextAfter
            }
        }
        return candidate
    }

    fun computeNextTrigger(now: ZonedDateTime, settings: ChimeSettings): TriggerPlan {
        val interval = settings.intervalMinutes.coerceIn(1, 23 * 60 + 59)
        var candidate = if (settings.alignToClock) {
            nextMidnightAnchoredSlot(now, interval, minLeadSeconds = 60L)
        } else {
            now.plusMinutes(interval.toLong())
        }

        var isQuietSleeping = false
        if (settings.quietHoursEnabled && settings.quietStartMinuteOfDay != settings.quietEndMinuteOfDay) {
            val candMin = candidate.hour * 60 + candidate.minute
            val start = settings.quietStartMinuteOfDay
            val end = settings.quietEndMinuteOfDay
            val inQuietWindow = if (start < end) {
                candMin in start until end
            } else {
                candMin >= start || candMin < end
            }

            if (inQuietWindow) {
                var wakeTime = candidate.truncatedTo(ChronoUnit.DAYS).plusMinutes(end.toLong())
                if (!wakeTime.isAfter(candidate)) {
                    wakeTime = wakeTime.plusDays(1)
                }
                if (settings.alignToClock) {
                    val wakeMin = wakeTime.hour * 60 + wakeTime.minute
                    if (wakeMin % interval != 0) {
                        wakeTime = nextMidnightAnchoredSlot(wakeTime, interval, minLeadSeconds = 0L)
                    }
                }
                candidate = wakeTime
                isQuietSleeping = true
            }
        }

        return TriggerPlan(
            triggerAtMs = candidate.toInstant().toEpochMilli(),
            isQuietSleeping = isQuietSleeping
        )
    }

    suspend fun scheduleNext(context: Context, intervalMinutes: Int? = null): Long {
        val prefs = ChimePreferences(context)
        val current = prefs.getCurrent()
        val effectiveSettings = if (intervalMinutes != null) {
            current.copy(intervalMinutes = intervalMinutes.coerceIn(1, 24 * 60))
        } else {
            current
        }
        val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(System.currentTimeMillis()), ZoneId.systemDefault())
        val plan = computeNextTrigger(now, effectiveSettings)

        scheduleAt(context, plan.triggerAtMs)
        prefs.setActiveState(
            isActive = true,
            nextChimeEpochMs = plan.triggerAtMs,
            isQuietSleeping = plan.isQuietSleeping
        )
        showOngoingCountdownNotification(
            context = context,
            sound = effectiveSettings.chimeSound,
            intervalMinutes = effectiveSettings.intervalMinutes,
            nextChimeEpochMs = plan.triggerAtMs,
            isQuietSleeping = plan.isQuietSleeping
        )
        return plan.triggerAtMs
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
        nextChimeEpochMs: Long,
        isQuietSleeping: Boolean = false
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

        val titleText = if (isQuietSleeping) {
            "Quiet Hours · Sleeping"
        } else {
            "Winter Chime · Every $label"
        }
        val bodyText = if (isQuietSleeping) {
            val wakeTime = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(nextChimeEpochMs))
            "Next chime at $wakeTime"
        } else {
            "Next chime (${sound.displayName})"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(titleText)
            .setContentText(bodyText)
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
