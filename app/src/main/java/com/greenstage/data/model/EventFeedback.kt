package com.greenstage.data.model

data class EventFeedback(
    val id: String,
    val eventId: String,
    val studentId: String,
    val studentName: String,
    val overallRating: Int,
    val organisationRating: Int,
    val relevanceRating: Int,
    val comment: String = "",
    val isReported: Boolean = false,
    val reportReason: String? = null,
    val isHidden: Boolean = false,
    val createdAt: Long
)

data class FeedbackSummary(
    val totalResponses: Int = 0,
    val averageOverall: Double = 0.0,
    val averageOrganisation: Double = 0.0,
    val averageRelevance: Double = 0.0
)
