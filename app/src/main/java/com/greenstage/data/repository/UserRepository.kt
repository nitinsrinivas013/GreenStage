package com.greenstage.data.repository

import com.greenstage.data.model.IdCardStatus
import com.greenstage.data.model.User

interface UserRepository {

    suspend fun getCurrentUser(): Result<User>

    suspend fun updateProfile(
        name: String,
        interests: List<String>
    ): Result<Unit>

    suspend fun updateStudentPreferences(
        department: String,
        academicYear: String,
        interests: List<String>,
        onboardingCompleted: Boolean,
        personalisedRecommendationsEnabled: Boolean,
        recommendationNotificationsEnabled: Boolean,
        eventRemindersEnabled: Boolean
    ): Result<Unit>

    suspend fun recordRecommendationSignal(
        eventId: String,
        isInterested: Boolean
    ): Result<Unit>

    suspend fun updateFcmToken(token: String): Result<Unit>

    suspend fun updateIdCardMetadata(
        status: IdCardStatus,
        uploadedAt: Long?,
        storageType: String?,
        imageReference: String?
    ): Result<Unit>
}
