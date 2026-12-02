package com.greenstage.data.model

enum class EventApprovalStatus(val label: String) {
    DRAFT("Draft"),
    SUBMITTED("Submitted"),
    UNDER_REVIEW("Under Review"),
    APPROVED("Approved"),
    PUBLISHED("Published"),
    REJECTED("Rejected"),
    NEEDS_CHANGES("Needs Changes"),
    CANCELLED("Cancelled"),
    COMPLETED("Completed")
}

data class Event(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val venue: String,
    val startAt: Long,
    val endAt: Long,
    val imageUrl: String?,
    val communityId: String,
    val createdBy: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isPublished: Boolean,
    val approvalStatus: EventApprovalStatus = if (isPublished) EventApprovalStatus.PUBLISHED else EventApprovalStatus.DRAFT,
    val secondaryCategories: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val eventType: String = "Workshop",
    val targetAudience: String = "All Students",
    val department: String = "",
    val eligibleYears: List<String> = emptyList(),
    val capacity: Int? = null,
    val registrationDeadline: Long? = null,
    val buildingName: String? = null,
    val campusLocation: String? = null,
    val accessibilityInfo: String? = null,
    val isTeamEvent: Boolean = false,
    val minTeamSize: Int = 1,
    val maxTeamSize: Int = 4,
    val certificatesEnabled: Boolean = false,
    val moderationNotes: String? = null,
    val moderationFlags: List<String> = emptyList(),
    val aiSummary: String? = null,
    val aiSuggestedCategories: List<String> = emptyList(),
    val aiExtractedSkills: List<String> = emptyList(),
    val reviewedBy: String? = null,
    val reviewedAt: Long? = null,
    val viewCount: Long = 0L,
    val confirmedRegistrationCount: Long = 0L,
    val waitlistedRegistrationCount: Long = 0L,
    val isCancelled: Boolean = false,
    val eventDate: String? = null,
    val startTime: String? = null,
    val endTime: String? = null
) {
    fun isEffectivelyPublished(): Boolean =
        isPublished && !isCancelled &&
            (approvalStatus == EventApprovalStatus.PUBLISHED || approvalStatus == EventApprovalStatus.APPROVED || approvalStatus == EventApprovalStatus.COMPLETED)
}
