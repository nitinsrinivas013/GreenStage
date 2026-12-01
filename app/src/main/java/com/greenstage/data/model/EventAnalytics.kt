package com.greenstage.data.model

data class EventAnalytics(
    val eventId: String,
    val eventTitle: String,
    val totalRegistrations: Int = 0,
    val waitlistedCount: Int = 0,
    val confirmedAttendees: Int = 0,
    val attendancePercentage: Double = 0.0,
    val eventViews: Long = 0L,
    val savedCount: Long = 0L,
    val registrationConversionPercentage: Double = 0.0,
    val feedbackSummary: FeedbackSummary = FeedbackSummary(),
    val interestDistribution: Map<String, Int> = emptyMap()
)

data class UniversityStats(
    val totalEvents: Int = 0,
    val publishedEvents: Int = 0,
    val pendingEventApprovals: Int = 0,
    val pendingOrganiserVerifications: Int = 0,
    val verifiedOrganisers: Int = 0,
    val openModerationReports: Int = 0,
    val totalRegistrations: Long = 0L
)
