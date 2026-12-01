package com.greenstage.enhancements

import com.greenstage.ai.LocalSemanticAiService
import com.greenstage.data.model.AccountType
import com.greenstage.data.model.Event
import com.greenstage.data.model.EventApprovalStatus
import com.greenstage.data.model.User
import com.greenstage.data.source.mock.MockAuthRepository
import com.greenstage.data.source.mock.MockDataSource
import com.greenstage.data.source.mock.MockUserRepository
import com.greenstage.recommendation.EventRecommendationEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhaseTwoRecommendationTest {

    @Test
    fun studentOnboardingAndPreferencesPersistence() = runBlocking {
        val ds = MockDataSource()
        val auth = MockAuthRepository(ds)
        val userRepo = MockUserRepository(ds)

        val student = auth.registerStudent("Asha", "asha@uni.edu", "password123").getOrThrow()
        assertFalse(student.onboardingCompleted)

        userRepo.updateStudentPreferences(
            department = "Computer Science & Engineering",
            academicYear = "3rd Year",
            interests = listOf("Android Development", "Artificial Intelligence"),
            onboardingCompleted = true,
            personalisedRecommendationsEnabled = true,
            recommendationNotificationsEnabled = false,
            eventRemindersEnabled = true
        ).getOrThrow()

        val updated = userRepo.getCurrentUser().getOrThrow()
        assertTrue(updated.onboardingCompleted)
        assertEquals(listOf("Android Development", "Artificial Intelligence"), updated.interests)
        assertFalse(updated.recommendationNotificationsEnabled)
    }

    @Test
    fun aiEventAnalysisAndSemanticRecommendationsWorkWithoutExactKeywords() = runBlocking {
        val ai = LocalSemanticAiService()
        val engine = EventRecommendationEngine(ai)
        val now = System.currentTimeMillis()

        // AI categorisation & skill extraction
        val analysis = ai.analyzeEvent(
            title = "Building Your First Mobile Application with Kotlin and Jetpack Compose",
            description = "Learn declarative Android UI, Coroutines, and Material 3."
        )
        assertEquals("Android Development", analysis.suggestedPrimaryCategory)
        assertTrue(analysis.extractedSkills.contains("Kotlin"))
        assertTrue(analysis.summary.isNotBlank())

        // Semantic matching: student interested in "Android Development" discovers event tagged "Technology"
        val androidEvent = Event(
            id = "e-android",
            title = "Building Your First Mobile Application with Kotlin and Jetpack Compose",
            description = "Hands-on mobile UI workshop.",
            category = "Technology",
            venue = "Room 101",
            startAt = now + 86_400_000L,
            endAt = now + 90_000_000L,
            imageUrl = null,
            communityId = "demo-admin",
            createdBy = "demo-admin",
            createdAt = now,
            updatedAt = now,
            isPublished = true,
            approvalStatus = EventApprovalStatus.PUBLISHED
        )

        val aiAppEvent = Event(
            id = "e-llm",
            title = "Introduction to Generative AI and LLMs",
            description = "Build intelligent agents and RAG apps.",
            category = "Seminar",
            venue = "Hall B",
            startAt = now + 172_800_000L,
            endAt = now + 180_000_000L,
            imageUrl = null,
            communityId = "demo-admin",
            createdBy = "demo-admin",
            createdAt = now,
            updatedAt = now,
            isPublished = true,
            approvalStatus = EventApprovalStatus.PUBLISHED
        )

        val musicEvent = Event(
            id = "e-music",
            title = "Acoustic Evening Jam",
            description = "Live guitar and vocals.",
            category = "Music",
            venue = "Amphitheatre",
            startAt = now + 172_800_000L,
            endAt = now + 180_000_000L,
            imageUrl = null,
            communityId = "demo-admin",
            createdBy = "demo-admin",
            createdAt = now,
            updatedAt = now,
            isPublished = true,
            approvalStatus = EventApprovalStatus.PUBLISHED
        )

        val student = User(
            id = "s1",
            name = "Dev Student",
            email = "dev@uni.edu",
            accountType = AccountType.STUDENT,
            interests = listOf("Android Development", "building AI applications"),
            createdAt = now,
            updatedAt = now,
            onboardingCompleted = true
        )

        val recs = engine.recommendEvents(
            events = listOf(musicEvent, aiAppEvent, androidEvent),
            student = student,
            nowMillis = now
        )

        assertEquals(3, recs.size)
        // Tech events rank above Music, and carry human-readable explanations
        assertTrue(recs.first().event.id == "e-android" || recs.first().event.id == "e-llm")
        assertTrue(recs.first().matchReason.contains("Recommended", ignoreCase = true))
        assertEquals("e-music", recs.last().event.id)

        // Dismissing one Music event does NOT permanently hide other Music events
        val afterDismiss = engine.recommendEvents(
            events = listOf(musicEvent, musicEvent.copy(id = "e-music-2", title = "Campus Jazz Night"), androidEvent),
            student = student.copy(dismissedEventIds = listOf("e-music")),
            nowMillis = now
        )
        assertFalse(afterDismiss.any { it.event.id == "e-music" })
        assertTrue(afterDismiss.any { it.event.id == "e-music-2" })
    }
}
