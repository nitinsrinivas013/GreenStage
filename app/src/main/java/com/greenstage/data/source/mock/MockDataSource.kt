package com.greenstage.data.source.mock

import com.greenstage.data.model.AccountType
import com.greenstage.data.model.AnnouncementPriority
import com.greenstage.data.model.AnnouncementTarget
import com.greenstage.data.model.AppNotification
import com.greenstage.data.model.Bookmark
import com.greenstage.data.model.CampusAnnouncement
import com.greenstage.data.model.Community
import com.greenstage.data.model.Event
import com.greenstage.data.model.EventApprovalStatus
import com.greenstage.data.model.EventCertificate
import com.greenstage.data.model.EventFeedback
import com.greenstage.data.model.EventModerationReport
import com.greenstage.data.model.EventTeam
import com.greenstage.data.model.OrganisationType
import com.greenstage.data.model.OrganiserVerificationRequest
import com.greenstage.data.model.Registration
import com.greenstage.data.model.User
import com.greenstage.data.model.VerificationStatus
import com.greenstage.data.repository.AuthState
import kotlinx.coroutines.flow.MutableStateFlow

internal class MockDataSource {

    val lock = Any()

    val users = mutableMapOf<String, User>()

    val passwordsByEmail = mutableMapOf<String, String>()

    val communities = mutableMapOf<String, Community>()

    val events = mutableMapOf<String, Event>()

    val registrations =
        mutableMapOf<String, MutableMap<String, Registration>>()

    val bookmarks =
        mutableMapOf<String, MutableMap<String, Bookmark>>()

    val verificationRequests =
        mutableMapOf<String, OrganiserVerificationRequest>()

    val moderationReports =
        mutableMapOf<String, EventModerationReport>()

    val feedbacks =
        mutableMapOf<String, EventFeedback>()

    val certificates =
        mutableMapOf<String, EventCertificate>()

    val teams =
        mutableMapOf<String, EventTeam>()

    val announcements =
        mutableMapOf<String, CampusAnnouncement>()

    val notifications =
        mutableMapOf<String, MutableList<AppNotification>>()

    var currentUserId: String? = null

    val authState = MutableStateFlow<AuthState>(
        AuthState.SignedOut
    )

    init {
        initDemoData()
    }

