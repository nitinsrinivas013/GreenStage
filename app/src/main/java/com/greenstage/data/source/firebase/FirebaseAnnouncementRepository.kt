package com.greenstage.data.source.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.greenstage.data.model.AccountType
import com.greenstage.data.model.AnnouncementPriority
import com.greenstage.data.model.AnnouncementTarget
import com.greenstage.data.model.CampusAnnouncement
import com.greenstage.data.repository.AnnouncementRepository
import com.greenstage.data.source.firebase.FirestoreMapper.toAnnouncement
import com.greenstage.data.source.firebase.FirestoreMapper.toTimestamp
import com.greenstage.data.source.firebase.FirestoreMapper.toUser
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirebaseAnnouncementRepository(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : AnnouncementRepository {

    private fun currentUid(): String =
        firebaseAuth.currentUser?.uid ?: error("No authenticated user.")

    override suspend fun createAnnouncement(
        title: String,
        description: String,
        category: String,
        priority: AnnouncementPriority,
        expiresAt: Long,
        targetAudience: AnnouncementTarget,
        targetValue: String
    ): Result<CampusAnnouncement> = runCatching {
        val uid = currentUid()
        val user = firestore.collection("users").document(uid).get().await().toUser(uid)
        check(user?.accountType == AccountType.UNIVERSITY_ADMIN) {
            "Only University Admins can publish campus announcements."
        }
        require(title.isNotBlank()) { "Announcement title cannot be empty." }
        require(description.isNotBlank()) { "Announcement description cannot be empty." }

        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val cleanCategory = category.trim().ifBlank { "Campus Notice" }
        val data = mapOf(
            "title" to title.trim(),
            "description" to description.trim(),
            "category" to cleanCategory,
            "priority" to priority.name,
            "publishedAt" to now.toTimestamp(),
            "expiresAt" to expiresAt.toTimestamp(),
            "targetAudience" to targetAudience.name,
            "targetValue" to targetValue.trim(),
            "createdBy" to uid
        )
        firestore.collection("announcements").document(id).set(data).await()
        CampusAnnouncement(
            id = id,
            title = title.trim(),
            description = description.trim(),
            category = cleanCategory,
            priority = priority,
            publishedAt = now,
            expiresAt = expiresAt,
            targetAudience = targetAudience,
            targetValue = targetValue.trim(),
            createdBy = uid
        )
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getActiveAnnouncements(
        department: String,
        academicYear: String
    ): Result<List<CampusAnnouncement>> = runCatching {
        val now = System.currentTimeMillis()
        val snapshot = firestore.collection("announcements").get().await()
        snapshot.documents.mapNotNull { it.toAnnouncement(it.id) }
            .filter { it.expiresAt > now }
            .filter { ann ->
                when (ann.targetAudience) {
                    AnnouncementTarget.ENTIRE_UNIVERSITY -> true
                    AnnouncementTarget.DEPARTMENT ->
                        department.isBlank() || ann.targetValue.equals(department, ignoreCase = true)
                    AnnouncementTarget.ACADEMIC_YEAR ->
                        academicYear.isBlank() || ann.targetValue.equals(academicYear, ignoreCase = true)
                    AnnouncementTarget.STUDENT_GROUP -> true
                }
            }
            .sortedByDescending { it.publishedAt }
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getAllAnnouncements(): Result<List<CampusAnnouncement>> = runCatching {
        val snapshot = firestore.collection("announcements").get().await()
        snapshot.documents.mapNotNull { it.toAnnouncement(it.id) }
            .sortedByDescending { it.publishedAt }
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun deleteAnnouncement(announcementId: String): Result<Unit> = runCatching {
        val uid = currentUid()
        val user = firestore.collection("users").document(uid).get().await().toUser(uid)
        check(user?.accountType == AccountType.UNIVERSITY_ADMIN) {
            "Only University Admins can delete announcements."
        }
        firestore.collection("announcements").document(announcementId).delete().await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }
}
