package com.greenstage.data.model

enum class VerificationStatus {
    PENDING,
    VERIFIED,
    REJECTED,
    SUSPENDED
}

data class User(
    val id: String,
    val name: String,
    val email: String,
    val accountType: AccountType,
    val interests: List<String>,
    val createdAt: Long,
    val updatedAt: Long,
    val verificationStatus: VerificationStatus = VerificationStatus.PENDING,
    val department: String = "",
    val academicYear: String = "",
    val onboardingCompleted: Boolean = false,
    val personalisedRecommendationsEnabled: Boolean = true,
    val recommendationNotificationsEnabled: Boolean = true,
    val eventRemindersEnabled: Boolean = true,
    val followedOrganisationIds: List<String> = emptyList(),
    val dismissedEventIds: List<String> = emptyList(),
    val interestedEventIds: List<String> = emptyList(),
    val fcmToken: String? = null
)
