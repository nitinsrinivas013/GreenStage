package com.greenstage.data.repository

import com.greenstage.data.model.AnnouncementPriority
import com.greenstage.data.model.AnnouncementTarget
import com.greenstage.data.model.CampusAnnouncement

interface AnnouncementRepository {
    suspend fun createAnnouncement(
        title: String,
        description: String,
        category: String,
        priority: AnnouncementPriority,
        expiresAt: Long,
        targetAudience: AnnouncementTarget,
        targetValue: String
    ): Result<CampusAnnouncement>

    suspend fun getActiveAnnouncements(
        department: String = "",
        academicYear: String = ""
    ): Result<List<CampusAnnouncement>>

    suspend fun getAllAnnouncements(): Result<List<CampusAnnouncement>>

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit>
}
