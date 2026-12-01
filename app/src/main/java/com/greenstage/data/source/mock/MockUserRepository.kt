package com.greenstage.data.source.mock

import com.greenstage.data.repository.AuthState
import com.greenstage.data.repository.UserRepository

internal class MockUserRepository(
    private val dataSource: MockDataSource
) : UserRepository {

    override suspend fun getCurrentUser() = runCatching {
        synchronized(dataSource.lock) {
            val userId = dataSource.currentUserId
                ?: error("No authenticated user.")

            dataSource.users[userId]
                ?: error("User profile not found.")
        }
    }

    override suspend fun updateProfile(
        name: String,
        interests: List<String>
    ) = runCatching {
        require(name.isNotBlank()) {
            "Name cannot be empty."
        }

        synchronized(dataSource.lock) {
            val userId = dataSource.currentUserId
                ?: error("No authenticated user.")

            val user = dataSource.users[userId]
                ?: error("User profile not found.")

            val updatedUser = user.copy(
                name = name.trim(),
                interests = interests
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct(),
                updatedAt = System.currentTimeMillis()
            )

            dataSource.users[userId] = updatedUser

            // Keep the observable authentication state in sync.
            dataSource.authState.value =
                AuthState.Authenticated(updatedUser)
        }
    }

    override suspend fun updateStudentPreferences(
        department: String,
        academicYear: String,
        interests: List<String>,
        onboardingCompleted: Boolean,
        personalisedRecommendationsEnabled: Boolean,
        recommendationNotificationsEnabled: Boolean,
        eventRemindersEnabled: Boolean
    ): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val userId = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[userId] ?: error("User profile not found.")

            val updatedUser = user.copy(
                department = department.trim(),
                academicYear = academicYear.trim(),
                interests = interests.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                onboardingCompleted = onboardingCompleted,
                personalisedRecommendationsEnabled = personalisedRecommendationsEnabled,
                recommendationNotificationsEnabled = recommendationNotificationsEnabled,
                eventRemindersEnabled = eventRemindersEnabled,
                updatedAt = System.currentTimeMillis()
            )

            dataSource.users[userId] = updatedUser
            dataSource.authState.value = AuthState.Authenticated(updatedUser)
        }
    }

    override suspend fun recordRecommendationSignal(
        eventId: String,
        isInterested: Boolean
    ): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val userId = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[userId] ?: error("User profile not found.")

            val updated = if (isInterested) {
                user.copy(
                    interestedEventIds = (user.interestedEventIds + eventId).distinct(),
                    dismissedEventIds = user.dismissedEventIds.filterNot { it == eventId },
                    updatedAt = System.currentTimeMillis()
                )
            } else {
                user.copy(
                    dismissedEventIds = (user.dismissedEventIds + eventId).distinct(),
                    interestedEventIds = user.interestedEventIds.filterNot { it == eventId },
                    updatedAt = System.currentTimeMillis()
                )
            }

            dataSource.users[userId] = updated
            dataSource.authState.value = AuthState.Authenticated(updated)
        }
    }

    override suspend fun updateFcmToken(token: String): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val userId = dataSource.currentUserId ?: return@runCatching
            val user = dataSource.users[userId] ?: return@runCatching
            dataSource.users[userId] = user.copy(fcmToken = token)
        }
    }

    override suspend fun updateIdCardMetadata(
        status: com.greenstage.data.model.IdCardStatus,
        uploadedAt: Long?,
        storageType: String?,
        imageReference: String?
    ): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val userId = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[userId] ?: error("User profile not found.")
            val updated = user.copy(
                idCardStatus = status,
                idCardUploadedAt = uploadedAt,
                idCardStorageType = storageType,
                idCardImageReference = imageReference,
                updatedAt = System.currentTimeMillis()
            )
            dataSource.users[userId] = updated
            dataSource.authState.value = AuthState.Authenticated(updated)
        }
    }
}
