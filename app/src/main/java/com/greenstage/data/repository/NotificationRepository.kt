package com.greenstage.data.repository

import com.greenstage.data.model.AppNotification
import com.greenstage.data.model.NotificationType

interface NotificationRepository {
    suspend fun createNotification(
        userId: String,
        eventId: String?,
        title: String,
        message: String,
        type: NotificationType,
        dedupKey: String? = null
    ): Result<Unit>

    suspend fun getMyNotifications(): Result<List<AppNotification>>

    suspend fun markAsRead(notificationId: String): Result<Unit>

    suspend fun markAllAsRead(): Result<Unit>
}
