package com.greenstage.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.greenstage.app.MainActivity
import com.greenstage.app.R
import com.greenstage.data.model.Event

object EventReminderManager {

    const val CHANNEL_REMINDERS = "greenstage_reminders"
    const val CHANNEL_UPDATES = "greenstage_updates"
    const val CHANNEL_RECOMMENDATIONS = "greenstage_recommendations"

    const val EXTRA_EVENT_ID = "extra_event_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_NOTIF_ID = "extra_notif_id"

    fun ensureNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channels = listOf(
                NotificationChannel(
                    CHANNEL_REMINDERS,
                    "Event Reminders",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply { description = "Reminders before registered or saved events begin." },
                NotificationChannel(
                    CHANNEL_UPDATES,
                    "Event & Campus Updates",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Venue, schedule, cancellation, and announcement updates." },
                NotificationChannel(
                    CHANNEL_RECOMMENDATIONS,
                    "Recommended Events",
                    NotificationManager.IMPORTANCE_LOW
                ).apply { description = "Personalised campus event suggestions." }
            )
            channels.forEach { manager.createNotificationChannel(it) }
        }
    }

    fun scheduleEventReminder(
        context: Context,
        event: Event,
        leadTimeMillis: Long = 3_600_000L,
        dedupTag: String = "reminder"
    ) {
        ensureNotificationChannels(context)
        val prefs = context.getSharedPreferences("greenstage_reminder_dedup", Context.MODE_PRIVATE)
        val key = "${event.id}_$dedupTag"
        val triggerAt = event.startAt - leadTimeMillis
        val now = System.currentTimeMillis()
        if (triggerAt <= now) return
        if (prefs.getLong(key, -1L) == triggerAt) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val notifId = key.hashCode()
        val intent = Intent(context, EventReminderReceiver::class.java).apply {
            putExtra(EXTRA_EVENT_ID, event.id)
            putExtra(EXTRA_TITLE, "Starting Soon: ${event.title}")
            putExtra(EXTRA_BODY, "At ${event.venue}. Don't forget your check-in ticket!")
            putExtra(EXTRA_NOTIF_ID, notifId)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        runCatching {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            prefs.edit().putLong(key, triggerAt).apply()
        }
    }

    fun cancelEventReminder(context: Context, eventId: String, dedupTag: String = "reminder") {
        val key = "${eventId}_$dedupTag"
        val notifId = key.hashCode()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, EventReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        context.getSharedPreferences("greenstage_reminder_dedup", Context.MODE_PRIVATE)
            .edit().remove(key).apply()
    }

    fun showImmediateNotification(
        context: Context,
        title: String,
        body: String,
        channelId: String = CHANNEL_UPDATES,
        notificationId: Int = (title + body).hashCode()
    ) {
        ensureNotificationChannels(context)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.green_stage_icon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
