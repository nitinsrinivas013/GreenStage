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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun demoModeFiveEventsOrganiserSubmitThenUniversityAdminApproveAndStudentFeed() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val ds = MockDataSource()
            val auth = MockAuthRepository(ds)
            val eventRepo = MockEventRepository(ds, demoMode = true)
            val commRepo = com.greenstage.data.source.mock.MockCommunityRepository(ds)
            val userRepo = MockUserRepository(ds)

            // Allowlisted demo organiser ("demo-admin") with PENDING verification
            ds.users["demo-admin"] = ds.users["demo-admin"]!!.copy(
                verificationStatus = com.greenstage.data.model.VerificationStatus.PENDING
            )
            auth.login("admin@greenstage.demo", "demo123").getOrThrow()

            val vm = com.greenstage.ui.admin.createevent.CreateEventViewModel(
                eventRepository = eventRepo,
                communityRepository = commRepo,
                userRepository = userRepo,
                demoMode = true
            )

            val now = System.currentTimeMillis()
            val titles = (1..5).map { idx -> "Chess Demo Event #$idx" }
            titles.forEachIndexed { idx, title ->
                vm.createEvent(
                    title = title,
                    description = "Campus chess & strategy session #$idx open to all students.",
                    category = "Clubs",
                    venue = "Room ${100 + idx}",
                    startAt = now + (idx + 1) * 86_400_000L,
                    endAt = now + (idx + 1) * 86_400_000L + 7_200_000L,
                    isPublished = true
                )
                val state = vm.uiState.value
                assertTrue(state.isSuccess)
                assertTrue(state.moderationWarnings.none { it.contains("verification is still pending", ignoreCase = true) })
            }

            // All 5 events are saved as SUBMITTED + isPublished = false so they appear in University Admin Approvals
            val ownedEvents = eventRepo.getOwnedCommunityEvents().getOrThrow()
            val createdFive = ownedEvents.filter { it.title in titles }
            assertEquals(5, createdFive.size)
            assertTrue(createdFive.all { !it.isPublished && it.approvalStatus == com.greenstage.data.model.EventApprovalStatus.SUBMITTED })

            // Switch to University Admin -> see all 5 in pending review and approve & publish all 5
            auth.logout().getOrThrow()
            auth.login("uadmin@greenstage.demo", "demo123").getOrThrow()

            val pendingReview = eventRepo.getPendingReviewEvents().getOrThrow()
            assertTrue(createdFive.all { ev -> pendingReview.any { it.id == ev.id } })

            createdFive.forEach { ev ->
                val res = eventRepo.updateApprovalStatus(
                    eventId = ev.id,
                    status = com.greenstage.data.model.EventApprovalStatus.APPROVED,
                    notes = "Approved for live demo",
                    publishImmediately = true
                )
                assertTrue(res.isSuccess)
            }

            // Student account sees all 5 published events on the student feed
            auth.logout().getOrThrow()
            auth.registerStudent("Feed Student", "feed-student@uni.edu", "password123").getOrThrow()
            val studentFeed = eventRepo.getPublishedEvents().getOrThrow()
            assertTrue(createdFive.all { ev -> studentFeed.any { it.id == ev.id } })
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun normalModeKeepsPendingOrganiserEventSubmittedAndUnpublished() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val ds = MockDataSource()
            val auth = MockAuthRepository(ds)
            val eventRepo = MockEventRepository(ds)
            val commRepo = com.greenstage.data.source.mock.MockCommunityRepository(ds)
            val userRepo = MockUserRepository(ds)

            auth.registerCommunityAdmin(
                name = "Pending Organiser",
                email = "pending-org2@uni.edu",
                password = "password123",
                communityName = "Drama Guild",
                communityDescription = "Campus theatre club",
                communityCategory = "Arts"
            ).getOrThrow()

            // Satisfy strict-mode ID card check so normal-mode verification gate is exercised
            userRepo.updateIdCardMetadata(
                status = IdCardStatus.UPLOADED,
                uploadedAt = 123456L,
                storageType = "LOCAL_DEVICE",
                imageReference = "id_card_drama_123.jpg"
            ).getOrThrow()
            val fakeIdRepo = object : com.greenstage.data.repository.IdCardImageRepository {
                override suspend fun saveIdCardFromUri(uid: String, sourceUri: android.net.Uri) = Result.success("ref")
                override suspend fun loadIdCardBitmap(uid: String, reference: String?): android.graphics.Bitmap? = null
                override suspend fun hasReadableIdCard(uid: String, reference: String?) = true
                override suspend fun removeIdCard(uid: String, reference: String?) = Result.success(Unit)
                override fun resolveLocalFile(uid: String, reference: String?): java.io.File? = null
            }

            val vm = com.greenstage.ui.admin.createevent.CreateEventViewModel(
                eventRepository = eventRepo,
                communityRepository = commRepo,
                userRepository = userRepo,
                idCardImageRepository = fakeIdRepo,
                demoMode = false
            )

            val now = System.currentTimeMillis()
            vm.createEvent(
                title = "Normal Mode Pending Review Event",
                description = "Campus theatre showcase awaiting university admin approval.",
                category = "Arts",
                venue = "Auditorium",
                startAt = now + 86_400_000L,
                endAt = now + 90_000_000L,
                isPublished = true
            )

            val state = vm.uiState.value
            assertTrue(state.isSuccess)
            assertTrue(state.moderationWarnings.any { it.contains("verification is still pending", ignoreCase = true) })

            val owned = eventRepo.getOwnedCommunityEvents().getOrThrow()
            val created = owned.first { it.title == "Normal Mode Pending Review Event" }
            assertEquals(false, created.isPublished)
            assertEquals(com.greenstage.data.model.EventApprovalStatus.SUBMITTED, created.approvalStatus)

            // Student feed does NOT show unpublished submitted event
            auth.logout().getOrThrow()
            auth.registerStudent("Feed Student 2", "feed-student2@uni.edu", "password123").getOrThrow()
            val studentFeed = eventRepo.getPublishedEvents().getOrThrow()
            assertTrue(studentFeed.none { it.id == created.id })
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun universityAdminCanApproveUnverifiedOrganiserInDemoModeOnlyAndAllowlistIsRestricted() = runBlocking {
        // Allowlist check
        assertTrue(com.greenstage.data.policy.DemoBypassConfig.isDemoOrganiserAllowlisted("demo-admin", demoMode = true))
        assertEquals(false, com.greenstage.data.policy.DemoBypassConfig.isDemoOrganiserAllowlisted("random-internet-user", demoMode = true))
        assertEquals(false, com.greenstage.data.policy.DemoBypassConfig.isDemoOrganiserAllowlisted("demo-admin", demoMode = false))

        // Setup allowlisted demo organiser ("demo-admin") in PENDING verification state with a SUBMITTED event
        val ds = MockDataSource()
        val auth = MockAuthRepository(ds)
        ds.users["demo-admin"] = ds.users["demo-admin"]!!.copy(
            verificationStatus = com.greenstage.data.model.VerificationStatus.PENDING
        )
        auth.login("admin@greenstage.demo", "demo123").getOrThrow()

        val now = System.currentTimeMillis()
        val submittedEvent = com.greenstage.data.model.Event(
            id = "chess-event-1",
            title = "Rapid Chess Open",
            description = "Swiss-system rapid tournament.",
            category = "Clubs",
            venue = "Student Lounge",
            startAt = now + 86_400_000L,
            endAt = now + 90_000_000L,
            imageUrl = null,
            communityId = "demo-admin",
            createdBy = "demo-admin",
            createdAt = now,
            updatedAt = now,
            isPublished = false,
            approvalStatus = com.greenstage.data.model.EventApprovalStatus.SUBMITTED
        )
        val normalEventRepo = MockEventRepository(ds, demoMode = false)
        normalEventRepo.createEvent(submittedEvent).getOrThrow()

        // Switch to University Admin
        auth.logout().getOrThrow()
        auth.login("uadmin@greenstage.demo", "demo123").getOrThrow()

        // Outside Demo Mode: approving unverified organiser's event MUST fail
        val strictApproval = normalEventRepo.updateApprovalStatus(
            eventId = "chess-event-1",
            status = com.greenstage.data.model.EventApprovalStatus.APPROVED,
            notes = null,
            publishImmediately = true
        )
        assertTrue(strictApproval.isFailure)

        // In Demo Mode: University Admin can approve & publish it
        val demoEventRepo = MockEventRepository(ds, demoMode = true)
        val demoApproval = demoEventRepo.updateApprovalStatus(
            eventId = "chess-event-1",
            status = com.greenstage.data.model.EventApprovalStatus.APPROVED,
            notes = "Demo presentation approval",
            publishImmediately = true
        )
        assertTrue(demoApproval.isSuccess)
        val published = demoEventRepo.getEvent("chess-event-1").getOrThrow()
        assertTrue(published.isPublished)
        assertEquals(com.greenstage.data.model.EventApprovalStatus.PUBLISHED, published.approvalStatus)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun qrCheckInValidationAuthorizationAndReactiveStudentSync() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val ds = MockDataSource()
            val auth = MockAuthRepository(ds)
            val eventRepo = MockEventRepository(ds, demoMode = true)
            val regRepo = MockRegistrationRepository(ds)
            val bookmarkRepo = com.greenstage.data.source.mock.MockBookmarkRepository(ds)

            // Student registers for demo-event-1
            val student = auth.registerStudent("Sync Student", "sync@uni.edu", "pass1234").getOrThrow()
            val eventId = "demo-event-1"
            regRepo.registerForEvent(eventId).getOrThrow()
            val initialReg = regRepo.getRegistrationForEvent(eventId).getOrThrow()!!
            val qrPayload = QrTicketGenerator.buildPayload(eventId, initialReg.ticketToken, student.id)

            // Unauthorized student cannot check in attendees
            assertTrue(regRepo.checkInWithTicket(eventId, qrPayload).isFailure)

            // Another unrelated organiser cannot check in attendees for demo-admin's event
            auth.logout().getOrThrow()
            auth.registerCommunityAdmin(
                name = "Other Org",
                email = "other-org@uni.edu",
                password = "password123",
                communityName = "Other Society",
                communityDescription = "Other",
                communityCategory = "Clubs"
            ).getOrThrow()
            assertTrue(regRepo.checkInWithTicket(eventId, qrPayload).isFailure)

            // Switch to owning organiser (demo-admin)
            auth.logout().getOrThrow()
            auth.login("admin@greenstage.demo", "demo123").getOrThrow()

            // Invalid QR / unregistered token -> InvalidTicket
            val invalidScan = regRepo.checkInWithTicket(eventId, "NOT-A-VALID-TOKEN").getOrThrow()
            assertTrue(invalidScan is CheckInResult.InvalidTicket)

            val unregisteredPayload = QrTicketGenerator.buildPayload(eventId, "UNREGISTERED1234", "other-uid")
            val unregisteredScan = regRepo.checkInWithTicket(eventId, unregisteredPayload).getOrThrow()
            assertTrue(unregisteredScan is CheckInResult.InvalidTicket)

            // Valid QR check-in marks student present
            val successScan = regRepo.checkInWithTicket(eventId, qrPayload).getOrThrow()
            assertTrue(successScan is CheckInResult.Success)

            // Duplicate check-in does not re-increment or overwrite
            val duplicateScan = regRepo.checkInWithTicket(eventId, qrPayload).getOrThrow()
            assertTrue(duplicateScan is CheckInResult.AlreadyCheckedIn)

            // Student logs back in and observes registration reactively via EventViewModel
            auth.logout().getOrThrow()
            auth.login("sync@uni.edu", "pass1234").getOrThrow()
            val eventVm = com.greenstage.ui.events.EventViewModel(
                eventRepository = eventRepo,
                registrationRepository = regRepo,
                bookmarkRepository = bookmarkRepo
            )
            eventVm.loadEvent(eventId, recordView = false)
            val uiState = eventVm.uiState.value as com.greenstage.ui.events.EventUiState.Success
            assertTrue(uiState.studentRegistration?.attended == true)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun eventsRetainDistinctImageUrlsAndRejectAppDeepLinks() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val ds = MockDataSource()
            val auth = MockAuthRepository(ds)
            val eventRepo = MockEventRepository(ds, demoMode = true)
            val commRepo = com.greenstage.data.source.mock.MockCommunityRepository(ds)
            val userRepo = MockUserRepository(ds)

            auth.login("admin@greenstage.demo", "demo123").getOrThrow()
            val vm = com.greenstage.ui.admin.createevent.CreateEventViewModel(
                eventRepository = eventRepo,
                communityRepository = commRepo,
                userRepository = userRepo,
                demoMode = true
            )

            val now = System.currentTimeMillis()
            val img1 = "https://images.unsplash.com/photo-1529699211952-734e80c4d42b"
            val img2 = "https://images.unsplash.com/photo-1517245386807-bb43f82c33c4"

            vm.createEnhancedEvent(
                title = "Chess Blitz Night",
                description = "5-minute blitz tournament.",
                category = "Clubs",
                secondaryCategories = emptyList(),
                tags = listOf("chess"),
                eventType = "Tournament",
                targetAudience = "All Students",
                department = "All",
                eligibleYears = emptyList(),
                venue = "Lounge",
                buildingName = null,
                campusLocation = null,
                accessibilityInfo = null,
                capacity = 40,
                registrationDeadline = null,
                startAt = now + 86_400_000L,
                endAt = now + 90_000_000L,
                isTeamEvent = false,
                minTeamSize = 1,
                maxTeamSize = 1,
                certificatesEnabled = false,
                submitForApproval = true,
                imageUrl = img1
            )
            vm.createEnhancedEvent(
                title = "Robotics Showcase",
                description = "Autonomous rover demo.",
                category = "Technology",
                secondaryCategories = emptyList(),
                tags = listOf("robotics"),
                eventType = "Demo",
                targetAudience = "All Students",
                department = "CSE",
                eligibleYears = emptyList(),
                venue = "Lab 2",
                buildingName = null,
                campusLocation = null,
                accessibilityInfo = null,
                capacity = 60,
                registrationDeadline = null,
                startAt = now + 172_800_000L,
                endAt = now + 176_400_000L,
                isTeamEvent = false,
                minTeamSize = 1,
                maxTeamSize = 1,
                certificatesEnabled = false,
                submitForApproval = true,
                imageUrl = img2
            )
            vm.createEnhancedEvent(
                title = "No Image Event",
                description = "Uses placeholder when URL is blank or deep link.",
                category = "Arts",
                secondaryCategories = emptyList(),
                tags = emptyList(),
                eventType = "Seminar",
                targetAudience = "All Students",
                department = "Arts",
                eligibleYears = emptyList(),
                venue = "Hall 1",
                buildingName = null,
                campusLocation = null,
                accessibilityInfo = null,
                capacity = 50,
                registrationDeadline = null,
                startAt = now + 259_200_000L,
                endAt = now + 262_800_000L,
                isTeamEvent = false,
                minTeamSize = 1,
                maxTeamSize = 1,
                certificatesEnabled = false,
                submitForApproval = true,
                imageUrl = "greenstage://event/123"
            )

            val owned = eventRepo.getOwnedCommunityEvents().getOrThrow()
            val e1 = owned.first { it.title == "Chess Blitz Night" }
            val e2 = owned.first { it.title == "Robotics Showcase" }
            val e3 = owned.first { it.title == "No Image Event" }

            assertEquals(img1, e1.imageUrl)
            assertEquals(img2, e2.imageUrl)
            assertNull(e3.imageUrl)

            // Editing event 1's image URL does not affect event 2
            val newImg1 = "https://images.unsplash.com/photo-1586165368502-1bad197a6461"
            eventRepo.updateEvent(e1.copy(imageUrl = newImg1)).getOrThrow()
            assertEquals(newImg1, eventRepo.getEvent(e1.id).getOrThrow().imageUrl)
            assertEquals(img2, eventRepo.getEvent(e2.id).getOrThrow().imageUrl)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
