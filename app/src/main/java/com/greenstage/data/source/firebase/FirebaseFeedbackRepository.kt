package com.greenstage.data.source.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.greenstage.data.model.AccountType
import com.greenstage.data.model.EventFeedback
import com.greenstage.data.model.FeedbackSummary
import com.greenstage.data.repository.FeedbackRepository
import com.greenstage.data.source.firebase.FirestoreMapper.toEvent
import com.greenstage.data.source.firebase.FirestoreMapper.toFeedback
import com.greenstage.data.source.firebase.FirestoreMapper.toTimestamp
import com.greenstage.data.source.firebase.FirestoreMapper.toUser
import kotlinx.coroutines.tasks.await

class FirebaseFeedbackRepository(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : FeedbackRepository {

    private fun currentUid(): String =
        firebaseAuth.currentUser?.uid ?: error("No authenticated user.")

    override suspend fun submitFeedback(
        eventId: String,
        overallRating: Int,
        organisationRating: Int,
        relevanceRating: Int,
        comment: String
    ): Result<String> = runCatching {
        val uid = currentUid()
        val user = firestore.collection("users").document(uid).get().await().toUser(uid)
            ?: error("User profile not found.")
        check(user.accountType == AccountType.STUDENT) { "Only students can submit feedback." }

        val event = firestore.collection("events").document(eventId).get().await().toEvent(eventId)
            ?: error("Event not found.")
        val now = System.currentTimeMillis()
        check(event.endAt <= now) { "Feedback can only be submitted after the event completes." }

        val regDoc = firestore.collection("users").document(uid)
            .collection("registrations").document(eventId).get().await()
        check(regDoc.exists() && regDoc.getBoolean("attended") == true) {
            "Only verified attendees can submit feedback."
        }
        require(overallRating in 1..5 && organisationRating in 1..5 && relevanceRating in 1..5) {
            "Ratings must be between 1 and 5."
        }

        val feedbackId = "${eventId}_$uid"
        val data = mapOf(
            "eventId" to eventId,
            "studentId" to uid,
            "studentName" to user.name,
            "overallRating" to overallRating,
            "organisationRating" to organisationRating,
            "relevanceRating" to relevanceRating,
            "comment" to comment.trim(),
            "isReported" to false,
            "isHidden" to false,
            "createdAt" to now.toTimestamp()
        )
        firestore.collection("event_feedback").document(feedbackId).set(data).await()
        feedbackId
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getFeedbackForEvent(eventId: String): Result<List<EventFeedback>> = runCatching {
        currentUid()
        val snapshot = firestore.collection("event_feedback")
            .whereEqualTo("eventId", eventId)
            .get()
            .await()
        snapshot.documents.mapNotNull { it.toFeedback(it.id) }
            .filter { !it.isHidden }
            .sortedByDescending { it.createdAt }
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getFeedbackSummary(eventId: String): Result<FeedbackSummary> = runCatching {
        val list = getFeedbackForEvent(eventId).getOrThrow()
        if (list.isEmpty()) FeedbackSummary() else FeedbackSummary(
            totalResponses = list.size,
            averageOverall = list.map { it.overallRating }.average(),
            averageOrganisation = list.map { it.organisationRating }.average(),
            averageRelevance = list.map { it.relevanceRating }.average()
        )
    }

    override suspend fun hasUserSubmittedFeedback(eventId: String): Result<Boolean> = runCatching {
        val uid = currentUid()
        firestore.collection("event_feedback").document("${eventId}_$uid").get().await().exists()
    }

    override suspend fun reportFeedback(feedbackId: String, reason: String): Result<Unit> = runCatching {
        currentUid()
        firestore.collection("event_feedback").document(feedbackId)
            .update(mapOf("isReported" to true, "reportReason" to reason.trim())).await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getReportedFeedback(): Result<List<EventFeedback>> = runCatching {
        val uid = currentUid()
        val user = firestore.collection("users").document(uid).get().await().toUser(uid)
        check(user?.accountType == AccountType.UNIVERSITY_ADMIN) {
            "Only University Admins can view reported feedback."
        }
        val snapshot = firestore.collection("event_feedback")
            .whereEqualTo("isReported", true)
            .get()
            .await()
        snapshot.documents.mapNotNull { it.toFeedback(it.id) }
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun moderateFeedback(feedbackId: String, hide: Boolean): Result<Unit> = runCatching {
        val uid = currentUid()
        val user = firestore.collection("users").document(uid).get().await().toUser(uid)
        check(user?.accountType == AccountType.UNIVERSITY_ADMIN) {
            "Only University Admins can moderate feedback."
        }
        firestore.collection("event_feedback").document(feedbackId)
            .update(mapOf("isHidden" to hide, "isReported" to false)).await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }
}
