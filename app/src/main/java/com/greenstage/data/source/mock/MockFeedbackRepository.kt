package com.greenstage.data.source.mock

import com.greenstage.data.model.AccountType
import com.greenstage.data.model.EventApprovalStatus
import com.greenstage.data.model.EventFeedback
import com.greenstage.data.model.FeedbackSummary
import com.greenstage.data.repository.FeedbackRepository

internal class MockFeedbackRepository(
    private val dataSource: MockDataSource
) : FeedbackRepository {

    override suspend fun submitFeedback(
        eventId: String,
        overallRating: Int,
        organisationRating: Int,
        relevanceRating: Int,
        comment: String
    ): Result<String> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[uid] ?: error("User profile not found.")
            check(user.accountType == AccountType.STUDENT) { "Only students can submit feedback." }

            val event = dataSource.events[eventId] ?: error("Event not found.")
            val now = System.currentTimeMillis()
            val isCompleted = event.approvalStatus == EventApprovalStatus.COMPLETED ||
                (event.endAt > 1_000_000_000_000L && event.endAt <= now)
            check(isCompleted) { "Feedback can only be submitted after the event completes." }

            val reg = dataSource.registrations[uid]?.get(eventId)
            check(reg != null && reg.attended) {
                "Only verified attendees can submit event feedback."
            }

            require(overallRating in 1..5 && organisationRating in 1..5 && relevanceRating in 1..5) {
                "Ratings must be between 1 and 5."
            }

            val feedbackId = "${eventId}_$uid"
            check(!dataSource.feedbacks.containsKey(feedbackId)) {
                "You have already submitted feedback for this event."
            }

            dataSource.feedbacks[feedbackId] = EventFeedback(
                id = feedbackId,
                eventId = eventId,
                studentId = uid,
                studentName = user.name,
                overallRating = overallRating,
                organisationRating = organisationRating,
                relevanceRating = relevanceRating,
                comment = comment.trim(),
                createdAt = now
            )
            feedbackId
        }
    }

    override suspend fun getFeedbackForEvent(eventId: String): Result<List<EventFeedback>> = runCatching {
        synchronized(dataSource.lock) {
            dataSource.currentUserId ?: error("No authenticated user.")
            dataSource.feedbacks.values
                .filter { it.eventId == eventId && !it.isHidden }
                .sortedByDescending { it.createdAt }
        }
    }

    override suspend fun getFeedbackSummary(eventId: String): Result<FeedbackSummary> = runCatching {
        synchronized(dataSource.lock) {
            val items = dataSource.feedbacks.values.filter { it.eventId == eventId && !it.isHidden }
            if (items.isEmpty()) FeedbackSummary() else FeedbackSummary(
                totalResponses = items.size,
                averageOverall = items.map { it.overallRating }.average(),
                averageOrganisation = items.map { it.organisationRating }.average(),
                averageRelevance = items.map { it.relevanceRating }.average()
            )
        }
    }

    override suspend fun hasUserSubmittedFeedback(eventId: String): Result<Boolean> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: return@runCatching false
            dataSource.feedbacks.containsKey("${eventId}_$uid")
        }
    }

    override suspend fun reportFeedback(feedbackId: String, reason: String): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            dataSource.currentUserId ?: error("No authenticated user.")
            val fb = dataSource.feedbacks[feedbackId] ?: error("Feedback not found.")
            dataSource.feedbacks[feedbackId] = fb.copy(isReported = true, reportReason = reason.trim())
        }
    }

    override suspend fun getReportedFeedback(): Result<List<EventFeedback>> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[uid] ?: error("User not found.")
            check(user.accountType == AccountType.UNIVERSITY_ADMIN) {
                "Only University Admins can view reported feedback."
            }
            dataSource.feedbacks.values.filter { it.isReported }
        }
    }

    override suspend fun moderateFeedback(feedbackId: String, hide: Boolean): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[uid] ?: error("User not found.")
            check(user.accountType == AccountType.UNIVERSITY_ADMIN) {
                "Only University Admins can moderate feedback."
            }
            val fb = dataSource.feedbacks[feedbackId] ?: error("Feedback not found.")
            dataSource.feedbacks[feedbackId] = fb.copy(isHidden = hide, isReported = false)
        }
    }
}
