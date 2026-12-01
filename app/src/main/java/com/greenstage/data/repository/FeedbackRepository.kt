package com.greenstage.data.repository

import com.greenstage.data.model.EventFeedback
import com.greenstage.data.model.FeedbackSummary

interface FeedbackRepository {
    suspend fun submitFeedback(
        eventId: String,
        overallRating: Int,
        organisationRating: Int,
        relevanceRating: Int,
        comment: String
    ): Result<String>

    suspend fun getFeedbackForEvent(eventId: String): Result<List<EventFeedback>>

    suspend fun getFeedbackSummary(eventId: String): Result<FeedbackSummary>

    suspend fun hasUserSubmittedFeedback(eventId: String): Result<Boolean>

    suspend fun reportFeedback(feedbackId: String, reason: String): Result<Unit>

    suspend fun getReportedFeedback(): Result<List<EventFeedback>>

    suspend fun moderateFeedback(feedbackId: String, hide: Boolean): Result<Unit>
}
