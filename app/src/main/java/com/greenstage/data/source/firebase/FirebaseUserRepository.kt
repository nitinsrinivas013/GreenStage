package com.greenstage.data.source.firebase

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.greenstage.data.model.User
import com.greenstage.data.repository.UserRepository
import com.greenstage.data.source.firebase.FirestoreMapper.toTimestamp
import com.greenstage.data.source.firebase.FirestoreMapper.toUser
import kotlinx.coroutines.tasks.await

class FirebaseUserRepository(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    context: Context? = null
) : UserRepository {

    private val prefsCache = context?.let { StudentPreferencesCache(it) }

    private fun currentUid(): String {
        return firebaseAuth.currentUser?.uid
            ?: FirebaseAuth.getInstance().currentUser?.uid
            ?: error("No authenticated user.")
    }

    override suspend fun getCurrentUser(): Result<User> = runCatching {
        val uid = currentUid()
        val doc = firestore.collection("users").document(uid).get().await()
        val user = doc.toUser(uid) ?: error("User profile not found.")
        prefsCache?.mergeInto(user) ?: user
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun updateProfile(
        name: String,
        interests: List<String>
    ): Result<Unit> = runCatching {
        require(name.isNotBlank()) { "Name cannot be empty." }

        val uid = currentUid()
        val docRef = firestore.collection("users").document(uid)
        val doc = docRef.get().await()
        if (!doc.exists()) {
            error("User profile not found.")
        }

        val updates = mapOf(
            "name" to name.trim(),
            "interests" to interests.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
            "updatedAt" to System.currentTimeMillis().toTimestamp()
        )

        docRef.update(updates).await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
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
        val uid = currentUid()
        val cleanInterests = interests.map { it.trim() }.filter { it.isNotBlank() }.distinct()

        prefsCache?.savePreferences(
            uid = uid,
            department = department.trim(),
            academicYear = academicYear.trim(),
            onboardingCompleted = onboardingCompleted,
            personalisedRecommendationsEnabled = personalisedRecommendationsEnabled,
            recommendationNotificationsEnabled = recommendationNotificationsEnabled,
            eventRemindersEnabled = eventRemindersEnabled
        )

        val docRef = firestore.collection("users").document(uid)
        val fullUpdates = mapOf(
            "department" to department.trim(),
            "academicYear" to academicYear.trim(),
            "interests" to cleanInterests,
            "onboardingCompleted" to onboardingCompleted,
            "personalisedRecommendationsEnabled" to personalisedRecommendationsEnabled,
            "recommendationNotificationsEnabled" to recommendationNotificationsEnabled,
            "eventRemindersEnabled" to eventRemindersEnabled,
            "updatedAt" to System.currentTimeMillis().toTimestamp()
        )

        try {
            docRef.update(fullUpdates).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                // Fallback for projects where updated firestore.rules are not yet deployed:
                // legacy rules permit updating ['interests', 'updatedAt'].
                docRef.update(
                    mapOf(
                        "interests" to cleanInterests,
                        "updatedAt" to System.currentTimeMillis().toTimestamp()
                    )
                ).await()
            } else {
                throw e
            }
        }
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun recordRecommendationSignal(
        eventId: String,
        isInterested: Boolean
    ): Result<Unit> = runCatching {
        val uid = currentUid()
        prefsCache?.recordSignal(uid, eventId, isInterested)
        val docRef = firestore.collection("users").document(uid)
        val updates = if (isInterested) {
            mapOf(
                "interestedEventIds" to FieldValue.arrayUnion(eventId),
                "dismissedEventIds" to FieldValue.arrayRemove(eventId),
                "updatedAt" to System.currentTimeMillis().toTimestamp()
            )
        } else {
            mapOf(
                "dismissedEventIds" to FieldValue.arrayUnion(eventId),
                "interestedEventIds" to FieldValue.arrayRemove(eventId),
                "updatedAt" to System.currentTimeMillis().toTimestamp()
            )
        }
        runCatching { docRef.update(updates).await() }
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun updateFcmToken(token: String): Result<Unit> = runCatching {
        val uid = firebaseAuth.currentUser?.uid ?: return@runCatching
        runCatching {
            firestore.collection("users").document(uid)
                .update(
                    mapOf(
                        "fcmToken" to token,
                        "updatedAt" to System.currentTimeMillis().toTimestamp()
                    )
                ).await()
        }
        Unit
    }

    override suspend fun updateIdCardMetadata(
        status: com.greenstage.data.model.IdCardStatus,
        uploadedAt: Long?,
        storageType: String?,
        imageReference: String?
    ): Result<Unit> = runCatching {
        val uid = currentUid()
        val safeStatus = when (status) {
            com.greenstage.data.model.IdCardStatus.UPLOADED -> "UPLOADED"
            else -> "NOT_UPLOADED"
        }
        val updates = mapOf(
            "idCardStatus" to safeStatus,
            "idCardUploadedAt" to uploadedAt?.toTimestamp(),
            "idCardStorageType" to storageType,
            "idCardImageReference" to imageReference,
            "updatedAt" to System.currentTimeMillis().toTimestamp()
        )
        firestore.collection("users").document(uid).update(updates).await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }
}