    private fun initDemoData() {
        val now = System.currentTimeMillis()

        // 1. Demo Student Account
        val demoStudent = User(
            id = "demo-student",
            name = "Demo Student",
            email = "student@greenstage.demo",
            accountType = AccountType.STUDENT,
            interests = listOf("Technology", "Workshop"),
            createdAt = now,
            updatedAt = now,
            department = "Computer Science & Engineering",
            academicYear = "3rd Year",
            onboardingCompleted = false
        )
        users[demoStudent.id] = demoStudent
        passwordsByEmail[demoStudent.email] = "demo123"

        // 2. Demo Organiser (Community Admin) Account
        val demoAdmin = User(
            id = "demo-admin",
            name = "Demo Organiser",
            email = "admin@greenstage.demo",
            accountType = AccountType.ADMIN,
            interests = emptyList(),
            createdAt = now,
            updatedAt = now,
            verificationStatus = VerificationStatus.VERIFIED,
            department = "Computer Science & Engineering"
        )
        users[demoAdmin.id] = demoAdmin
        passwordsByEmail[demoAdmin.email] = "demo123"

        // 3. Demo University Admin Account
        val demoUniversityAdmin = User(
            id = "demo-university-admin",
            name = "University Moderator",
            email = "uadmin@greenstage.demo",
            accountType = AccountType.UNIVERSITY_ADMIN,
            interests = emptyList(),
            createdAt = now,
            updatedAt = now,
            verificationStatus = VerificationStatus.VERIFIED
        )
        users[demoUniversityAdmin.id] = demoUniversityAdmin
        passwordsByEmail[demoUniversityAdmin.email] = "demo123"

        // 4. Demo Verified Organisation
        val demoCommunity = Community(
            id = demoAdmin.id,
            name = "Green Stage Tech Community",
            description = "The official developer & tech community showcasing workshops, hackathons, and tech talks.",
            category = "Technology",
            createdBy = demoAdmin.id,
            createdAt = now,
            updatedAt = now,
            organisationType = OrganisationType.TECHNICAL_SOCIETY,
            department = "Computer Science & Engineering",
            isVerified = true,
            verificationStatus = VerificationStatus.VERIFIED
        )
        communities[demoCommunity.id] = demoCommunity

        verificationRequests[demoAdmin.id] = OrganiserVerificationRequest(
            id = demoAdmin.id,
            organiserUid = demoAdmin.id,
            communityId = demoCommunity.id,
            fullName = demoAdmin.name,
            universityEmail = demoAdmin.email,
            universityIdNumber = "FAC-2026-041",
            department = "Computer Science & Engineering",
            organisationName = demoCommunity.name,
            organisationType = OrganisationType.TECHNICAL_SOCIETY,
            designation = "President",
            facultyCoordinatorName = "Dr. Ananya Rao",
            facultyCoordinatorEmail = "ananya.rao@university.edu",
            status = VerificationStatus.VERIFIED,
            submittedAt = now - 86_400_000L,
            reviewedAt = now - 43_200_000L,
            reviewedBy = demoUniversityAdmin.id
        )

        // 5. Sample Demo Events (all owned by demo-admin to preserve existing demo checks)
        val demoEvents = listOf(
            Event(
                id = "demo-event-1",
                title = "Building Your First Mobile Application with Kotlin and Jetpack Compose",
                description = "Hands-on deep dive into modern declarative UI on Android with Jetpack Compose, Material 3, and Kotlin Coroutines.",
                category = "Technology",
                venue = "Main Auditorium, Block A",
                startAt = now + 86_400_000L,
                endAt = now + 93_600_000L,
                imageUrl = null,
                communityId = demoCommunity.id,
                createdBy = demoAdmin.id,
                createdAt = now,
                updatedAt = now,
                isPublished = true,
                approvalStatus = EventApprovalStatus.PUBLISHED,
                secondaryCategories = listOf("Android Development", "Workshop"),
                tags = listOf("Kotlin", "Jetpack Compose", "Android", "Mobile"),
                eventType = "Workshop",
                department = "Computer Science & Engineering",
                capacity = 120,
                registrationDeadline = now + 82_800_000L,
                buildingName = "Academic Block A",
                campusLocation = "Central Campus Courtyard",
                accessibilityInfo = "Wheelchair ramp available at Gate 2; live captions provided.",
                certificatesEnabled = true,
                viewCount = 42L
            ),
            Event(
                id = "demo-event-2",
                title = "Green Tech Hackathon 2026",
                description = "Build sustainable technology solutions to reduce carbon footprint and promote green energy. Form teams of 2-4 builders!",
                category = "Hackathon",
                venue = "Innovation Lab 3",
                startAt = now + 172_800_000L,
                endAt = now + 259_200_000L,
                imageUrl = null,
                communityId = demoCommunity.id,
                createdBy = demoAdmin.id,
                createdAt = now,
                updatedAt = now,
                isPublished = true,
                approvalStatus = EventApprovalStatus.PUBLISHED,
                secondaryCategories = listOf("Sustainability", "Cloud Computing", "Entrepreneurship"),
                tags = listOf("Hackathon", "Sustainability", "Cloud", "Firebase"),
                eventType = "Hackathon",
                department = "Campus-Wide",
                capacity = 80,
                isTeamEvent = true,
                minTeamSize = 2,
                maxTeamSize = 4,
                buildingName = "Innovation Center",
                campusLocation = "North Tech Wing",
                accessibilityInfo = "Elevator access to 3rd floor.",
                certificatesEnabled = true,
                viewCount = 67L
            ),
            Event(
                id = "demo-event-3",
                title = "Introduction to Generative AI and LLMs",
                description = "Explore current trends in building AI applications, large language models, RAG pipelines, and on-device machine learning.",
                category = "Artificial Intelligence",
                venue = "Seminar Hall 2, Science Block",
                startAt = now + 345_600_000L,
                endAt = now + 352_800_000L,
                imageUrl = null,
                communityId = demoCommunity.id,
                createdBy = demoAdmin.id,
                createdAt = now,
                updatedAt = now,
                isPublished = true,
                approvalStatus = EventApprovalStatus.PUBLISHED,
                secondaryCategories = listOf("Machine Learning", "Research"),
                tags = listOf("Generative AI", "LLMs", "Machine Learning", "Python"),
                eventType = "Seminar",
                department = "Computer Science & Engineering",
                capacity = 150,
                buildingName = "Science Block",
                campusLocation = "East Campus Avenue",
                certificatesEnabled = true,
                viewCount = 55L
            ),
            Event(
                id = "demo-event-pending-1",
                title = "Campus Cybersecurity Capture The Flag",
                description = "Test your network security and ethical hacking skills in a friendly university-wide CTF challenge.",
                category = "Cybersecurity",
                venue = "CS Lab 204",
                startAt = now + 432_000_000L,
                endAt = now + 446_400_000L,
                imageUrl = null,
                communityId = demoCommunity.id,
                createdBy = demoAdmin.id,
                createdAt = now,
                updatedAt = now,
                isPublished = false,
                approvalStatus = EventApprovalStatus.SUBMITTED,
                secondaryCategories = listOf("Cloud Computing"),
                tags = listOf("Cybersecurity", "CTF", "Network Security"),
                eventType = "Competition",
                department = "Computer Science & Engineering",
                capacity = 60,
                buildingName = "CS Building",
                campusLocation = "North Campus",
                certificatesEnabled = true
            )
        )

        demoEvents.forEach { event ->
            events[event.id] = event
        }

        // 6. Demo Campus Announcement
        val announcement = CampusAnnouncement(
            id = "demo-announcement-1",
            title = "Spring Tech & Cultural Week Registrations Open",
            description = "Explore verified workshops, hackathons, and cultural showcases across all university departments this week.",
            category = "Campus Notice",
            priority = AnnouncementPriority.IMPORTANT,
            publishedAt = now - 3_600_000L,
            expiresAt = now + 604_800_000L,
            targetAudience = AnnouncementTarget.ENTIRE_UNIVERSITY,
            targetValue = "",
            createdBy = demoUniversityAdmin.id
        )
        announcements[announcement.id] = announcement
    }
}
