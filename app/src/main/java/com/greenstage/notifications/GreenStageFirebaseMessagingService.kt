package com.greenstage.notifications

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.greenstage.app.GreenStageApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class GreenStageFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val app = applicationContext as? GreenStageApplication ?: return
        serviceScope.launch {
            app.userRepository.updateFcmToken(token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title ?: message.data["title"] ?: return
        val body = message.notification?.body ?: message.data["body"] ?: ""
        val type = message.data["type"] ?: ""
        val channel = when (type) {
            "RECOMMENDATION" -> EventReminderManager.CHANNEL_RECOMMENDATIONS
            "EVENT_REMINDER", "EVENT_STARTING_SOON" -> EventReminderManager.CHANNEL_REMINDERS
            else -> EventReminderManager.CHANNEL_UPDATES
        }
        EventReminderManager.showImmediateNotification(
            context = applicationContext,
            title = title,
            body = body,
            channelId = channel,
            notificationId = (message.messageId ?: (title + body)).hashCode()
        )
    }
}
