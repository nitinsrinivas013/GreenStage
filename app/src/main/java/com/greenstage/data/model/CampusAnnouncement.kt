package com.greenstage.data.model

enum class AnnouncementPriority(val label: String) {
    NORMAL("Normal"),
    IMPORTANT("Important"),
    URGENT("Urgent")
}

enum class AnnouncementTarget(val label: String) {
    ENTIRE_UNIVERSITY("Entire University"),
    DEPARTMENT("Specific Department"),
    ACADEMIC_YEAR("Specific Academic Year"),
    STUDENT_GROUP("Specific Student Group")
}

data class CampusAnnouncement(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val priority: AnnouncementPriority = AnnouncementPriority.NORMAL,
    val publishedAt: Long,
    val expiresAt: Long,
    val targetAudience: AnnouncementTarget = AnnouncementTarget.ENTIRE_UNIVERSITY,
    val targetValue: String = "",
    val createdBy: String
)
