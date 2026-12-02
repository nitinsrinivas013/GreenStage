package com.greenstage.data.source.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.greenstage.app.BuildConfig
import com.greenstage.data.model.AccountType
import com.greenstage.data.model.Event
import com.greenstage.data.model.EventApprovalStatus
import com.greenstage.data.model.NotificationType
import com.greenstage.data.model.VerificationStatus
import com.greenstage.data.repository.EventRepository
import com.greenstage.data.source.firebase.FirestoreMapper.toEvent
import com.greenstage.data.source.firebase.FirestoreMapper.toTimestamp
import com.greenstage.data.source.firebase.FirestoreMapper.toUser
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirebaseEventRepository(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val demoMode: Boolean = BuildConfig.DEMO_MODE
) : EventRepository {

    private fun currentUid(): String {
        return firebaseAuth.currentUser?.uid
            ?: FirebaseAuth.getInstance().currentUser?.uid
            ?: error("No authenticated user.")
    }

    override suspend fun createEvent(event: Event): Result<String> = runCatching {
        val uid = currentUid()
        require(event.title.isNotBlank()) { "Event title cannot be empty." }
        require(event.description.isNotBlank()) { "Event description cannot be empty." }
        require(event.category.isNotBlank()) { "Event category cannot be empty." }
        require(event.venue.isNotBlank()) { "Event venue cannot be empty." }
        require(event.endAt > event.startAt) { "Event end time must be after start time." }
        check(event.communityId == uid) { "Event must belong to your community." }
        check(event.createdBy == uid) { "Event creator does not match authenticated user." }

        val user = firestore.collection("users").document(uid).get().await().toUser(uid)
            ?: error("User profile not found.")
        check(user.verificationStatus != VerificationStatus.SUSPENDED) {
            "Suspended organisers cannot create events."
        }

        // In normal mode, client-created organiser events start as DRAFT or SUBMITTED and unpublished.
        // TEMPORARY PRESENTATION DEMO BYPASS — REMOVE BEFORE RELEASE
        // In Demo Mode, allow ONLY allowlisted demo organiser UIDs (or University Admins) to publish directly on creation.
        val allowDirectPublish = user.accountType == AccountType.UNIVERSITY_ADMIN ||
            com.greenstage.data.policy.DemoBypassConfig.isDemoOrganiserAllowlisted(uid, demoMode)
        val safeStatus = when {
            allowDirectPublish && event.approvalStatus == EventApprovalStatus.PUBLISHED -> EventApprovalStatus.PUBLISHED
            allowDirectPublish && event.approvalStatus == EventApprovalStatus.APPROVED -> EventApprovalStatus.APPROVED
            event.approvalStatus == EventApprovalStatus.SUBMITTED -> EventApprovalStatus.SUBMITTED
            else -> EventApprovalStatus.DRAFT
        }
        val safePublished = allowDirectPublish && event.isPublished &&
            (safeStatus == EventApprovalStatus.PUBLISHED || safeStatus == EventApprovalStatus.APPROVED)

        val derivedDate = event.eventDate ?: com.greenstage.data.model.EventScheduleHelper.extractLocalDate(event)?.let {
            com.greenstage.data.model.EventScheduleHelper.toEventDateString(it)
        }
        val derivedStart = event.startTime ?: com.greenstage.data.model.EventScheduleHelper.extractStartTime(event)?.let {
            com.greenstage.data.model.EventScheduleHelper.toTime24String(it)
        }
        val derivedEnd = event.endTime ?: com.greenstage.data.model.EventScheduleHelper.extractEndTime(event)?.let {
            com.greenstage.data.model.EventScheduleHelper.toTime24String(it)
        }

        val eventMap = hashMapOf<String, Any?>(
            "title" to event.title.trim(),
            "description" to event.description.trim(),
            "category" to event.category.trim(),
            "venue" to event.venue.trim(),
            "startAt" to event.startAt.toTimestamp(),
            "endAt" to event.endAt.toTimestamp(),
            "startDateTime" to event.startAt.toTimestamp(),
            "endDateTime" to event.endAt.toTimestamp(),
            "eventDate" to derivedDate,
            "startTime" to derivedStart,
            "endTime" to derivedEnd,
            "imageUrl" to event.imageUrl,
            "communityId" to event.communityId,
            "createdBy" to event.createdBy,
            "createdAt" to event.createdAt.toTimestamp(),
            "updatedAt" to event.updatedAt.toTimestamp(),
            "isPublished" to safePublished,
            "approvalStatus" to safeStatus.name,
            "secondaryCategories" to event.secondaryCategories,
            "tags" to event.tags,
            "eventType" to event.eventType,
            "targetAudience" to event.targetAudience,
            "department" to event.department,
            "eligibleYears" to event.eligibleYears,
            "capacity" to event.capacity,
            "registrationDeadline" to event.registrationDeadline?.toTimestamp(),
            "buildingName" to event.buildingName,
            "campusLocation" to event.campusLocation,
            "accessibilityInfo" to event.accessibilityInfo,
            "isTeamEvent" to event.isTeamEvent,
            "minTeamSize" to event.minTeamSize,
            "maxTeamSize" to event.maxTeamSize,
            "certificatesEnabled" to event.certificatesEnabled,
            "moderationNotes" to event.moderationNotes,
            "moderationFlags" to event.moderationFlags,
            "aiSummary" to event.aiSummary,
            "aiSuggestedCategories" to event.aiSuggestedCategories,
            "aiExtractedSkills" to event.aiExtractedSkills,
            "viewCount" to 0L,
            "confirmedRegistrationCount" to 0L,
            "waitlistedRegistrationCount" to 0L,
            "isCancelled" to false
        )

        firestore.collection("events").document(event.id).set(eventMap).await()
        event.id
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getPublishedEvents(): Result<List<Event>> = runCatching {
        val snapshot = firestore.collection("events")
            .whereEqualTo("isPublished", true)
            .get()
            .await()

        snapshot.documents.mapNotNull { it.toEvent(it.id) }
            .filter { !it.isCancelled }
            .sortedBy { it.startAt }
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getEvent(eventId: String): Result<Event> = runCatching {
        val uid = currentUid()
        val doc = firestore.collection("events").document(eventId).get().await()
        val event = doc.toEvent(eventId) ?: error("Event not found.")

        val user = firestore.collection("users").document(uid).get().await().toUser(uid)
        val isOwner = event.createdBy == uid
        val isUniversityAdmin = user?.accountType == AccountType.UNIVERSITY_ADMIN
        check(event.isPublished || isOwner || isUniversityAdmin) {
            "You cannot access this unpublished event."
        }
        event
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getOwnedCommunityEvents(): Result<List<Event>> = runCatching {
        val uid = currentUid()
        val snapshot = firestore.collection("events")
            .whereEqualTo("communityId", uid)
            .get()
            .await()

        snapshot.documents.mapNotNull { it.toEvent(it.id) }
            .sortedBy { it.startAt }
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun updateEvent(event: Event): Result<Unit> = runCatching {
        val uid = currentUid()
        val docRef = firestore.collection("events").document(event.id)
        val doc = docRef.get().await()
        val existing = doc.toEvent(event.id) ?: error("Event not found.")

        check(existing.createdBy == uid) { "You do not own this event." }
        check(event.communityId == uid) { "Event community cannot be changed." }

        val derivedDate = event.eventDate ?: com.greenstage.data.model.EventScheduleHelper.extractLocalDate(event)?.let {
            com.greenstage.data.model.EventScheduleHelper.toEventDateString(it)
        }
        val derivedStart = event.startTime ?: com.greenstage.data.model.EventScheduleHelper.extractStartTime(event)?.let {
            com.greenstage.data.model.EventScheduleHelper.toTime24String(it)
        }
        val derivedEnd = event.endTime ?: com.greenstage.data.model.EventScheduleHelper.extractEndTime(event)?.let {
            com.greenstage.data.model.EventScheduleHelper.toTime24String(it)
        }

        val updates = hashMapOf<String, Any?>(
            "title" to event.title.trim(),
            "description" to event.description.trim(),
            "category" to event.category.trim(),
            "venue" to event.venue.trim(),
            "startAt" to event.startAt.toTimestamp(),
            "endAt" to event.endAt.toTimestamp(),
            "startDateTime" to event.startAt.toTimestamp(),
            "endDateTime" to event.endAt.toTimestamp(),
            "eventDate" to derivedDate,
            "startTime" to derivedStart,
            "endTime" to derivedEnd,
            "imageUrl" to event.imageUrl,
            "secondaryCategories" to event.secondaryCategories,
            "tags" to event.tags,
            "eventType" to event.eventType,
            "targetAudience" to event.targetAudience,
            "department" to event.department,
            "eligibleYears" to event.eligibleYears,
            "capacity" to event.capacity,
            "registrationDeadline" to event.registrationDeadline?.toTimestamp(),
            "buildingName" to event.buildingName,
            "campusLocation" to event.campusLocation,
            "accessibilityInfo" to event.accessibilityInfo,
            "isTeamEvent" to event.isTeamEvent,
            "minTeamSize" to event.minTeamSize,
            "maxTeamSize" to event.maxTeamSize,
            "certificatesEnabled" to event.certificatesEnabled,
            "aiSummary" to event.aiSummary,
            "aiSuggestedCategories" to event.aiSuggestedCategories,
            "aiExtractedSkills" to event.aiExtractedSkills,
            "updatedAt" to System.currentTimeMillis().toTimestamp()
        )

        docRef.update(updates).await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun deleteEvent(eventId: String): Result<Unit> = runCatching {
        val uid = currentUid()
        val docRef = firestore.collection("events").document(eventId)
        val doc = docRef.get().await()
        val existing = doc.toEvent(eventId) ?: error("Event not found.")
        check(existing.createdBy == uid) { "You do not own this event." }
        docRef.delete().await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun setPublished(eventId: String, isPublished: Boolean): Result<Unit> = runCatching {
        val uid = currentUid()
        val docRef = firestore.collection("events").document(eventId)
        val doc = docRef.get().await()
        val existing = doc.toEvent(eventId) ?: error("Event not found.")
        check(existing.createdBy == uid) { "You do not own this event." }

        // TEMPORARY PRESENTATION DEMO BYPASS — REMOVE BEFORE RELEASE
        if (isPublished && !com.greenstage.data.policy.DemoBypassConfig.isDemoOrganiserAllowlisted(uid, demoMode)) {
            check(
                existing.approvalStatus == EventApprovalStatus.APPROVED ||
                    existing.approvalStatus == EventApprovalStatus.PUBLISHED
            ) {
                "Event must be approved by a University Admin before publishing."
            }
        }

        val status = if (isPublished) EventApprovalStatus.PUBLISHED else EventApprovalStatus.DRAFT
        docRef.update(
            mapOf(
                "isPublished" to isPublished,
                "approvalStatus" to status.name,
                "updatedAt" to System.currentTimeMillis().toTimestamp()
            )
        ).await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun submitForApproval(eventId: String): Result<Unit> = runCatching {
        val uid = currentUid()
        val docRef = firestore.collection("events").document(eventId)
        val existing = docRef.get().await().toEvent(eventId) ?: error("Event not found.")
        check(existing.createdBy == uid) { "You do not own this event." }

        docRef.update(
            mapOf(
                "approvalStatus" to EventApprovalStatus.SUBMITTED.name,
                "isPublished" to false,
                "updatedAt" to System.currentTimeMillis().toTimestamp()
            )
        ).await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getPendingReviewEvents(): Result<List<Event>> = runCatching {
        val uid = currentUid()
        val user = firestore.collection("users").document(uid).get().await().toUser(uid)
        check(user?.accountType == AccountType.UNIVERSITY_ADMIN) {
            "Only University Admins can view pending review events."
        }
        val snapshot = firestore.collection("events")
            .whereIn("approvalStatus", listOf("SUBMITTED", "UNDER_REVIEW", "NEEDS_CHANGES"))
            .get()
            .await()
        snapshot.documents.mapNotNull { it.toEvent(it.id) }.sortedBy { it.createdAt }
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getAllEventsForAdmin(): Result<List<Event>> = runCatching {
        val uid = currentUid()
        val user = firestore.collection("users").document(uid).get().await().toUser(uid)
        check(user?.accountType == AccountType.UNIVERSITY_ADMIN) {
            "Only University Admins can view all campus events."
        }
        val snapshot = firestore.collection("events").get().await()
        snapshot.documents.mapNotNull { it.toEvent(it.id) }.sortedByDescending { it.createdAt }
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun updateApprovalStatus(
        eventId: String,
        status: EventApprovalStatus,
        notes: String?,
        publishImmediately: Boolean
    ): Result<Unit> = runCatching {
        val uid = currentUid()
        val admin = firestore.collection("users").document(uid).get().await().toUser(uid)
        check(admin?.accountType == AccountType.UNIVERSITY_ADMIN) {
            "Only University Admins can update event approval status."
        }

        val docRef = firestore.collection("events").document(eventId)
        val event = docRef.get().await().toEvent(eventId) ?: error("Event not found.")

        // TEMPORARY PRESENTATION DEMO BYPASS — REMOVE BEFORE RELEASE
        // In Demo Mode, allow University Admins to approve/publish submitted events from allowlisted unverified demo organisers.
        // Outside Demo Mode (and for all non-allowlisted organisers), organisers MUST be VERIFIED before approval or publishing.
        val allowlistedBypass = com.greenstage.data.policy.DemoBypassConfig.isDemoOrganiserAllowlisted(event.createdBy, demoMode)
        if ((status == EventApprovalStatus.APPROVED || status == EventApprovalStatus.PUBLISHED) && !allowlistedBypass) {
            val organiser = firestore.collection("users").document(event.createdBy).get().await().toUser(event.createdBy)
            check(organiser?.verificationStatus == VerificationStatus.VERIFIED) {
                "Cannot approve an event from an unverified organiser."
            }
        }

        val finalStatus = if (status == EventApprovalStatus.APPROVED && publishImmediately) {
            EventApprovalStatus.PUBLISHED
        } else {
            status
        }
        val shouldPublish = finalStatus == EventApprovalStatus.PUBLISHED

        val now = System.currentTimeMillis()
        docRef.update(
            mapOf(
                "approvalStatus" to finalStatus.name,
                "isPublished" to shouldPublish,
                "moderationNotes" to notes?.takeIf { it.isNotBlank() },
                "reviewedBy" to uid,
                "reviewedAt" to now.toTimestamp(),
                "updatedAt" to now.toTimestamp()
            )
        ).await()

        // Notify organiser
        val notifId = UUID.randomUUID().toString()
        firestore.collection("users").document(event.createdBy)
            .collection("notifications").document(notifId)
            .set(
                mapOf(
                    "userId" to event.createdBy,
                    "eventId" to eventId,
                    "title" to "Event ${finalStatus.label}: ${event.title}",
                    "message" to (notes?.takeIf { it.isNotBlank() } ?: "Your event status is now ${finalStatus.label}."),
                    "type" to NotificationType.EVENT_APPROVAL.name,
                    "createdAt" to now.toTimestamp(),
                    "isRead" to false
                )
            ).await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun cancelEvent(eventId: String, reason: String?): Result<Unit> = runCatching {
        val uid = currentUid()
        val user = firestore.collection("users").document(uid).get().await().toUser(uid)
        val docRef = firestore.collection("events").document(eventId)
        val event = docRef.get().await().toEvent(eventId) ?: error("Event not found.")
        check(user?.accountType == AccountType.UNIVERSITY_ADMIN || event.createdBy == uid) {
            "Not authorised to cancel this event."
        }

        docRef.update(
            mapOf(
                "isCancelled" to true,
                "isPublished" to false,
                "approvalStatus" to EventApprovalStatus.CANCELLED.name,
                "moderationNotes" to (reason?.takeIf { it.isNotBlank() } ?: event.moderationNotes),
                "updatedAt" to System.currentTimeMillis().toTimestamp()
            )
        ).await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun incrementEventView(eventId: String): Result<Unit> = runCatching {
        firestore.collection("events").document(eventId)
            .update("viewCount", FieldValue.increment(1))
            .await()
        Unit
    }

    override suspend fun getEventsByCommunity(communityId: String): Result<List<Event>> = runCatching {
        currentUid()
        val snapshot = firestore.collection("events")
            .whereEqualTo("communityId", communityId)
            .whereEqualTo("isPublished", true)
            .get()
            .await()
        snapshot.documents.mapNotNull { it.toEvent(it.id) }
            .filter { !it.isCancelled }
            .sortedBy { it.startAt }
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }
}
