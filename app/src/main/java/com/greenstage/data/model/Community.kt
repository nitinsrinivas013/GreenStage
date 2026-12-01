package com.greenstage.data.model

enum class OrganisationType(val displayName: String) {
    DEPARTMENT("Department"),
    STUDENT_CLUB("Student Club"),
    TECHNICAL_SOCIETY("Technical Society"),
    CULTURAL_SOCIETY("Cultural Society"),
    UNIVERSITY_COMMITTEE("University Committee"),
    PLACEMENT_CELL("Placement Cell")
}

data class Community(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val createdBy: String,
    val createdAt: Long,
    val updatedAt: Long,
    val organisationType: OrganisationType = OrganisationType.STUDENT_CLUB,
    val department: String = "",
    val logoUrl: String? = null,
    val isVerified: Boolean = false,
    val verificationStatus: VerificationStatus = VerificationStatus.PENDING,
    val associatedOrganiserIds: List<String> = listOf(createdBy),
    val followerCount: Long = 0L
)
