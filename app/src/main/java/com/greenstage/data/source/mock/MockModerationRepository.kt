package com.greenstage.data.source.mock

import com.greenstage.data.model.AccountType
import com.greenstage.data.model.EventModerationReport
import com.greenstage.data.model.ReportReason
import com.greenstage.data.model.ReportStatus
import com.greenstage.data.repository.ModerationRepository
import java.util.UUID

internal class MockModerationRepository(
    private val dataSource: MockDataSource
) : ModerationRepository {

    override suspend fun reportEvent(
        eventId: String,
        reason: ReportReason,
        details: String
    ): Result<String> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[uid] ?: error("User profile not found.")
            val event = dataSource.events[eventId] ?: error("Event not found.")
            require(details.isNotBlank()) { "Please describe your concern." }

            val id = UUID.randomUUID().toString()
            dataSource.moderationReports[id] = EventModerationReport(
                id = id,
                eventId = eventId,
                eventTitle = event.title,
                reportedBy = uid,
                reporterName = user.name,
                reason = reason,
                details = details.trim(),
                status = ReportStatus.OPEN,
                createdAt = System.currentTimeMillis()
            )
            id
        }
    }

    override suspend fun getAllReports(): Result<List<EventModerationReport>> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[uid] ?: error("User profile not found.")
            check(user.accountType == AccountType.UNIVERSITY_ADMIN) {
                "Only University Admins can review moderation reports."
            }
            dataSource.moderationReports.values.sortedByDescending { it.createdAt }
        }
    }

    override suspend fun resolveReport(
        reportId: String,
        status: ReportStatus,
        resolutionNote: String
    ): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[uid] ?: error("User profile not found.")
            check(user.accountType == AccountType.UNIVERSITY_ADMIN) {
                "Only University Admins can resolve moderation reports."
            }
            val report = dataSource.moderationReports[reportId] ?: error("Report not found.")
            dataSource.moderationReports[reportId] = report.copy(
                status = status,
                resolutionNote = resolutionNote.trim(),
                resolvedAt = System.currentTimeMillis(),
                resolvedBy = uid
            )
        }
    }
}
