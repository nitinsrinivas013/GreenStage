package com.greenstage.data.source.mock

import com.greenstage.data.model.AppNotification
import com.greenstage.data.model.NotificationType
import com.greenstage.data.repository.NotificationRepository
import java.util.UUID

internal class MockNotificationRepository(
    private val dataSource: MockDataSource
) : NotificationRepository {

    override suspend fun createNotification(
        userId: String,
        eventId: String?,
        title: String,
        message: String,
        type: NotificationType,
        dedupKey: String?
    ): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val list = dataSource.notifications.getOrPut(userId) { mutableListOf() }
            val notifId = dedupKey ?: UUID.randomUUID().toString()
            if (dedupKey != null && list.any { it.id == dedupKey }) {
                return@runCatching
            }
            list.add(
                0,
                AppNotification(
                    id = notifId,
                    userId = userId,
                    eventId = eventId,
                    title = title,
                    message = message,
                    type = type,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    override suspend fun getMyNotifications(): Result<List<AppNotification>> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            dataSource.notifications[uid]?.sortedByDescending { it.createdAt } ?: emptyList()
        }
    }

    override suspend fun markAsRead(notificationId: String): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            val list = dataSource.notifications[uid] ?: return@runCatching
            val idx = list.indexOfFirst { it.id == notificationId }
            if (idx >= 0) {
                list[idx] = list[idx].copy(isRead = true)
            }
        }
    }

    override suspend fun markAllAsRead(): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            val list = dataSource.notifications[uid] ?: return@runCatching
            for (i in list.indices) {
                list[i] = list[i].copy(isRead = true)
            }
        }
    }
}
