package com.greenstage.data.source.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.greenstage.data.model.AppNotification
import com.greenstage.data.model.NotificationType
import com.greenstage.data.repository.NotificationRepository
import com.greenstage.data.source.firebase.FirestoreMapper.toNotification
import com.greenstage.data.source.firebase.FirestoreMapper.toTimestamp
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirebaseNotificationRepository(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : NotificationRepository {

    private fun currentUid(): String =
        firebaseAuth.currentUser?.uid ?: error("No authenticated user.")

    override suspend fun createNotification(
        userId: String,
        eventId: String?,
        title: String,
        message: String,
        type: NotificationType,
        dedupKey: String?
    ): Result<Unit> = runCatching {
        val id = dedupKey ?: UUID.randomUUID().toString()
        val ref = firestore.collection("users").document(userId)
            .collection("notifications").document(id)
        if (dedupKey != null && ref.get().await().exists()) {
            return@runCatching
        }
        val data = mapOf(
            "userId" to userId,
            "eventId" to eventId,
            "title" to title,
            "message" to message,
            "type" to type.name,
            "createdAt" to System.currentTimeMillis().toTimestamp(),
            "isRead" to false
        )
        ref.set(data).await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getMyNotifications(): Result<List<AppNotification>> = runCatching {
        val uid = currentUid()
        val snapshot = firestore.collection("users").document(uid)
            .collection("notifications").get().await()
        snapshot.documents.mapNotNull { it.toNotification(it.id) }
            .sortedByDescending { it.createdAt }
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun markAsRead(notificationId: String): Result<Unit> = runCatching {
        val uid = currentUid()
        firestore.collection("users").document(uid)
            .collection("notifications").document(notificationId)
            .update("isRead", true).await()
        Unit
    }

    override suspend fun markAllAsRead(): Result<Unit> = runCatching {
        val uid = currentUid()
        val col = firestore.collection("users").document(uid).collection("notifications")
        val snap = col.whereEqualTo("isRead", false).get().await()
        val batch = firestore.batch()
        snap.documents.forEach { batch.update(it.reference, "isRead", true) }
        batch.commit().await()
        Unit
    }
}
