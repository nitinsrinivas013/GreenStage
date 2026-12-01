package com.greenstage.data.model

enum class NotificationType {
    REGISTRATION_CONFIRMED,
    WAITLIST_PROMOTED,
    EVENT_REMINDER,
    EVENT_STARTING_SOON,
    VENUE_CHANGED,
    TIME_CHANGED,
    EVENT_CANCELLED,
    REGISTRATION_DEADLINE,
    RECOMMENDATION,
    ORGANISER_VERIFICATION,
    EVENT_APPROVAL,
    ANNOUNCEMENT
}

data class AppNotification(
    val id: String,
    val userId: String,
    val eventId: String? = null,
    val title: String,
    val message: String,
    val type: NotificationType,
    val createdAt: Long,
    val isRead: Boolean = false
)
