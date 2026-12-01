package com.greenstage.enhancements

import com.greenstage.ai.LocalSemanticAiService
import com.greenstage.data.model.AccountType
import com.greenstage.data.model.Event
import com.greenstage.data.model.EventApprovalStatus
import com.greenstage.data.model.OrganisationType
import com.greenstage.data.model.OrganiserVerificationRequest
import com.greenstage.data.model.ReportReason
import com.greenstage.data.model.ReportStatus
import com.greenstage.data.model.VerificationStatus
import com.greenstage.data.source.mock.MockAuthRepository
import com.greenstage.data.source.mock.MockCommunityRepository
import com.greenstage.data.source.mock.MockDataSource
import com.greenstage.data.source.mock.MockEventRepository
import com.greenstage.data.source.mock.MockModerationRepository
import com.greenstage.data.source.mock.MockVerificationRepository
import com.greenstage.moderation.EventLegitimacyValidator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhaseOneTrustAndModerationTest {

    @Test
    fun organiserRegistrationStartsPendingAndRequiresUniversityAdminVerification() = runBlocking {
        val ds = MockDataSource()
        val auth = MockAuthRepository(ds)
        val verRepo = MockVerificationRepository(ds)
        val commRepo = MockCommunityRepository(ds)

        val reg = auth.registerCommunityAdmin(
            name = "Priya Lead",
            email = "priya@uni.edu",
            password = "password123",
            communityName = "AI Guild",
            communityDescription = "University AI club",
            communityCategory = "Technology"
        ).getOrThrow()

        // Newly registered organiser is NOT verified automatically
        assertEquals(VerificationStatus.PENDING, reg.user.verificationStatus)
        assertFalse(reg.community.isVerified)

        val submitted = verRepo.submitVerificationRequest(
            OrganiserVerificationRequest(
                id = reg.user.id,
                organiserUid = reg.user.id,
                communityId = reg.community.id,
                fullName = "Priya Lead",
                universityEmail = "priya@uni.edu",
                universityIdNumber = "STU-2026-99",
                department = "Computer Science & Engineering",
                organisationName = "AI Guild",
                organisationType = OrganisationType.TECHNICAL_SOCIETY,
                designation = "President",
                facultyCoordinatorName = "Dr. Sen",
                facultyCoordinatorEmail = "sen@uni.edu",
                submittedAt = System.currentTimeMillis()
            )
        ).getOrThrow()
        assertEquals(VerificationStatus.PENDING, submitted.status)

        // Organiser cannot approve themselves
        assertTrue(verRepo.approveOrganiser(reg.user.id).isFailure)

        // University Admin approves organiser
        auth.logout().getOrThrow()
        auth.loginAsDemo(AccountType.UNIVERSITY_ADMIN).getOrThrow()
        verRepo.approveOrganiser(reg.user.id, "Verified credentials").getOrThrow()

        val updatedCommunity = commRepo.getCommunityById(reg.community.id).getOrThrow()
        assertTrue(updatedCommunity.isVerified)
        assertEquals(VerificationStatus.VERIFIED, updatedCommunity.verificationStatus)

        // University Admin can suspend and reinstate
        verRepo.suspendOrganiser(reg.user.id, "Policy check").getOrThrow()
        assertEquals(VerificationStatus.SUSPENDED, ds.users[reg.user.id]?.verificationStatus)

        verRepo.reinstateOrganiser(reg.user.id).getOrThrow()
        assertEquals(VerificationStatus.VERIFIED, ds.users[reg.user.id]?.verificationStatus)
    }

    @Test
    fun eventApprovalWorkflowAndDeterministicPlusAiModeration() = runBlocking {
        val ds = MockDataSource()
        val auth = MockAuthRepository(ds)
        val verRepo = MockVerificationRepository(ds)
        val eventRepo = MockEventRepository(ds)
        val modRepo = MockModerationRepository(ds)
        val ai = LocalSemanticAiService()

        // Register unverified organiser & create draft event
        val org = auth.registerCommunityAdmin(
            "Rohan", "rohan@uni.edu", "password123",
            "Robotics Club", "Build hardware", "Robotics"
        ).getOrThrow()

        val now = System.currentTimeMillis()
        val draftEvent = Event(
            id = "ev-approval-1",
            title = "Arduino Robotics Bootcamp",
            description = "Hands on workshop building autonomous robots with Arduino and sensors.",
            category = "Robotics",
            venue = "Innovation Lab 3",
            startAt = now + 86_400_000L,
            endAt = now + 93_600_000L,
            imageUrl = null,
            communityId = org.community.id,
            createdBy = org.user.id,
            createdAt = now,
            updatedAt = now,
            isPublished = false,
            approvalStatus = EventApprovalStatus.DRAFT
        )
        eventRepo.createEvent(draftEvent).getOrThrow()
        eventRepo.submitForApproval(draftEvent.id).getOrThrow()
        assertEquals(EventApprovalStatus.SUBMITTED, ds.events[draftEvent.id]?.approvalStatus)

        // Deterministic check detects unverified organiser & suspicious URL
        val suspicious = draftEvent.copy(description = "Join now via http://bit.ly/free-cash to earn money fast!!!")
        val detResult = EventLegitimacyValidator.validate(suspicious, VerificationStatus.PENDING, ds.events.values.toList(), now)
        assertTrue(detResult.warnings.any { it.contains("shortened") || it.contains("unverified") })
        val aiMod = ai.assessModeration(suspicious, ds.events.values.toList())
        assertTrue(aiMod.spamRiskScore > 0)

        // University Admin cannot approve while organiser is still unverified
        auth.logout().getOrThrow()
        auth.loginAsDemo(AccountType.UNIVERSITY_ADMIN).getOrThrow()
        assertTrue(
            eventRepo.updateApprovalStatus(draftEvent.id, EventApprovalStatus.APPROVED, publishImmediately = true).isFailure
        )

        // Verify organiser, request changes, then approve & publish
        ds.users[org.user.id] = ds.users[org.user.id]!!.copy(verificationStatus = VerificationStatus.VERIFIED)
        eventRepo.updateApprovalStatus(draftEvent.id, EventApprovalStatus.NEEDS_CHANGES, "Add room number").getOrThrow()
        assertEquals(EventApprovalStatus.NEEDS_CHANGES, ds.events[draftEvent.id]?.approvalStatus)

        eventRepo.updateApprovalStatus(draftEvent.id, EventApprovalStatus.APPROVED, "Looks good", publishImmediately = true).getOrThrow()
        assertTrue(ds.events[draftEvent.id]?.isPublished == true)
        assertEquals(EventApprovalStatus.PUBLISHED, ds.events[draftEvent.id]?.approvalStatus)

        // Student reports event and University Admin resolves report
        auth.logout().getOrThrow()
        auth.loginAsDemo(AccountType.STUDENT).getOrThrow()
        val reportId = modRepo.reportEvent(draftEvent.id, ReportReason.INCORRECT_INFORMATION, "Room number changed").getOrThrow()

        auth.logout().getOrThrow()
        auth.loginAsDemo(AccountType.UNIVERSITY_ADMIN).getOrThrow()
        val reports = modRepo.getAllReports().getOrThrow()
        assertTrue(reports.any { it.id == reportId })
        modRepo.resolveReport(reportId, ReportStatus.RESOLVED, "Updated room details").getOrThrow()
        assertEquals(ReportStatus.RESOLVED, ds.moderationReports[reportId]?.status)
    }
}
