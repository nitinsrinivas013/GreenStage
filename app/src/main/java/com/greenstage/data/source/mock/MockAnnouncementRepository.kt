package com.greenstage.data.source.mock

import com.greenstage.data.model.AccountType
import com.greenstage.data.model.AnnouncementPriority
import com.greenstage.data.model.AnnouncementTarget
import com.greenstage.data.model.CampusAnnouncement
import com.greenstage.data.repository.AnnouncementRepository
import java.util.UUID

internal class MockAnnouncementRepository(
    private val dataSource: MockDataSource
) : AnnouncementRepository {

    override suspend fun createAnnouncement(
        title: String,
        description: String,
        category: String,
        priority: AnnouncementPriority,
        expiresAt: Long,
        targetAudience: AnnouncementTarget,
        targetValue: String
    ): Result<CampusAnnouncement> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[uid] ?: error("User profile not found.")
            check(user.accountType == AccountType.UNIVERSITY_ADMIN) {
                "Only University Admins can publish campus announcements."
            }
            require(title.isNotBlank()) { "Announcement title cannot be empty." }
            require(description.isNotBlank()) { "Announcement description cannot be empty." }

            val now = System.currentTimeMillis()
            val announcement = CampusAnnouncement(
                id = UUID.randomUUID().toString(),
                title = title.trim(),
                description = description.trim(),
                category = category.trim().ifBlank { "Campus Notice" },
                priority = priority,
                publishedAt = now,
                expiresAt = expiresAt,
                targetAudience = targetAudience,
                targetValue = targetValue.trim(),
                createdBy = uid
            )
            dataSource.announcements[announcement.id] = announcement
            announcement
        }
    }

    override suspend fun getActiveAnnouncements(
        department: String,
        academicYear: String
    ): Result<List<CampusAnnouncement>> = runCatching {
        synchronized(dataSource.lock) {
            val now = System.currentTimeMillis()
            dataSource.announcements.values
                .filter { it.expiresAt > now }
                .filter { ann ->
                    when (ann.targetAudience) {
                        AnnouncementTarget.ENTIRE_UNIVERSITY -> true
                        AnnouncementTarget.DEPARTMENT ->
                            department.isBlank() || ann.targetValue.equals(department, ignoreCase = true)
                        AnnouncementTarget.ACADEMIC_YEAR ->
                            academicYear.isBlank() || ann.targetValue.equals(academicYear, ignoreCase = true)
                        AnnouncementTarget.STUDENT_GROUP -> true
                    }
                }
                .sortedByDescending { it.publishedAt }
        }
    }

    override suspend fun getAllAnnouncements(): Result<List<CampusAnnouncement>> = runCatching {
        synchronized(dataSource.lock) {
            dataSource.announcements.values.sortedByDescending { it.publishedAt }
        }
    }

    override suspend fun deleteAnnouncement(announcementId: String): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[uid] ?: error("User profile not found.")
            check(user.accountType == AccountType.UNIVERSITY_ADMIN) {
                "Only University Admins can delete announcements."
            }
            dataSource.announcements.remove(announcementId)
        }
    }
}
