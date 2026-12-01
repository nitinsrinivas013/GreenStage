package com.greenstage.data.model

enum class ReportReason(val label: String) {
    FAKE_EVENT("Fake Event"),
    INCORRECT_INFORMATION("Incorrect Information"),
    SPAM("Spam"),
    INAPPROPRIATE_CONTENT("Inappropriate Content"),
    CANCELLED_STILL_ADVERTISED("Cancelled Event Still Advertised"),
    OTHER("Other Concerns")
}

enum class ReportStatus(val label: String) {
    OPEN("Open"),
    UNDER_REVIEW("Under Review"),
    RESOLVED("Resolved"),
    DISMISSED("Dismissed")
}

data class EventModerationReport(
    val id: String,
    val eventId: String,
    val eventTitle: String,
    val reportedBy: String,
    val reporterName: String,
    val reason: ReportReason,
    val details: String,
    val status: ReportStatus = ReportStatus.OPEN,
    val resolutionNote: String? = null,
    val createdAt: Long,
    val resolvedAt: Long? = null,
    val resolvedBy: String? = null
)
