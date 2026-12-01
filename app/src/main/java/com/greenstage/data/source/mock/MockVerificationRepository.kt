package com.greenstage.data.source.mock

import android.net.Uri
import com.greenstage.data.model.AccountType
import com.greenstage.data.model.AppNotification
import com.greenstage.data.model.EventApprovalStatus
import com.greenstage.data.model.NotificationType
import com.greenstage.data.model.OrganiserVerificationRequest
import com.greenstage.data.model.ReportStatus
import com.greenstage.data.model.UniversityStats
import com.greenstage.data.model.VerificationStatus
import com.greenstage.data.repository.AuthState
import com.greenstage.data.repository.VerificationRepository
import java.util.UUID

internal class MockVerificationRepository(
    private val dataSource: MockDataSource
) : VerificationRepository {

    override suspend fun submitVerificationRequest(
        request: OrganiserVerificationRequest,
        supportingDocumentUri: Uri?
    ): Result<OrganiserVerificationRequest> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[uid] ?: error("User profile not found.")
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

            val now = System.currentTimeMillis()
            val stored = request.copy(
                id = uid,
                organiserUid = uid,
                communityId = uid,
                status = VerificationStatus.PENDING,
                supportingDocumentUrl = supportingDocumentUri?.toString() ?: request.supportingDocumentUrl,
                supportingDocumentName = supportingDocumentUri?.lastPathSegment ?: request.supportingDocumentName,
                submittedAt = now,
                reviewedAt = null,
                reviewedBy = null
            )
            dataSource.verificationRequests[uid] = stored
            val updatedUser = user.copy(
                verificationStatus = VerificationStatus.PENDING,
                department = request.department.trim(),
                updatedAt = now
            )
            dataSource.users[uid] = updatedUser
            dataSource.communities[uid]?.let { comm ->
                dataSource.communities[uid] = comm.copy(
                    name = request.organisationName.trim(),
                    organisationType = request.organisationType,
                    department = request.department.trim(),
                    isVerified = false,
                    verificationStatus = VerificationStatus.PENDING,
                    updatedAt = now
                )
            }
            dataSource.authState.value = AuthState.Authenticated(updatedUser)
            stored
        }
    }

    override suspend fun getMyVerificationRequest(): Result<OrganiserVerificationRequest?> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            dataSource.verificationRequests[uid]
        }
    }

    override suspend fun getAllVerificationRequests(): Result<List<OrganiserVerificationRequest>> = runCatching {
        synchronized(dataSource.lock) {
            requireUniversityAdmin()
            dataSource.verificationRequests.values.sortedByDescending { it.submittedAt }
        }
    }

    override suspend fun approveOrganiser(organiserUid: String, notes: String?): Result<Unit> = runCatching {
        updateOrganiserStatus(organiserUid, VerificationStatus.VERIFIED, notes)
    }

    override suspend fun rejectOrganiser(organiserUid: String, reason: String): Result<Unit> = runCatching {
        require(reason.isNotBlank()) { "Please provide a reason for rejection." }
        updateOrganiserStatus(organiserUid, VerificationStatus.REJECTED, reason)
    }

    override suspend fun suspendOrganiser(organiserUid: String, reason: String): Result<Unit> = runCatching {
        require(reason.isNotBlank()) { "Please provide a reason for suspension." }
        updateOrganiserStatus(organiserUid, VerificationStatus.SUSPENDED, reason)
    }

    override suspend fun reinstateOrganiser(organiserUid: String, notes: String?): Result<Unit> = runCatching {
        updateOrganiserStatus(organiserUid, VerificationStatus.VERIFIED, notes ?: "Reinstated by University Admin.")
    }

    override suspend fun getUniversityStats(): Result<UniversityStats> = runCatching {
        synchronized(dataSource.lock) {
            requireUniversityAdmin()
            val allEvents = dataSource.events.values
            UniversityStats(
                totalEvents = allEvents.size,
                publishedEvents = allEvents.count { it.isPublished && !it.isCancelled },
                pendingEventApprovals = allEvents.count {
                    it.approvalStatus == EventApprovalStatus.SUBMITTED ||
                        it.approvalStatus == EventApprovalStatus.UNDER_REVIEW
                },
                pendingOrganiserVerifications = dataSource.verificationRequests.values.count {
                    it.status == VerificationStatus.PENDING
                },
                verifiedOrganisers = dataSource.verificationRequests.values.count {
                    it.status == VerificationStatus.VERIFIED
                },
                openModerationReports = dataSource.moderationReports.values.count {
                    it.status == ReportStatus.OPEN || it.status == ReportStatus.UNDER_REVIEW
                },
                totalRegistrations = dataSource.registrations.values.sumOf { it.size }.toLong()
            )
        }
    }

    private fun updateOrganiserStatus(organiserUid: String, status: VerificationStatus, notes: String?) {
        synchronized(dataSource.lock) {
            val adminUid = requireUniversityAdmin()
            val now = System.currentTimeMillis()
            val req = dataSource.verificationRequests[organiserUid]
                ?: error("Verification request not found for organiser.")

            dataSource.verificationRequests[organiserUid] = req.copy(
                status = status,
                adminNotes = notes?.takeIf { it.isNotBlank() },
                reviewedBy = adminUid,
                reviewedAt = now
            )

            dataSource.users[organiserUid]?.let { orgUser ->
                dataSource.users[organiserUid] = orgUser.copy(
                    verificationStatus = status,
                    updatedAt = now
                )
            }
            dataSource.communities[organiserUid]?.let { comm ->
                dataSource.communities[organiserUid] = comm.copy(
                    isVerified = status == VerificationStatus.VERIFIED,
                    verificationStatus = status,
                    updatedAt = now
                )
            }

            // If suspended, unpublish active events of that organiser
            if (status == VerificationStatus.SUSPENDED) {
                dataSource.events.entries
                    .filter { it.value.createdBy == organiserUid && it.value.isPublished }
                    .forEach { (id, ev) ->
                        dataSource.events[id] = ev.copy(isPublished = false, updatedAt = now)
                    }
            }

            val notifList = dataSource.notifications.getOrPut(organiserUid) { mutableListOf() }
            notifList.add(
                0,
                AppNotification(
                    id = UUID.randomUUID().toString(),
                    userId = organiserUid,
                    title = "Organiser Status: ${status.name}",
                    message = notes?.takeIf { it.isNotBlank() }
                        ?: "Your organiser verification status is now ${status.name}.",
                    type = NotificationType.ORGANISER_VERIFICATION,
                    createdAt = now
                )
            )
        }
    }

    private fun requireUniversityAdmin(): String {
        val uid = dataSource.currentUserId ?: error("No authenticated user.")
        val user = dataSource.users[uid] ?: error("User profile not found.")
        check(user.accountType == AccountType.UNIVERSITY_ADMIN) {
            "This action requires a University Admin account."
        }
        return uid
    }
}
