package com.greenstage.data.repository

import com.greenstage.data.model.EventModerationReport
import com.greenstage.data.model.ReportReason
import com.greenstage.data.model.ReportStatus

interface ModerationRepository {
    suspend fun reportEvent(
        eventId: String,
        reason: ReportReason,
        details: String
    ): Result<String>

    suspend fun getAllReports(): Result<List<EventModerationReport>>

    suspend fun resolveReport(
        reportId: String,
        status: ReportStatus,
        resolutionNote: String
    ): Result<Unit>
}
