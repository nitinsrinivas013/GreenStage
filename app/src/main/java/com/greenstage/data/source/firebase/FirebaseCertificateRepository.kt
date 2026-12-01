package com.greenstage.data.source.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.greenstage.data.model.AccountType
import com.greenstage.data.model.EventCertificate
import com.greenstage.data.repository.CertificateRepository
import com.greenstage.data.source.firebase.FirestoreMapper.toCertificate
import com.greenstage.data.source.firebase.FirestoreMapper.toEvent
import com.greenstage.data.source.firebase.FirestoreMapper.toTimestamp
import com.greenstage.data.source.firebase.FirestoreMapper.toUser
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirebaseCertificateRepository(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : CertificateRepository {

    private fun currentUid(): String =
        firebaseAuth.currentUser?.uid ?: error("No authenticated user.")

    override suspend fun issueCertificate(eventId: String, studentId: String): Result<EventCertificate> = runCatching {
        val adminId = currentUid()
        val admin = firestore.collection("users").document(adminId).get().await().toUser(adminId)
        val event = firestore.collection("events").document(eventId).get().await().toEvent(eventId)
            ?: error("Event not found.")
        check(admin?.accountType == AccountType.ADMIN && event.createdBy == adminId) {
            "Only the authorised event organiser can issue certificates."
        }
        check(event.certificatesEnabled) { "Certificates are not enabled for this event." }

        val regDoc = firestore.collection("users").document(studentId)
            .collection("registrations").document(eventId).get().await()
        check(regDoc.exists() && regDoc.getBoolean("attended") == true) {
            "Cannot issue a certificate to a student who did not attend."
        }

        val certId = "${eventId}_$studentId"
        val existing = firestore.collection("certificates").document(certId).get().await()
        existing.toCertificate(certId)?.let { return@runCatching it }

        val studentName = regDoc.getString("studentName") ?: "Student"
        val commDoc = firestore.collection("communities").document(event.communityId).get().await()
        val orgName = commDoc.getString("name") ?: "Campus Organisation"
        val now = System.currentTimeMillis()
        val code = "GS-${UUID.randomUUID().toString().take(8).uppercase()}"

        val data = mapOf(
            "eventId" to eventId,
            "eventTitle" to event.title,
            "organisationName" to orgName,
            "studentId" to studentId,
            "studentName" to studentName,
            "certificateCode" to code,
            "issuedAt" to now.toTimestamp(),
            "issuedBy" to adminId,
            "eventDate" to event.startAt.toTimestamp()
        )
        firestore.collection("certificates").document(certId).set(data).await()
        EventCertificate(
            id = certId,
            eventId = eventId,
            eventTitle = event.title,
            organisationName = orgName,
            studentId = studentId,
            studentName = studentName,
            certificateCode = code,
            issuedAt = now,
            issuedBy = adminId,
            eventDate = event.startAt
        )
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun issueCertificatesToAllAttendees(eventId: String): Result<Int> = runCatching {
        val adminId = currentUid()
        val regsSnap = firestore.collectionGroup("registrations")
            .whereEqualTo("eventId", eventId)
            .whereEqualTo("communityId", adminId)
            .whereEqualTo("attended", true)
            .get()
            .await()

        var issuedCount = 0
        for (doc in regsSnap.documents) {
            val studentUid = doc.reference.parent.parent?.id ?: continue
            if (issueCertificate(eventId, studentUid).isSuccess) {
                issuedCount++
            }
        }
        issuedCount
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getCertificatesForCurrentStudent(): Result<List<EventCertificate>> = runCatching {
        val uid = currentUid()
        val snapshot = firestore.collection("certificates")
            .whereEqualTo("studentId", uid)
            .get()
            .await()
        snapshot.documents.mapNotNull { it.toCertificate(it.id) }.sortedByDescending { it.issuedAt }
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getCertificatesForEvent(eventId: String): Result<List<EventCertificate>> = runCatching {
        currentUid()
        val snapshot = firestore.collection("certificates")
            .whereEqualTo("eventId", eventId)
            .get()
            .await()
        snapshot.documents.mapNotNull { it.toCertificate(it.id) }
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getStudentCertificateForEvent(eventId: String): Result<EventCertificate?> = runCatching {
        val uid = currentUid()
        val doc = firestore.collection("certificates").document("${eventId}_$uid").get().await()
        doc.toCertificate(doc.id)
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }
}
