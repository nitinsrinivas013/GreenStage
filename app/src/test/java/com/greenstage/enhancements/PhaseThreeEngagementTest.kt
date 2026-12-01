package com.greenstage.enhancements

import com.greenstage.data.model.AccountType
import com.greenstage.data.model.CheckInResult
import com.greenstage.data.model.Event
import com.greenstage.data.model.EventApprovalStatus
import com.greenstage.data.model.NotificationType
import com.greenstage.data.model.RegistrationStatus
import com.greenstage.data.source.mock.MockAuthRepository
import com.greenstage.data.source.mock.MockCertificateRepository
import com.greenstage.data.source.mock.MockDataSource
import com.greenstage.data.source.mock.MockEventRepository
import com.greenstage.data.source.mock.MockFeedbackRepository
import com.greenstage.data.source.mock.MockNotificationRepository
import com.greenstage.data.source.mock.MockRegistrationRepository
import com.greenstage.qr.QrTicketGenerator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhaseThreeEngagementTest {

    @Test
    fun capacityWaitlistQrCheckInFeedbackAndCertificateFlow() = runBlocking {
        val ds = MockDataSource()
        val auth = MockAuthRepository(ds)
        val eventRepo = MockEventRepository(ds)
        val regRepo = MockRegistrationRepository(ds)
        val fbRepo = MockFeedbackRepository(ds)
        val certRepo = MockCertificateRepository(ds)
        val notifRepo = MockNotificationRepository(ds)

        // Verified demo-admin creates capacity=1 event with certificates enabled
        auth.loginAsDemo(AccountType.ADMIN).getOrThrow()
        val now = System.currentTimeMillis()
        val event = Event(
            id = "ev-cap-1",
            title = "Cloud Architecture Lab",
            description = "Hands-on cloud lab.",
            category = "Cloud Computing",
            venue = "Lab 2",
            startAt = now + 60_000L,
            endAt = now + 120_000L,
            imageUrl = null,
            communityId = "demo-admin",
            createdBy = "demo-admin",
            createdAt = now,
            updatedAt = now,
            isPublished = true,
            approvalStatus = EventApprovalStatus.PUBLISHED,
            capacity = 1,
            certificatesEnabled = true
        )
        eventRepo.createEvent(event).getOrThrow()

        // Student 1 gets CONFIRMED ticket
        auth.logout().getOrThrow()
        val s1 = auth.registerStudent("Student One", "s1@uni.edu", "password123").getOrThrow()
        regRepo.registerForEvent(event.id).getOrThrow()
        val reg1 = regRepo.getRegistrationForEvent(event.id).getOrThrow()!!
        assertEquals(RegistrationStatus.CONFIRMED, reg1.status)
        assertTrue(reg1.ticketToken.isNotBlank())

        // Student 2 gets WAITLISTED
        auth.logout().getOrThrow()
        val s2 = auth.registerStudent("Student Two", "s2@uni.edu", "password123").getOrThrow()
        regRepo.registerForEvent(event.id).getOrThrow()
        val reg2 = regRepo.getRegistrationForEvent(event.id).getOrThrow()!!
        assertEquals(RegistrationStatus.WAITLISTED, reg2.status)

        // Student 1 cannot mark themselves attended or issue certificate
        auth.logout().getOrThrow()
        auth.login("s1@uni.edu", "password123").getOrThrow()
        assertTrue(regRepo.checkInWithTicket(event.id, reg1.ticketToken).isFailure)
        assertTrue(certRepo.issueCertificate(event.id, s1.id).isFailure)

        // Organiser scans QR payload for Student 1 -> Success; second scan -> AlreadyCheckedIn
        auth.logout().getOrThrow()
        auth.loginAsDemo(AccountType.ADMIN).getOrThrow()
        val qrPayload = QrTicketGenerator.buildPayload(event.id, reg1.ticketToken, s1.id)
        val checkIn1 = regRepo.checkInWithTicket(event.id, qrPayload).getOrThrow()
        assertTrue(checkIn1 is CheckInResult.Success)
        // Check-in must NOT alter confirmed or waitlisted registration counts
        assertEquals(1L, ds.events[event.id]?.confirmedRegistrationCount)
        assertEquals(1L, ds.events[event.id]?.waitlistedRegistrationCount)
        assertEquals(1L, regRepo.getConfirmedRegistrationCountPublic(event.id).getOrThrow())

        val checkInDup = regRepo.checkInWithTicket(event.id, qrPayload).getOrThrow()
        assertTrue(checkInDup is CheckInResult.AlreadyCheckedIn)

        // Organiser cannot issue certificate to Student 2 (not attended), CAN issue to Student 1
        assertTrue(certRepo.issueCertificate(event.id, s2.id).isFailure)
        val cert1 = certRepo.issueCertificate(event.id, s1.id).getOrThrow()
        assertEquals(s1.id, cert1.studentId)

        // Move event endAt into past so completed feedback rules apply
        ds.events[event.id] = ds.events[event.id]!!.copy(endAt = now - 10_000L)

        // Student 2 (did not attend) cannot submit feedback; Student 1 (attended) can
        auth.logout().getOrThrow()
        auth.login("s2@uni.edu", "password123").getOrThrow()
        assertTrue(fbRepo.submitFeedback(event.id, 5, 5, 5, "Great").isFailure)

        auth.logout().getOrThrow()
        auth.login("s1@uni.edu", "password123").getOrThrow()
        fbRepo.submitFeedback(event.id, 5, 4, 5, "Very practical session!").getOrThrow()
        val summary = fbRepo.getFeedbackSummary(event.id).getOrThrow()
        assertEquals(1, summary.totalResponses)
        assertEquals(5.0, summary.averageOverall, 0.01)

        // Notification deduplication check
        notifRepo.createNotification(s1.id, event.id, "Reminder", "Starts soon", NotificationType.EVENT_REMINDER, dedupKey = "rem_${event.id}").getOrThrow()
        notifRepo.createNotification(s1.id, event.id, "Reminder", "Starts soon", NotificationType.EVENT_REMINDER, dedupKey = "rem_${event.id}").getOrThrow()
        val myNotifs = notifRepo.getMyNotifications().getOrThrow()
        assertEquals(1, myNotifs.count { it.id == "rem_${event.id}" })
    }
}
