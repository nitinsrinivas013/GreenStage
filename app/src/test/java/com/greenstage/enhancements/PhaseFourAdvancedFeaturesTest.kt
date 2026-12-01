package com.greenstage.enhancements

import com.greenstage.data.model.AccountType
import com.greenstage.data.model.AnnouncementPriority
import com.greenstage.data.model.AnnouncementTarget
import com.greenstage.data.source.mock.MockAnnouncementRepository
import com.greenstage.data.source.mock.MockAuthRepository
import com.greenstage.data.source.mock.MockCommunityRepository
import com.greenstage.data.source.mock.MockDataSource
import com.greenstage.data.source.mock.MockTeamRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhaseFourAdvancedFeaturesTest {

    @Test
    fun hackathonTeamFormationAndAudienceTargetedAnnouncements() = runBlocking {
        val ds = MockDataSource()
        val auth = MockAuthRepository(ds)
        val teamRepo = MockTeamRepository(ds)
        val commRepo = MockCommunityRepository(ds)
        val annRepo = MockAnnouncementRepository(ds)

        // Student 1 creates a team for demo-event-2 (which is a team hackathon event)
        val s1 = auth.registerStudent("Leader", "leader@uni.edu", "password123").getOrThrow()
        val team = teamRepo.createTeam(
            eventId = "demo-event-2",
            name = "EcoCoders",
            description = "Building smart energy tracker",
            requiredSkills = listOf("Kotlin", "Firebase"),
            preferredRoles = listOf("Android Dev", "UI Designer"),
            maxSize = 3
        ).getOrThrow()

        // Non-team event rejects team creation
        assertTrue(
            teamRepo.createTeam("demo-event-1", "Nope", "", emptyList(), emptyList(), 3).isFailure
        )

        // Student 2 requests to join; Leader accepts
        auth.logout().getOrThrow()
        val s2 = auth.registerStudent("Teammate", "mate@uni.edu", "password123").getOrThrow()
        teamRepo.requestToJoinTeam(team.id).getOrThrow()

        auth.logout().getOrThrow()
        auth.login("leader@uni.edu", "password123").getOrThrow()
        teamRepo.acceptJoinRequest(team.id, s2.id).getOrThrow()

        val updatedTeam = teamRepo.getTeamsForEvent("demo-event-2").getOrThrow().first { it.id == team.id }
        assertEquals(2, updatedTeam.memberIds.size)
        assertTrue(s2.id in updatedTeam.memberIds)

        // Organisation following
        commRepo.followOrganisation("demo-admin").getOrThrow()
        assertTrue("demo-admin" in commRepo.getFollowedOrganisationIds().getOrThrow())
        commRepo.unfollowOrganisation("demo-admin").getOrThrow()
        assertFalse("demo-admin" in commRepo.getFollowedOrganisationIds().getOrThrow())

        // University Admin publishes department-targeted announcement
        auth.logout().getOrThrow()
        auth.loginAsDemo(AccountType.UNIVERSITY_ADMIN).getOrThrow()
        val ann = annRepo.createAnnouncement(
            title = "CS Lab Maintenance",
            description = "Block A labs closed Saturday morning.",
            category = "Department",
            priority = AnnouncementPriority.IMPORTANT,
            expiresAt = System.currentTimeMillis() + 86_400_000L,
            targetAudience = AnnouncementTarget.DEPARTMENT,
            targetValue = "Computer Science & Engineering"
        ).getOrThrow()

        val csAnnouncements = annRepo.getActiveAnnouncements(department = "Computer Science & Engineering").getOrThrow()
        val mechAnnouncements = annRepo.getActiveAnnouncements(department = "Mechanical Engineering").getOrThrow()
        assertTrue(csAnnouncements.any { it.id == ann.id })
        assertFalse(mechAnnouncements.any { it.id == ann.id })
    }
}
