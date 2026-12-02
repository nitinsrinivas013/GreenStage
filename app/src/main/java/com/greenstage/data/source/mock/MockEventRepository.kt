package com.greenstage.data.source.mock

import com.greenstage.app.BuildConfig
import com.greenstage.data.model.AccountType
import com.greenstage.data.model.AppNotification
import com.greenstage.data.model.Event
import com.greenstage.data.model.EventApprovalStatus
import com.greenstage.data.model.NotificationType
import com.greenstage.data.model.VerificationStatus
import com.greenstage.data.repository.EventRepository
import java.util.UUID

internal class MockEventRepository(
    private val dataSource: MockDataSource,
    private val demoMode: Boolean = BuildConfig.DEMO_MODE
) : EventRepository {

    override suspend fun createEvent(
        event: Event
    ): Result<String> = runCatching {
        synchronized(dataSource.lock) {
            val userId = requireAdmin()
            val user = dataSource.users[userId]!!

            check(user.verificationStatus != VerificationStatus.SUSPENDED) {
                "Suspended organisers cannot create events."
            }

            require(event.title.isNotBlank()) { "Event title cannot be empty." }
            require(event.description.isNotBlank()) { "Event description cannot be empty." }
            require(event.category.isNotBlank()) { "Event category cannot be empty." }
            require(event.venue.isNotBlank()) { "Event venue cannot be empty." }
            require(event.endAt > event.startAt) { "Event end time must be after its start time." }

            val community = dataSource.communities.values.firstOrNull {
                it.createdBy == userId
            } ?: error("Owned community not found.")

            require(event.communityId == community.id) { "Event must belong to your community." }
            require(event.createdBy == userId) { "Event creator does not match the authenticated user." }
            require(!dataSource.events.containsKey(event.id)) { "An event with this ID already exists." }

            dataSource.events[event.id] = event
            event.id
        }
    }

    override suspend fun getPublishedEvents(): Result<List<Event>> =
        runCatching {
            synchronized(dataSource.lock) {
                dataSource.currentUserId ?: error("No authenticated user.")

                dataSource.events.values
                    .filter { it.isPublished && !it.isCancelled }
                    .sortedBy { it.startAt }
            }
        }

    override suspend fun getEvent(
        eventId: String
    ): Result<Event> = runCatching {
        synchronized(dataSource.lock) {
            val userId = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[userId] ?: error("User profile not found.")
            val event = dataSource.events[eventId] ?: error("Event not found.")

            val isOwner = event.createdBy == userId
            val isUniversityAdmin = user.accountType == AccountType.UNIVERSITY_ADMIN

            check(event.isPublished || isUniversityAdmin || (user.accountType == AccountType.ADMIN && isOwner)) {
                "You cannot access this unpublished event."
            }

            event
        }
    }

    override suspend fun getOwnedCommunityEvents(): Result<List<Event>> =
        runCatching {
            synchronized(dataSource.lock) {
                val userId = requireAdmin()
                val community = dataSource.communities[userId] ?: error("Owned community not found.")

                dataSource.events.values
                    .filter { it.communityId == community.id }
                    .sortedBy { it.startAt }
            }
        }

    override suspend fun updateEvent(
        event: Event
    ): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val userId = requireAdmin()
            val existingEvent = dataSource.events[event.id] ?: error("Event not found.")

            check(existingEvent.createdBy == userId) { "You do not own this event." }
            require(event.title.isNotBlank()) { "Event title cannot be empty." }
            require(event.description.isNotBlank()) { "Event description cannot be empty." }
            require(event.category.isNotBlank()) { "Event category cannot be empty." }
            require(event.venue.isNotBlank()) { "Event venue cannot be empty." }
            require(event.endAt > event.startAt) { "Event end time must be after its start time." }
            check(event.createdBy == existingEvent.createdBy) { "Event creator cannot be changed." }
            check(event.communityId == existingEvent.communityId) { "Event community cannot be changed." }

            val now = System.currentTimeMillis()
            val updatedEvent = event.copy(updatedAt = now)
            dataSource.events[event.id] = updatedEvent

            // Notify registered students on venue or time change
            if (existingEvent.venue != updatedEvent.venue) {
                notifyRegisteredStudents(
                    eventId = event.id,
                    title = "Venue Updated: ${updatedEvent.title}",
                    message = "New venue: ${updatedEvent.venue}",
                    type = NotificationType.VENUE_CHANGED
                )
            }
            if (existingEvent.startAt != updatedEvent.startAt) {
                notifyRegisteredStudents(
                    eventId = event.id,
                    title = "Schedule Updated: ${updatedEvent.title}",
                    message = "The start time for this event has been updated.",
                    type = NotificationType.TIME_CHANGED
                )
            }
        }
    }

    override suspend fun deleteEvent(
        eventId: String
    ): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val userId = requireAdmin()
            val event = dataSource.events[eventId] ?: error("Event not found.")
            check(event.createdBy == userId) { "You do not own this event." }

            dataSource.events.remove(eventId)
            dataSource.registrations.values.forEach { it.remove(eventId) }
            dataSource.bookmarks.values.forEach { it.remove(eventId) }
        }
    }

    override suspend fun setPublished(
        eventId: String,
        isPublished: Boolean
    ): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val userId = requireAdmin()
            val event = dataSource.events[eventId] ?: error("Event not found.")
            check(event.createdBy == userId) { "You do not own this event." }

            val newStatus = if (isPublished) {
                EventApprovalStatus.PUBLISHED
            } else {
                EventApprovalStatus.DRAFT
            }
            dataSource.events[eventId] = event.copy(
                isPublished = isPublished,
                approvalStatus = newStatus,
                updatedAt = System.currentTimeMillis()
            )
        }
    }

    override suspend fun submitForApproval(eventId: String): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val userId = requireAdmin()
            val user = dataSource.users[userId]!!
            check(user.verificationStatus != VerificationStatus.SUSPENDED) {
                "Suspended organisers cannot submit events."
            }
            val event = dataSource.events[eventId] ?: error("Event not found.")
            check(event.createdBy == userId) { "You do not own this event." }

            dataSource.events[eventId] = event.copy(
                approvalStatus = EventApprovalStatus.SUBMITTED,
                isPublished = false,
                updatedAt = System.currentTimeMillis()
            )
        }
    }

    override suspend fun getPendingReviewEvents(): Result<List<Event>> = runCatching {
        synchronized(dataSource.lock) {
            requireUniversityAdmin()
            dataSource.events.values
                .filter {
                    it.approvalStatus == EventApprovalStatus.SUBMITTED ||
                        it.approvalStatus == EventApprovalStatus.UNDER_REVIEW ||
                        it.approvalStatus == EventApprovalStatus.NEEDS_CHANGES
                }
                .sortedBy { it.createdAt }
        }
    }

    override suspend fun getAllEventsForAdmin(): Result<List<Event>> = runCatching {
        synchronized(dataSource.lock) {
            requireUniversityAdmin()
            dataSource.events.values.sortedByDescending { it.createdAt }
        }
    }

    override suspend fun updateApprovalStatus(
        eventId: String,
        status: EventApprovalStatus,
        notes: String?,
        publishImmediately: Boolean
    ): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val adminId = requireUniversityAdmin()
            val event = dataSource.events[eventId] ?: error("Event not found.")
            val organiser = dataSource.users[event.createdBy]

            // TEMPORARY PRESENTATION DEMO BYPASS — REMOVE BEFORE RELEASE
            // Outside Demo Mode (and for all non-allowlisted organisers), organisers must be VERIFIED before approval.
            val allowlistedBypass = com.greenstage.data.policy.DemoBypassConfig.isDemoOrganiserAllowlisted(event.createdBy, demoMode)
            if ((status == EventApprovalStatus.APPROVED || status == EventApprovalStatus.PUBLISHED) && !allowlistedBypass) {
                check(organiser?.verificationStatus == VerificationStatus.VERIFIED) {
                    "Cannot approve or publish an event from an unverified organiser."
                }
            }

            val finalStatus = if (status == EventApprovalStatus.APPROVED && publishImmediately) {
                EventApprovalStatus.PUBLISHED
            } else {
                status
            }
            val shouldPublish = finalStatus == EventApprovalStatus.PUBLISHED ||
                (finalStatus == EventApprovalStatus.APPROVED && publishImmediately)

            val now = System.currentTimeMillis()
            dataSource.events[eventId] = event.copy(
                approvalStatus = finalStatus,
                isPublished = shouldPublish,
                moderationNotes = notes?.takeIf { it.isNotBlank() },
                reviewedBy = adminId,
                reviewedAt = now,
                updatedAt = now
            )

            // Notify organiser
            val list = dataSource.notifications.getOrPut(event.createdBy) { mutableListOf() }
            list.add(
                0,
                AppNotification(
                    id = UUID.randomUUID().toString(),
                    userId = event.createdBy,
                    eventId = event.id,
                    title = "Event ${finalStatus.label}: ${event.title}",
                    message = notes?.takeIf { it.isNotBlank() }
                        ?: "Your event status is now ${finalStatus.label}.",
                    type = NotificationType.EVENT_APPROVAL,
                    createdAt = now
                )
            )
        }
    }

    override suspend fun cancelEvent(eventId: String, reason: String?): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val userId = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[userId] ?: error("User profile not found.")
            val event = dataSource.events[eventId] ?: error("Event not found.")
            check(user.accountType == AccountType.UNIVERSITY_ADMIN || event.createdBy == userId) {
                "You are not authorised to cancel this event."
            }

            val now = System.currentTimeMillis()
            dataSource.events[eventId] = event.copy(
                isCancelled = true,
                isPublished = false,
                approvalStatus = EventApprovalStatus.CANCELLED,
                moderationNotes = reason?.takeIf { it.isNotBlank() } ?: event.moderationNotes,
                updatedAt = now
            )

            notifyRegisteredStudents(
                eventId = eventId,
                title = "Event Cancelled: ${event.title}",
                message = reason?.takeIf { it.isNotBlank() } ?: "This event has been cancelled by the organiser.",
                type = NotificationType.EVENT_CANCELLED
            )
        }
    }

    override suspend fun incrementEventView(eventId: String): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val event = dataSource.events[eventId] ?: return@runCatching
            dataSource.events[eventId] = event.copy(viewCount = event.viewCount + 1)
        }
    }

    override suspend fun getEventsByCommunity(communityId: String): Result<List<Event>> = runCatching {
        synchronized(dataSource.lock) {
            dataSource.currentUserId ?: error("No authenticated user.")
            dataSource.events.values
                .filter { it.communityId == communityId && it.isPublished && !it.isCancelled }
                .sortedBy { it.startAt }
        }
    }

    private fun notifyRegisteredStudents(
        eventId: String,
        title: String,
        message: String,
        type: NotificationType
    ) {
        val now = System.currentTimeMillis()
        dataSource.registrations.forEach { (studentId, regs) ->
            if (regs.containsKey(eventId)) {
                val list = dataSource.notifications.getOrPut(studentId) { mutableListOf() }
                list.add(
                    0,
                    AppNotification(
                        id = UUID.randomUUID().toString(),
                        userId = studentId,
                        eventId = eventId,
                        title = title,
                        message = message,
                        type = type,
                        createdAt = now
                    )
                )
            }
        }
    }

    private fun requireAdmin(): String {
        val userId = dataSource.currentUserId ?: error("No authenticated user.")
        val user = dataSource.users[userId] ?: error("User profile not found.")
        check(user.accountType == AccountType.ADMIN) { "This operation requires an organiser account." }
        return userId
    }

    private fun requireUniversityAdmin(): String {
        val userId = dataSource.currentUserId ?: error("No authenticated user.")
        val user = dataSource.users[userId] ?: error("User profile not found.")
        check(user.accountType == AccountType.UNIVERSITY_ADMIN) {
            "This operation requires a University Admin account."
        }
        return userId
    }
}
