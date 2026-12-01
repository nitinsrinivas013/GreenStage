package com.greenstage.data.model

data class OrganiserVerificationRequest(
    val id: String,
    val organiserUid: String,
    val communityId: String,
    val fullName: String,
    val universityEmail: String,
    val universityIdNumber: String,
    val department: String,
    val organisationName: String,
    val organisationType: OrganisationType = OrganisationType.STUDENT_CLUB,
    val designation: String,
    val facultyCoordinatorName: String = "",
    val facultyCoordinatorEmail: String = "",
    val supportingDocumentUrl: String? = null,
    val supportingDocumentName: String? = null,
    val status: VerificationStatus = VerificationStatus.PENDING,
    val adminNotes: String? = null,
    val reviewedBy: String? = null,
    val submittedAt: Long,
    val reviewedAt: Long? = null
)
