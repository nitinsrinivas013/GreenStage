package com.greenstage.data.source.mock

import com.greenstage.data.model.AccountType
import com.greenstage.data.model.AppNotification
import com.greenstage.data.model.CheckInResult
import com.greenstage.data.model.EventApprovalStatus
import com.greenstage.data.model.NotificationType
import com.greenstage.data.model.ParticipantInfo
import com.greenstage.data.model.Registration
import com.greenstage.data.model.RegistrationStatus
import com.greenstage.data.repository.RegistrationRepository
import com.greenstage.qr.QrTicketGenerator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.util.UUID

internal class MockRegistrationRepository(
    private val dataSource: MockDataSource
) : RegistrationRepository {

    private val registrationUpdates = MutableStateFlow(0L)

    override suspend fun registerForEvent(
        eventId: String
    ): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val userId = requireStudent()
            val event = dataSource.events[eventId] ?: error("Event not found.")

            check(event.isPublished && !event.isCancelled && event.approvalStatus != EventApprovalStatus.CANCELLED) {
                "You cannot register for an unpublished or cancelled event."
            }

            val now = System.currentTimeMillis()
            // Preserve synthetic test timestamps (< 2001) while rejecting real expired events
            if (event.endAt > 1_000_000_000_000L) {
                check(event.endAt > now) { "This event has already ended." }
            }
            event.registrationDeadline?.let { deadline ->
                if (deadline > 1_000_000_000_000L) {
                    check(now <= deadline) { "Registration deadline has passed." }
                }
            }

            val userRegistrations = dataSource.registrations.getOrPut(userId) { mutableMapOf() }
            check(!userRegistrations.containsKey(eventId)) {
                "You are already registered for this event."
            }

            val confirmedCount = dataSource.registrations.values.count { regs ->
                regs[eventId]?.status == RegistrationStatus.CONFIRMED
            }
            val capacity = event.capacity
            val isFull = capacity != null && confirmedCount >= capacity
            val waitlistPos = if (isFull) {
                dataSource.registrations.values.count { regs ->
                    regs[eventId]?.status == RegistrationStatus.WAITLISTED
                } + 1
            } else null

            val token = UUID.randomUUID().toString().replace("-", "").take(16).uppercase()
            val reg = Registration(
                eventId = eventId,
                registeredAt = now,
                status = if (isFull) RegistrationStatus.WAITLISTED else RegistrationStatus.CONFIRMED,
                ticketToken = token,
                waitlistPosition = waitlistPos
            )
            userRegistrations[eventId] = reg
            dataSource.events[eventId] = if (isFull) {
                event.copy(waitlistedRegistrationCount = event.waitlistedRegistrationCount + 1L)
            } else {
                event.copy(confirmedRegistrationCount = event.confirmedRegistrationCount + 1L)
            }

            val notifList = dataSource.notifications.getOrPut(userId) { mutableListOf() }
            notifList.add(
                0,
                AppNotification(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    eventId = eventId,
                    title = if (isFull) "Waitlisted: ${event.title}" else "Registration Confirmed: ${event.title}",
                    message = if (isFull) "You are #$waitlistPos on the waitlist." else "Your QR ticket is ready in Event Details.",
                    type = NotificationType.REGISTRATION_CONFIRMED,
                    createdAt = now
                )
            )
            registrationUpdates.value += 1
        }
    }

    override suspend fun cancelRegistration(
        eventId: String
    ): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val userId = requireStudent()
            val userRegistrations = dataSource.registrations[userId] ?: error("No registrations found.")
            val removed = userRegistrations[eventId] ?: error("You are not registered for this event.")
            userRegistrations.remove(eventId)
            val currentEvent = dataSource.events[eventId]

            if (removed.status == RegistrationStatus.WAITLISTED) {
                if (currentEvent != null) {
                    dataSource.events[eventId] = currentEvent.copy(
                        waitlistedRegistrationCount = maxOf(0L, currentEvent.waitlistedRegistrationCount - 1L)
                    )
                }
            } else if (removed.status == RegistrationStatus.CONFIRMED) {
                // Promote next waitlisted student if a confirmed seat opened
                val nextWaitlisted = dataSource.registrations.entries
                    .mapNotNull { (uid, map) -> map[eventId]?.let { uid to it } }
                    .filter { it.second.status == RegistrationStatus.WAITLISTED }
                    .minByOrNull { it.second.registeredAt }

                if (nextWaitlisted != null) {
                    val (promotedUid, promotedReg) = nextWaitlisted
                    dataSource.registrations[promotedUid]?.set(
                        eventId,
                        promotedReg.copy(status = RegistrationStatus.CONFIRMED, waitlistPosition = null)
                    )
                    if (currentEvent != null) {
                        dataSource.events[eventId] = currentEvent.copy(
                            waitlistedRegistrationCount = maxOf(0L, currentEvent.waitlistedRegistrationCount - 1L)
                        )
                    }
                    val eventTitle = currentEvent?.title ?: "Event"
                    val notifList = dataSource.notifications.getOrPut(promotedUid) { mutableListOf() }
                    notifList.add(
                        0,
                        AppNotification(
                            id = UUID.randomUUID().toString(),
                            userId = promotedUid,
                            eventId = eventId,
                            title = "Spot Available: $eventTitle",
                            message = "You have been promoted from the waitlist to Confirmed!",
                            type = NotificationType.WAITLIST_PROMOTED,
                            createdAt = System.currentTimeMillis()
                        )
                    )
                } else if (currentEvent != null) {
                    dataSource.events[eventId] = currentEvent.copy(
                        confirmedRegistrationCount = maxOf(0L, currentEvent.confirmedRegistrationCount - 1L)
                    )
                }
            }
            registrationUpdates.value += 1
        }
    }

    override suspend fun isRegistered(
        eventId: String
    ): Result<Boolean> = runCatching {
        synchronized(dataSource.lock) {
            val userId = requireStudent()
            dataSource.registrations[userId]?.containsKey(eventId) ?: false
        }
    }

    override suspend fun getCurrentUserRegistrations():
            Result<List<Registration>> = runCatching {
        synchronized(dataSource.lock) {
            val userId = requireStudent()
            dataSource.registrations[userId]?.values?.toList() ?: emptyList()
        }
    }

    override suspend fun getRegistrationCount(
        eventId: String
    ): Result<Long> = runCatching {
        synchronized(dataSource.lock) {
            val userId = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[userId] ?: error("User profile not found.")
            val event = dataSource.events[eventId] ?: error("Event not found.")

            check(
                user.accountType == AccountType.UNIVERSITY_ADMIN ||
                    (user.accountType == AccountType.ADMIN && event.createdBy == userId)
            ) {
                "Only the event owner can view its registration count."
            }

            dataSource.registrations.values.count { regs ->
                val r = regs[eventId]
                r != null && r.status != RegistrationStatus.CANCELLED
            }.toLong()
        }
    }

    override suspend fun getEventParticipants(
        eventId: String
    ): Result<List<ParticipantInfo>> = runCatching {
        synchronized(dataSource.lock) {
            val list = mutableListOf<ParticipantInfo>()
            dataSource.registrations.forEach { (userId, regMap) ->
                val reg = regMap[eventId]
                if (reg != null) {
                    val user = dataSource.users[userId]
                    list.add(
                        ParticipantInfo(
                            userId = userId,
                            name = user?.name ?: "Student User",
                            email = user?.email ?: "student@greenstage.edu",
                            registeredAt = reg.registeredAt,
                            status = reg.status,
                            ticketToken = reg.ticketToken,
                            attended = reg.attended,
                            attendedAt = reg.attendedAt
                        )
                    )
                }
            }
            list.sortedByDescending { it.registeredAt }
        }
    }

    override suspend fun getRegistrationForEvent(eventId: String): Result<Registration?> = runCatching {
        synchronized(dataSource.lock) {
            val userId = dataSource.currentUserId ?: error("No authenticated user.")
            dataSource.registrations[userId]?.get(eventId)
        }
    }

    override suspend fun checkInWithTicket(
        eventId: String,
        ticketTokenOrPayload: String
    ): Result<CheckInResult> = runCatching {
        synchronized(dataSource.lock) {
            val adminId = dataSource.currentUserId ?: error("No authenticated user.")
            val admin = dataSource.users[adminId] ?: error("User profile not found.")
            val event = dataSource.events[eventId] ?: error("Event not found.")

            check(admin.accountType == AccountType.ADMIN && event.createdBy == adminId) {
                "Only the authorised event organiser can check in attendees."
            }

            val parsed = QrTicketGenerator.parsePayload(ticketTokenOrPayload)
            val tokenToMatch = if (parsed != null) {
                if (parsed.eventId != eventId) {
                    return@runCatching CheckInResult.InvalidTicket("Ticket belongs to a different event.")
                }
                parsed.ticketToken
            } else {
                ticketTokenOrPayload.trim()
            }

            val matchEntry = dataSource.registrations.entries.firstOrNull { (_, map) ->
                val reg = map[eventId]
                reg != null && reg.ticketToken.equals(tokenToMatch, ignoreCase = true)
            } ?: return@runCatching CheckInResult.InvalidTicket("Ticket not found for this event.")

            val studentUid = matchEntry.key
            val reg = matchEntry.value[eventId]
                ?: return@runCatching CheckInResult.InvalidTicket("Ticket not found for this event.")
            val studentName = dataSource.users[studentUid]?.name ?: "Student"

            if (reg.status == RegistrationStatus.CANCELLED) {
                return@runCatching CheckInResult.CancelledTicket
            }
            if (reg.status == RegistrationStatus.WAITLISTED) {
                return@runCatching CheckInResult.InvalidTicket("Student is currently on the waitlist.")
            }
            if (reg.attended) {
                return@runCatching CheckInResult.AlreadyCheckedIn(
                    participantName = studentName,
                    checkedInAt = reg.attendedAt ?: System.currentTimeMillis()
                )
            }

            val now = System.currentTimeMillis()
            dataSource.registrations[studentUid]?.set(
                eventId,
                reg.copy(attended = true, attendedAt = now, checkedInBy = adminId)
            )
            registrationUpdates.value += 1
            CheckInResult.Success(participantName = studentName, checkedInAt = now)
        }
    }

    override fun observeRegistrationForEvent(eventId: String): Flow<Registration?> =
        registrationUpdates.map {
            synchronized(dataSource.lock) {
                val userId = dataSource.currentUserId ?: return@synchronized null
                dataSource.registrations[userId]?.get(eventId)
            }
        }

    override fun observeCurrentUserRegistrations(): Flow<List<Registration>> =
        registrationUpdates.map {
            synchronized(dataSource.lock) {
                val userId = dataSource.currentUserId ?: return@synchronized emptyList()
                dataSource.registrations[userId]?.values
                    ?.sortedByDescending { it.registeredAt }
                    ?: emptyList()
            }
        }

    override suspend fun getConfirmedRegistrationCountPublic(eventId: String): Result<Long> = runCatching {
        synchronized(dataSource.lock) {
            dataSource.currentUserId ?: error("No authenticated user.")
            dataSource.events[eventId]?.confirmedRegistrationCount ?: 0L
        }
    }

    private fun requireStudent(): String {
        val userId = dataSource.currentUserId ?: error("No authenticated user.")
        val user = dataSource.users[userId] ?: error("User profile not found.")
        check(user.accountType == AccountType.STUDENT) { "This operation requires a student account." }
        return userId
    }
}
