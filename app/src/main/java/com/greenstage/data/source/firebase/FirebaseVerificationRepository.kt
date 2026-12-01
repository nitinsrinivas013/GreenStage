package com.greenstage.data.source.firebase

import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.greenstage.data.model.AccountType
import com.greenstage.data.model.EventApprovalStatus
import com.greenstage.data.model.NotificationType
import com.greenstage.data.model.OrganiserVerificationRequest
import com.greenstage.data.model.ReportStatus
import com.greenstage.data.model.UniversityStats
import com.greenstage.data.model.VerificationStatus
import com.greenstage.data.repository.VerificationRepository
import com.greenstage.data.source.firebase.FirestoreMapper.toEvent
import com.greenstage.data.source.firebase.FirestoreMapper.toTimestamp
import com.greenstage.data.source.firebase.FirestoreMapper.toUser
import com.greenstage.data.source.firebase.FirestoreMapper.toVerificationRequest
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirebaseVerificationRepository(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val firebaseStorage: FirebaseStorage? = runCatching { FirebaseStorage.getInstance() }.getOrNull()
) : VerificationRepository {

    private fun currentUid(): String =
        firebaseAuth.currentUser?.uid ?: error("No authenticated user.")

    override suspend fun submitVerificationRequest(
        request: OrganiserVerificationRequest,
        supportingDocumentUri: Uri?
    ): Result<OrganiserVerificationRequest> = runCatching {
        val uid = currentUid()
        val user = firestore.collection("users").document(uid).get().await().toUser(uid)
            ?: error("User profile not found.")
        check(user.accountType == AccountType.ADMIN) {
            "Only organiser accounts can submit verification requests."
        }
        require(request.fullName.isNotBlank()) { "Full name is required." }
        require(request.universityEmail.isNotBlank() && request.universityEmail.contains("@")) {
            "Valid university email is required."
        }
        require(request.universityIdNumber.isNotBlank()) { "University ID number is required." }
        require(request.department.isNotBlank()) { "Department is required." }
        require(request.organisationName.isNotBlank()) { "Organisation name is required." }
        require(request.designation.isNotBlank()) { "Designation is required." }

        var docUrl = request.supportingDocumentUrl
        var docName = request.supportingDocumentName
        if (supportingDocumentUri != null && firebaseStorage != null) {
            val fileRef = firebaseStorage.reference
                .child("verification_docs/$uid/${System.currentTimeMillis()}_${supportingDocumentUri.lastPathSegment ?: "doc"}")
            runCatching {
                fileRef.putFile(supportingDocumentUri).await()
                docUrl = fileRef.downloadUrl.await().toString()
                docName = supportingDocumentUri.lastPathSegment ?: "supporting_document"
            }.onFailure {
                // Keep local reference name if Storage bucket is not provisioned yet
                docName = supportingDocumentUri.lastPathSegment ?: "selected_document"
            }
        }

        val now = System.currentTimeMillis()
        val data = hashMapOf<String, Any?>(
            "organiserUid" to uid,
            "communityId" to uid,
            "fullName" to request.fullName.trim(),
            "universityEmail" to request.universityEmail.trim(),
            "universityIdNumber" to request.universityIdNumber.trim(),
            "department" to request.department.trim(),
            "organisationName" to request.organisationName.trim(),
            "organisationType" to request.organisationType.name,
            "designation" to request.designation.trim(),
            "facultyCoordinatorName" to request.facultyCoordinatorName.trim(),
            "facultyCoordinatorEmail" to request.facultyCoordinatorEmail.trim(),
            "supportingDocumentUrl" to docUrl,
            "supportingDocumentName" to docName,
            "status" to VerificationStatus.PENDING.name,
            "adminNotes" to null,
            "reviewedBy" to null,
            "submittedAt" to now.toTimestamp(),
            "reviewedAt" to null
        )

        firestore.collection("organiser_verifications").document(uid).set(data).await()
        request.copy(
            id = uid,
            organiserUid = uid,
            communityId = uid,
            supportingDocumentUrl = docUrl,
            supportingDocumentName = docName,
            status = VerificationStatus.PENDING,
            submittedAt = now
        )
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getMyVerificationRequest(): Result<OrganiserVerificationRequest?> = runCatching {
        val uid = currentUid()
        val doc = firestore.collection("organiser_verifications").document(uid).get().await()
        doc.toVerificationRequest(uid)
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getAllVerificationRequests(): Result<List<OrganiserVerificationRequest>> = runCatching {
        requireUniversityAdmin()
        val snapshot = firestore.collection("organiser_verifications").get().await()
        snapshot.documents.mapNotNull { it.toVerificationRequest(it.id) }
            .sortedByDescending { it.submittedAt }
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun approveOrganiser(organiserUid: String, notes: String?): Result<Unit> =
        updateStatus(organiserUid, VerificationStatus.VERIFIED, notes)

    override suspend fun rejectOrganiser(organiserUid: String, reason: String): Result<Unit> = runCatching {
        require(reason.isNotBlank()) { "Please provide a reason for rejection." }
        updateStatus(organiserUid, VerificationStatus.REJECTED, reason).getOrThrow()
    }

    override suspend fun suspendOrganiser(organiserUid: String, reason: String): Result<Unit> = runCatching {
        require(reason.isNotBlank()) { "Please provide a reason for suspension." }
        updateStatus(organiserUid, VerificationStatus.SUSPENDED, reason).getOrThrow()
    }

    override suspend fun reinstateOrganiser(organiserUid: String, notes: String?): Result<Unit> =
        updateStatus(organiserUid, VerificationStatus.VERIFIED, notes ?: "Reinstated by University Admin.")

    override suspend fun getUniversityStats(): Result<UniversityStats> = runCatching {
        requireUniversityAdmin()
        val eventsSnap = firestore.collection("events").get().await()
        val events = eventsSnap.documents.mapNotNull { it.toEvent(it.id) }
        val verificationsSnap = firestore.collection("organiser_verifications").get().await()
        val verifications = verificationsSnap.documents.mapNotNull { it.toVerificationRequest(it.id) }
        val reportsSnap = firestore.collection("moderation_reports").get().await()
        val openReports = reportsSnap.documents.count {
            val s = it.getString("status")
            s == ReportStatus.OPEN.name || s == ReportStatus.UNDER_REVIEW.name
        }
        val totalRegs = runCatching {
            firestore.collectionGroup("registrations").count().get(AggregateSource.SERVER).await().count
        }.getOrDefault(0L)

        UniversityStats(
            totalEvents = events.size,
            publishedEvents = events.count { it.isPublished && !it.isCancelled },
            pendingEventApprovals = events.count {
                it.approvalStatus == EventApprovalStatus.SUBMITTED ||
                    it.approvalStatus == EventApprovalStatus.UNDER_REVIEW
            },
            pendingOrganiserVerifications = verifications.count { it.status == VerificationStatus.PENDING },
            verifiedOrganisers = verifications.count { it.status == VerificationStatus.VERIFIED },
            openModerationReports = openReports,
            totalRegistrations = totalRegs
        )
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    private suspend fun updateStatus(
        organiserUid: String,
        status: VerificationStatus,
        notes: String?
    ): Result<Unit> = runCatching {
        val adminUid = requireUniversityAdmin()
        val now = System.currentTimeMillis()
        val batch = firestore.batch()

        val verRef = firestore.collection("organiser_verifications").document(organiserUid)
        val userRef = firestore.collection("users").document(organiserUid)
        val commRef = firestore.collection("communities").document(organiserUid)
        val notifRef = userRef.collection("notifications").document(UUID.randomUUID().toString())

        batch.update(
            verRef,
            mapOf(
                "status" to status.name,
                "adminNotes" to notes?.takeIf { it.isNotBlank() },
                "reviewedBy" to adminUid,
                "reviewedAt" to now.toTimestamp()
            )
        )
        batch.update(
            userRef,
            mapOf(
                "verificationStatus" to status.name.lowercase(),
                "updatedAt" to now.toTimestamp()
            )
        )
        batch.update(
            commRef,
            mapOf(
                "isVerified" to (status == VerificationStatus.VERIFIED),
                "verificationStatus" to status.name.lowercase(),
                "updatedAt" to now.toTimestamp()
            )
        )
        batch.set(
            notifRef,
            mapOf(
                "userId" to organiserUid,
                "eventId" to null,
                "title" to "Organiser Status: ${status.name}",
                "message" to (notes?.takeIf { it.isNotBlank() } ?: "Your verification status is now ${status.name}."),
                "type" to NotificationType.ORGANISER_VERIFICATION.name,
                "createdAt" to now.toTimestamp(),
                "isRead" to false
            )
        )
        batch.commit().await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    private suspend fun requireUniversityAdmin(): String {
        val uid = currentUid()
        val user = firestore.collection("users").document(uid).get().await().toUser(uid)
        check(user?.accountType == AccountType.UNIVERSITY_ADMIN) {
            "This action requires a University Admin account."
        }
        return uid
    }
}
