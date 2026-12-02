package com.greenstage.data.source.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.greenstage.data.model.CheckInResult
import com.greenstage.data.model.ParticipantInfo
import com.greenstage.data.model.Registration
import com.greenstage.data.model.RegistrationStatus
import com.greenstage.data.repository.RegistrationRepository
import com.greenstage.data.source.firebase.FirestoreMapper.toEpochMillis
import com.greenstage.data.source.firebase.FirestoreMapper.toOptionalEpochMillis
import com.greenstage.data.source.firebase.FirestoreMapper.toRegistration
import com.greenstage.data.source.firebase.FirestoreMapper.toTimestamp
import com.greenstage.qr.QrTicketGenerator
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirebaseRegistrationRepository(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : RegistrationRepository {

    private fun currentUid(): String {
        return firebaseAuth.currentUser?.uid
            ?: error("No authenticated user.")
    }

    private suspend fun verifyEventOwnership(eventId: String): String {
        val uid = currentUid()
        val event = firestore.collection("events")
            .document(eventId)
            .get(Source.SERVER)
            .await()

        require(event.exists()) { "Event does not exist." }
        require(
            event.getString("communityId") == uid &&
                event.getString("createdBy") == uid
        ) { "You do not own this event." }
        return uid
    }

    override suspend fun registerForEvent(eventId: String): Result<Unit> = runCatching {
        require(eventId.isNotBlank()) { "Event ID cannot be empty." }
        val uid = currentUid()
        val userRef = firestore.collection("users").document(uid)
        val eventRef = firestore.collection("events").document(eventId)
        val regRef = userRef.collection("registrations").document(eventId)

        firestore.runTransaction { transaction ->
            val user = transaction.get(userRef)
            val event = transaction.get(eventRef)
            val registration = transaction.get(regRef)

            require(user.exists()) { "Student profile does not exist." }
            require(user.getString("accountType") == "student") { "Only students can register for events." }
            require(event.exists()) { "Event does not exist." }
            require(event.getBoolean("isPublished") == true) { "Event is not published." }
            require(event.getBoolean("isCancelled") != true) { "Event has been cancelled." }

            val now = System.currentTimeMillis()
            val endAt = event.toOptionalEpochMillis("endAt")
            require(endAt == null || endAt > now) { "This event has already ended." }

            val deadline = event.toOptionalEpochMillis("registrationDeadline")
            require(deadline == null || now <= deadline) { "Registration deadline has passed." }

            require(!registration.exists()) { "You are already registered for this event." }

            val currentConfirmed = event.getLong("confirmedRegistrationCount") ?: 0L
            val currentWaitlisted = event.getLong("waitlistedRegistrationCount") ?: 0L
            val capacity = event.getLong("capacity")
            val isFull = capacity != null && currentConfirmed >= capacity
            val status = if (isFull) RegistrationStatus.WAITLISTED else RegistrationStatus.CONFIRMED
            val ticketToken = UUID.randomUUID().toString().replace("-", "").take(16).uppercase()

            val communityId = event.getString("communityId") ?: error("Invalid event community.")
            val studentName = user.getString("name") ?: error("Student name is missing.")
            val studentEmail = user.getString("email") ?: error("Student email is missing.")

            val regData = hashMapOf<String, Any?>(
                "eventId" to eventId,
                "communityId" to communityId,
                "studentName" to studentName,
                "studentEmail" to studentEmail,
                "registeredAt" to now.toTimestamp(),
                "status" to status.name,
                "ticketToken" to ticketToken,
                "attended" to false,
                "waitlistPosition" to if (isFull) (currentWaitlisted + 1).toInt() else null
            )
            transaction.set(regRef, regData)

            if (isFull) {
                transaction.update(eventRef, "waitlistedRegistrationCount", currentWaitlisted + 1L)
            } else {
                transaction.update(eventRef, "confirmedRegistrationCount", currentConfirmed + 1L)
            }
            Unit
        }.await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable), throwable)
    }

    override suspend fun cancelRegistration(eventId: String): Result<Unit> = runCatching {
        require(eventId.isNotBlank()) { "Event ID cannot be empty." }
        val uid = currentUid()
        val regRef = firestore.collection("users")
            .document(uid)
            .collection("registrations")
            .document(eventId)
        val eventRef = firestore.collection("events").document(eventId)

        firestore.runTransaction { transaction ->
            val reg = transaction.get(regRef)
            val event = transaction.get(eventRef)
            require(reg.exists()) { "You are not registered for this event." }

            val statusStr = reg.getString("status") ?: RegistrationStatus.CONFIRMED.name
            transaction.delete(regRef)

            if (event.exists()) {
                if (statusStr == RegistrationStatus.WAITLISTED.name) {
                    val currentWaitlisted = event.getLong("waitlistedRegistrationCount") ?: 0L
                    transaction.update(eventRef, "waitlistedRegistrationCount", maxOf(0L, currentWaitlisted - 1L))
                } else if (statusStr == RegistrationStatus.CONFIRMED.name) {
                    val currentConfirmed = event.getLong("confirmedRegistrationCount") ?: 0L
                    transaction.update(eventRef, "confirmedRegistrationCount", maxOf(0L, currentConfirmed - 1L))
                }
            }
            Unit
        }.await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable), throwable)
    }

    override suspend fun isRegistered(eventId: String): Result<Boolean> = runCatching {
        require(eventId.isNotBlank()) { "Event ID cannot be empty." }
        firestore.collection("users")
            .document(currentUid())
            .collection("registrations")
            .document(eventId)
            .get()
            .await()
            .exists()
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable), throwable)
    }

    override suspend fun getCurrentUserRegistrations(): Result<List<Registration>> = runCatching {
        val snapshot = firestore.collection("users")
            .document(currentUid())
            .collection("registrations")
            .get()
            .await()
        snapshot.documents.mapNotNull { it.toRegistration(it.id) }
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable), throwable)
    }

    override suspend fun getRegistrationCount(eventId: String): Result<Long> = runCatching {
        require(eventId.isNotBlank()) { "Event ID cannot be empty." }
        val adminUid = verifyEventOwnership(eventId)
        val snapshot = firestore
            .collectionGroup("registrations")
            .whereEqualTo("eventId", eventId)
            .whereEqualTo("communityId", adminUid)
            .count()
            .get(AggregateSource.SERVER)
            .await()
        snapshot.count
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable), throwable)
    }

    override suspend fun getEventParticipants(eventId: String): Result<List<ParticipantInfo>> = runCatching {
        require(eventId.isNotBlank()) { "Event ID cannot be empty." }
        val adminUid = verifyEventOwnership(eventId)

        val snapshot = firestore
            .collectionGroup("registrations")
            .whereEqualTo("eventId", eventId)
            .whereEqualTo("communityId", adminUid)
            .get(Source.SERVER)
            .await()

        snapshot.documents.map { doc ->
            val studentUid = doc.reference.parent.parent?.id ?: error("Invalid registration path.")
            val name = doc.getString("studentName") ?: error("Student name is missing.")
            val email = doc.getString("studentEmail") ?: error("Student email is missing.")
            val registeredAt = doc.toEpochMillis("registeredAt")
            val status = runCatching {
                RegistrationStatus.valueOf((doc.getString("status") ?: "CONFIRMED").uppercase())
            }.getOrDefault(RegistrationStatus.CONFIRMED)

            ParticipantInfo(
                userId = studentUid,
                name = name,
                email = email,
                registeredAt = registeredAt,
                status = status,
                ticketToken = doc.getString("ticketToken") ?: "",
                attended = doc.getBoolean("attended") ?: false,
                attendedAt = doc.toOptionalEpochMillis("attendedAt")
            )
        }.sortedByDescending { it.registeredAt }
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable), throwable)
    }

    override suspend fun getRegistrationForEvent(eventId: String): Result<Registration?> = runCatching {
        val doc = firestore.collection("users")
            .document(currentUid())
            .collection("registrations")
            .document(eventId)
            .get()
            .await()
        doc.toRegistration(eventId)
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable), throwable)
    }

    override suspend fun checkInWithTicket(
        eventId: String,
        ticketTokenOrPayload: String
    ): Result<CheckInResult> = runCatching {
        val adminUid = verifyEventOwnership(eventId)
        val parsed = QrTicketGenerator.parsePayload(ticketTokenOrPayload)
        val tokenToMatch = if (parsed != null) {
            if (parsed.eventId != eventId) {
                return@runCatching CheckInResult.InvalidTicket("Ticket belongs to a different event.")
            }
            parsed.ticketToken
        } else {
            ticketTokenOrPayload.trim().uppercase()
        }
        if (tokenToMatch.isBlank()) {
            return@runCatching CheckInResult.InvalidTicket("Invalid or empty QR ticket.")
        }

        // Try the 3-field indexed query first; if the 3-field composite index isn't built yet
        // (FAILED_PRECONDITION) or returns empty due to case differences, fall back to the 2-field
        // eventId + communityId query and match ticketToken cleanly in memory.
        val regDoc = try {
            val fastSnap = firestore.collectionGroup("registrations")
                .whereEqualTo("eventId", eventId)
                .whereEqualTo("communityId", adminUid)
                .whereEqualTo("ticketToken", tokenToMatch)
                .get(Source.SERVER)
                .await()
            fastSnap.documents.firstOrNull()
        } catch (e: FirebaseFirestoreException) {
            runCatching {
                android.util.Log.w("FirebaseRegRepo", "3-field checkIn query fallback code=${e.code}")
            }
            if (e.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION) {
                null
            } else {
                throw e
            }
        } ?: run {
            val fallbackSnap = firestore.collectionGroup("registrations")
                .whereEqualTo("eventId", eventId)
                .whereEqualTo("communityId", adminUid)
                .get(Source.SERVER)
                .await()
            fallbackSnap.documents.firstOrNull { doc ->
                (doc.getString("ticketToken") ?: "").equals(tokenToMatch, ignoreCase = true)
            }
        } ?: return@runCatching CheckInResult.InvalidTicket("Student is not registered or ticket was not found for this event.")

        val regRef = regDoc.reference
        firestore.runTransaction { tx ->
            val fresh = tx.get(regRef)
            val studentName = fresh.getString("studentName") ?: "Student"
            val statusStr = fresh.getString("status") ?: "CONFIRMED"
            if (statusStr == RegistrationStatus.CANCELLED.name) {
                return@runTransaction CheckInResult.CancelledTicket
            }
            if (statusStr == RegistrationStatus.WAITLISTED.name) {
                return@runTransaction CheckInResult.InvalidTicket("Student is currently on the waitlist.")
            }
            val alreadyAttended = fresh.getBoolean("attended") ?: false
            if (alreadyAttended) {
                return@runTransaction CheckInResult.AlreadyCheckedIn(
                    participantName = studentName,
                    checkedInAt = fresh.toOptionalEpochMillis("attendedAt") ?: System.currentTimeMillis()
                )
            }
            val now = System.currentTimeMillis()
            tx.update(
                regRef,
                mapOf(
                    "attended" to true,
                    "attendedAt" to now.toTimestamp(),
                    "checkedInBy" to adminUid
                )
            )
            CheckInResult.Success(participantName = studentName, checkedInAt = now)
        }.await()
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable), throwable)
    }

    override suspend fun getConfirmedRegistrationCountPublic(eventId: String): Result<Long> = runCatching {
        require(eventId.isNotBlank()) { "Event ID cannot be empty." }
        val doc = firestore.collection("events").document(eventId).get().await()
        doc.getLong("confirmedRegistrationCount") ?: 0L
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable), throwable)
    }

    override fun observeRegistrationForEvent(eventId: String): Flow<Registration?> = callbackFlow {
        val uid = firebaseAuth.currentUser?.uid ?: FirebaseAuth.getInstance().currentUser?.uid
        if (uid.isNullOrBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val listener = firestore.collection("users")
            .document(uid)
            .collection("registrations")
            .document(eventId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    runCatching {
                        android.util.Log.w("FirebaseRegRepo", "observeRegistrationForEvent error code=${error.code}")
                    }
                    return@addSnapshotListener
                }
                val reg = snapshot?.takeIf { it.exists() }?.let { doc ->
                    runCatching { doc.toRegistration(eventId) }.getOrNull()
                }
                trySend(reg)
            }
        awaitClose { listener.remove() }
    }

    override fun observeCurrentUserRegistrations(): Flow<List<Registration>> = callbackFlow {
        val uid = firebaseAuth.currentUser?.uid ?: FirebaseAuth.getInstance().currentUser?.uid
        if (uid.isNullOrBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = firestore.collection("users")
            .document(uid)
            .collection("registrations")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    runCatching {
                        android.util.Log.w("FirebaseRegRepo", "observeCurrentUserRegistrations error code=${error.code}")
                    }
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    runCatching { doc.toRegistration(doc.id) }.getOrNull()
                }?.sortedByDescending { it.registeredAt } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }
}
