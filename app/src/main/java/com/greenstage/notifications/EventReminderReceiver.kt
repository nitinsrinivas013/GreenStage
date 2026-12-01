package com.greenstage.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class EventReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EventReminderManager.EXTRA_TITLE) ?: "Upcoming Campus Event"
        val body = intent.getStringExtra(EventReminderManager.EXTRA_BODY) ?: "Your event starts soon."
        val notifId = intent.getIntExtra(EventReminderManager.EXTRA_NOTIF_ID, title.hashCode())
        EventReminderManager.showImmediateNotification(
            context = context,
            title = title,
            body = body,
            channelId = EventReminderManager.CHANNEL_REMINDERS,
            notificationId = notifId
        )
    }
}
