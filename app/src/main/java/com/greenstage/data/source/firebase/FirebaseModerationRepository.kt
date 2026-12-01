package com.greenstage.data.source.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.greenstage.data.model.AccountType
import com.greenstage.data.model.EventModerationReport
import com.greenstage.data.model.ReportReason
import com.greenstage.data.model.ReportStatus
import com.greenstage.data.repository.ModerationRepository
import com.greenstage.data.source.firebase.FirestoreMapper.toModerationReport
import com.greenstage.data.source.firebase.FirestoreMapper.toTimestamp
import com.greenstage.data.source.firebase.FirestoreMapper.toUser
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirebaseModerationRepository(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : ModerationRepository {

    private fun currentUid(): String =
        firebaseAuth.currentUser?.uid ?: error("No authenticated user.")

    override suspend fun reportEvent(
        eventId: String,
        reason: ReportReason,
        details: String
    ): Result<String> = runCatching {
        val uid = currentUid()
        require(details.isNotBlank()) { "Please describe your concern." }
        val user = firestore.collection("users").document(uid).get().await().toUser(uid)
            ?: error("User profile not found.")
        val eventDoc = firestore.collection("events").document(eventId).get().await()
        val eventTitle = eventDoc.getString("title") ?: error("Event not found.")

        val reportId = UUID.randomUUID().toString()
        val data = mapOf(
            "eventId" to eventId,
            "eventTitle" to eventTitle,
            "reportedBy" to uid,
            "reporterName" to user.name,
            "reason" to reason.name,
            "details" to details.trim(),
            "status" to ReportStatus.OPEN.name,
            "createdAt" to System.currentTimeMillis().toTimestamp()
        )
        firestore.collection("moderation_reports").document(reportId).set(data).await()
        reportId
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getAllReports(): Result<List<EventModerationReport>> = runCatching {
        val uid = currentUid()
        val user = firestore.collection("users").document(uid).get().await().toUser(uid)
        check(user?.accountType == AccountType.UNIVERSITY_ADMIN) {
            "Only University Admins can review moderation reports."
        }
        val snapshot = firestore.collection("moderation_reports").get().await()
        snapshot.documents.mapNotNull { it.toModerationReport(it.id) }
            .sortedByDescending { it.createdAt }
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun resolveReport(
        reportId: String,
        status: ReportStatus,
        resolutionNote: String
    ): Result<Unit> = runCatching {
        val uid = currentUid()
        val user = firestore.collection("users").document(uid).get().await().toUser(uid)
        check(user?.accountType == AccountType.UNIVERSITY_ADMIN) {
            "Only University Admins can resolve moderation reports."
        }
        firestore.collection("moderation_reports").document(reportId)
            .update(
                mapOf(
                    "status" to status.name,
                    "resolutionNote" to resolutionNote.trim(),
                    "resolvedAt" to System.currentTimeMillis().toTimestamp(),
                    "resolvedBy" to uid
                )
            ).await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }
}
