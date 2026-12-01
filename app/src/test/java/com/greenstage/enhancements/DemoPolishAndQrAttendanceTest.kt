package com.greenstage.enhancements

import com.greenstage.app.BuildConfig
import com.greenstage.data.model.AccountType
import com.greenstage.data.model.CheckInResult
import com.greenstage.data.model.IdCardStatus
import com.greenstage.data.model.RegistrationStatus
import com.greenstage.data.model.User
import com.greenstage.data.policy.IdCardGateResult
import com.greenstage.data.policy.IdCardPolicy
import com.greenstage.data.seed.DemoEventSeeder
import com.greenstage.data.source.mock.MockAuthRepository
import com.greenstage.data.source.mock.MockDataSource
import com.greenstage.data.source.mock.MockEventRepository
import com.greenstage.data.source.mock.MockRegistrationRepository
import com.greenstage.data.source.mock.MockUserRepository
import com.greenstage.qr.QrTicketGenerator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoPolishAndQrAttendanceTest {

    @Test
    fun demoModeFlagIsEnabledForPresentationBuild() {
        assertTrue(BuildConfig.DEMO_MODE)
    }

    @Test
    fun idCardPolicyAllowsInDemoModeAndEnforcesInStrictMode() {
        val noIdStudent = User(
            id = "u1",
            name = "Student One",
            email = "s1@uni.edu",
            accountType = AccountType.STUDENT,
            interests = emptyList(),
            createdAt = 0L,
            updatedAt = 0L,
            idCardStatus = IdCardStatus.NOT_UPLOADED
        )
        val uploadedStudent = noIdStudent.copy(
            idCardStatus = IdCardStatus.UPLOADED,
            idCardStorageType = "LOCAL_DEVICE",
            idCardImageReference = "id_card_u1_123.jpg"
        )

        // Demo mode never blocks
        assertTrue(IdCardPolicy.checkStudentRegistration(noIdStudent, false, demoMode = true) is IdCardGateResult.Allowed)
        assertTrue(IdCardPolicy.checkOrganiserEventAction(noIdStudent, false, demoMode = true) is IdCardGateResult.Allowed)

        // Strict mode requires both metadata UPLOADED and readable local file
        assertTrue(IdCardPolicy.checkStudentRegistration(noIdStudent, false, demoMode = false) is IdCardGateResult.Blocked)
        assertTrue(IdCardPolicy.checkStudentRegistration(uploadedStudent, false, demoMode = false) is IdCardGateResult.Blocked)
        assertTrue(IdCardPolicy.checkStudentRegistration(uploadedStudent, true, demoMode = false) is IdCardGateResult.Allowed)
        assertTrue(IdCardPolicy.checkOrganiserEventAction(noIdStudent, false, demoMode = false) is IdCardGateResult.Blocked)
        assertTrue(IdCardPolicy.checkOrganiserEventAction(uploadedStudent, true, demoMode = false) is IdCardGateResult.Allowed)
    }

    @Test
    fun demoEventSeederIsIdempotentAndUpcoming() = runBlocking {
        val ds = MockDataSource()
        val auth = MockAuthRepository(ds)
        val eventRepo = MockEventRepository(ds)

        val admin = auth.login("admin@greenstage.demo", "demo123").getOrThrow()

        val now = 1_800_000_000_000L
        val firstRun = DemoEventSeeder.seedIfMissing(
            eventRepository = eventRepo,
            currentUser = admin,
            communityId = admin.id,
            nowMillis = now
        )
        assertEquals(16, firstRun.createdCount)
        assertEquals(0, firstRun.skippedExistingCount)
        assertEquals(0, firstRun.failedCount)

        // Verify all 16 events are upcoming and tagged cleanly
        val seededEvents = DemoEventSeeder.buildDemoEvents("demo-comm", admin.id, nowMillis = now)
        assertEquals(16, seededEvents.size)
        assertTrue(seededEvents.all { it.startAt > now && it.endAt > it.startAt })
        assertTrue(seededEvents.all { DemoEventSeeder.DEMO_TAG in it.tags })

        // Second run skips all 16 without creating duplicates
        val secondRun = DemoEventSeeder.seedIfMissing(
            eventRepository = eventRepo,
            currentUser = admin,
            communityId = admin.id,
            nowMillis = now
        )
        assertEquals(0, secondRun.createdCount)
        assertEquals(16, secondRun.skippedExistingCount)
    }

    @Test
    fun idCardMetadataRoundTripOnUserRepository() = runBlocking {
        val ds = MockDataSource()
        val auth = MockAuthRepository(ds)
        val userRepo = MockUserRepository(ds)

        auth.registerStudent("Alex", "alex@uni.edu", "pass1234").getOrThrow()
        userRepo.updateIdCardMetadata(
            status = IdCardStatus.UPLOADED,
            uploadedAt = 123456L,
            storageType = "LOCAL_DEVICE",
            imageReference = "id_card_alex_123.jpg"
        ).getOrThrow()

        val updated = userRepo.getCurrentUser().getOrThrow()
        assertEquals(IdCardStatus.UPLOADED, updated.idCardStatus)
        assertEquals("LOCAL_DEVICE", updated.idCardStorageType)
        assertEquals("id_card_alex_123.jpg", updated.idCardImageReference)

        userRepo.updateIdCardMetadata(
            status = IdCardStatus.NOT_UPLOADED,
            uploadedAt = null,
            storageType = null,
            imageReference = null
        ).getOrThrow()

        val cleared = userRepo.getCurrentUser().getOrThrow()
        assertEquals(IdCardStatus.NOT_UPLOADED, cleared.idCardStatus)
        assertNull(cleared.idCardImageReference)
    }

    @Test
    fun qrPayloadAndIdempotentCheckInPreservesConfirmedCount() = runBlocking {
        val ds = MockDataSource()
        val auth = MockAuthRepository(ds)
        val eventRepo = MockEventRepository(ds)
        val regRepo = MockRegistrationRepository(ds)

        auth.registerStudent("Jamie", "jamie@uni.edu", "pass1234").getOrThrow()
        val eventId = "demo-event-1"
        regRepo.registerForEvent(eventId).getOrThrow()

        val reg = regRepo.getRegistrationForEvent(eventId).getOrThrow()
        assertNotNull(reg)
        assertEquals(RegistrationStatus.CONFIRMED, reg!!.status)
        assertTrue(reg.ticketToken.isNotBlank())

        val confirmedBefore = eventRepo.getEvent(eventId).getOrThrow().confirmedRegistrationCount
        val payload = QrTicketGenerator.buildPayload(eventId, reg.ticketToken, "student-uid")
        val parsed = QrTicketGenerator.parsePayload(payload)
        assertEquals(com.greenstage.qr.ParsedTicketPayload(eventId, reg.ticketToken), parsed)

        // Organiser signs in to scan & check in student
        auth.logout().getOrThrow()
        auth.login("admin@greenstage.demo", "demo123").getOrThrow()

        // First scan checks in student
        val firstScan = regRepo.checkInWithTicket(eventId, payload).getOrThrow()
        assertTrue(firstScan is CheckInResult.Success)

        // Second scan detects already checked in
        val secondScan = regRepo.checkInWithTicket(eventId, payload).getOrThrow()
        assertTrue(secondScan is CheckInResult.AlreadyCheckedIn)

        // Wrong event rejects ticket
        val wrongEventScan = regRepo.checkInWithTicket("demo-event-2", payload).getOrThrow()
        assertTrue(wrongEventScan is CheckInResult.InvalidTicket)

        // Check-in must not alter confirmedRegistrationCount
        val confirmedAfter = eventRepo.getEvent(eventId).getOrThrow().confirmedRegistrationCount
        assertEquals(confirmedBefore, confirmedAfter)
    }
}
