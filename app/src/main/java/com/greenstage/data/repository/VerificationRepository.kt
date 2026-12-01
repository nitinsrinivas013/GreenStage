package com.greenstage.data.repository

import android.net.Uri
import com.greenstage.data.model.OrganiserVerificationRequest
import com.greenstage.data.model.UniversityStats

interface VerificationRepository {
    suspend fun submitVerificationRequest(
        request: OrganiserVerificationRequest,
        supportingDocumentUri: Uri? = null
    ): Result<OrganiserVerificationRequest>

    suspend fun getMyVerificationRequest(): Result<OrganiserVerificationRequest?>

    suspend fun getAllVerificationRequests(): Result<List<OrganiserVerificationRequest>>

    suspend fun approveOrganiser(organiserUid: String, notes: String? = null): Result<Unit>

    suspend fun rejectOrganiser(organiserUid: String, reason: String): Result<Unit>

    suspend fun suspendOrganiser(organiserUid: String, reason: String): Result<Unit>

    suspend fun reinstateOrganiser(organiserUid: String, notes: String? = null): Result<Unit>

    suspend fun getUniversityStats(): Result<UniversityStats>
}
