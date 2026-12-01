package com.greenstage.data.seed

import com.greenstage.data.model.AccountType
import com.greenstage.data.model.Event
import com.greenstage.data.model.EventApprovalStatus
import com.greenstage.data.model.User
import com.greenstage.data.repository.EventRepository

data class DemoSeedReport(
    val createdCount: Int,
    val skippedExistingCount: Int,
    val failedCount: Int,
    val publishedDirectly: Boolean
)

/**
 * Idempotent campus demonstration event seeder.
 * Uses stable IDs (`demo_seed_01`..`demo_seed_16`) and a `"demo-seed"` tag marker
 * so repeated runs never duplicate events or overwrite genuine user events.
 */
object DemoEventSeeder {

    const val DEMO_TAG = "demo-seed"

    fun buildDemoEvents(
        communityId: String,
        createdBy: String,
        nowMillis: Long = System.currentTimeMillis(),
        publishDirectly: Boolean = true
    ): List<Event> {
        val hour = 3_600_000L
        val day = 24 * hour
        val approval = if (publishDirectly) EventApprovalStatus.APPROVED else EventApprovalStatus.SUBMITTED

        data class Spec(
            val id: String,
            val title: String,
            val description: String,
            val category: String,
            val secondary: List<String>,
            val tags: List<String>,
            val eventType: String,
            val targetAudience: String,
            val department: String,
            val venue: String,
            val building: String,
            val location: String,
            val capacity: Int,
            val dayOffset: Int,
            val durationHours: Int,
            val isTeam: Boolean = false,
            val certificates: Boolean = true
        )

        val specs = listOf(
            Spec(
                id = "demo_seed_01",
                title = "Jetpack Compose & Material 3 Hands-On Workshop",
                description = "Build responsive campus Android UIs using Jetpack Compose, state hoisting, and Material 3 components. Bring a laptop with Android Studio installed.",
                category = "Technical Workshop",
                secondary = listOf("Android Development", "Mobile Engineering"),
                tags = listOf(DEMO_TAG, "android", "compose", "kotlin", "workshop"),
                eventType = "Workshop",
                targetAudience = "All Students",
                department = "Computer Science & Engineering",
                venue = "CS Lab 302",
                building = "Turing Block",
                location = "North Campus",
                capacity = 60,
                dayOffset = 1,
                durationHours = 3
            ),
            Spec(
                id = "demo_seed_02",
                title = "GreenHack 24-Hour Sustainability Hackathon",
                description = "Form teams of 2 to 4 to prototype campus sustainability, smart energy, or waste-reduction apps. Mentors, midnight snacks, and jury prizes included.",
                category = "Hackathon",
                secondary = listOf("Cloud Computing", "Entrepreneurship"),
                tags = listOf(DEMO_TAG, "hackathon", "sustainability", "team", "coding"),
                eventType = "Hackathon",
                targetAudience = "Undergraduate & Postgraduate",
                department = "All Departments",
                venue = "Main Innovation Arena",
                building = "Central Atrium",
                location = "Central Campus",
                capacity = 160,
                dayOffset = 2,
                durationHours = 24,
                isTeam = true
            ),
            Spec(
                id = "demo_seed_03",
                title = "Docker, Containers & CI/CD Zero-to-Hero Lab",
                description = "Learn how to containerise web backends, write clean Dockerfiles, and automate unit tests in GitHub Actions during this guided evening lab.",
                category = "Coding Bootcamp",
                secondary = listOf("Cloud Computing", "Web Development"),
                tags = listOf(DEMO_TAG, "devops", "docker", "cicd", "cloud"),
                eventType = "Bootcamp",
                targetAudience = "All Students",
                department = "Information Technology",
                venue = "Systems Lab B",
                building = "Ada Lovelace Wing",
                location = "North Campus",
                capacity = 50,
                dayOffset = 3,
                durationHours = 3
            ),
            Spec(
                id = "demo_seed_04",
                title = "Spring Twilight Acoustic & Indie Music Night",
                description = "An open-air evening showcase featuring student acoustic bands, solo vocalists, and indie ensembles under the amphitheatre lights.",
                category = "Cultural & Arts",
                secondary = listOf("Music", "Cultural Activities"),
                tags = listOf(DEMO_TAG, "music", "acoustic", "cultural", "concert"),
                eventType = "Cultural Show",
                targetAudience = "All Students",
                department = "Cultural Council",
                venue = "Open Air Amphitheatre",
                building = "Student Activity Centre",
                location = "South Lawn",
                capacity = 300,
                dayOffset = 4,
                durationHours = 3,
                certificates = false
            ),
            Spec(
                id = "demo_seed_05",
                title = "Capture The Flag: Campus Cybersecurity Showdown",
                description = "Test your web exploitation, cryptography, forensics, and reverse engineering skills in a beginner-friendly jeopardy-style CTF competition.",
                category = "Competition",
                secondary = listOf("Cybersecurity", "Networking"),
                tags = listOf(DEMO_TAG, "cybersecurity", "ctf", "security", "competition"),
                eventType = "Competition",
                targetAudience = "All Students",
                department = "Computer Science & Engineering",
                venue = "Auditorium Annex 1",
                building = "Cyber Security Centre",
                location = "East Campus",
                capacity = 100,
                dayOffset = 5,
                durationHours = 4,
                isTeam = true
            ),
            Spec(
                id = "demo_seed_06",
                title = "SDE & Product Internships Alumni Panel",
                description = "Final-year students and recent alumni share practical advice on DSA preparation, system design interviews, open-source portfolios, and internship applications.",
                category = "Career & Placement",
                secondary = listOf("Career Development", "Software Engineering"),
                tags = listOf(DEMO_TAG, "career", "internships", "placement", "alumni"),
                eventType = "Panel Talk",
                targetAudience = "2nd, 3rd & Final Year",
                department = "Training & Placement Cell",
                venue = "Main Seminar Hall",
                building = "Academic Block A",
                location = "Central Campus",
                capacity = 200,
                dayOffset = 6,
                durationHours = 2
            ),
            Spec(
                id = "demo_seed_07",
                title = "Founder's Den: Campus Startup Pitch Night",
                description = "Six student-led early-stage startups pitch their prototypes to campus incubator mentors and angel alumni for micro-grant seed funding.",
                category = "Entrepreneurship",
                secondary = listOf("Startups", "Design"),
                tags = listOf(DEMO_TAG, "startup", "pitch", "entrepreneurship", "innovation"),
                eventType = "Pitch Night",
                targetAudience = "All Students",
                department = "E-Cell Incubator",
                venue = "Incubation Lounge",
                building = "Innovation Hub",
                location = "West Campus",
                capacity = 90,
                dayOffset = 7,
                durationHours = 3
            ),
            Spec(
                id = "demo_seed_08",
                title = "Inter-Department Futsal Knockout Cup",
                description = "Five-a-side high-intensity futsal tournament across all engineering and science departments. Register your squad before slots fill up!",
                category = "Sports & Fitness",
                secondary = listOf("Sports", "Team Athletics"),
                tags = listOf(DEMO_TAG, "futsal", "sports", "tournament", "fitness"),
                eventType = "Tournament",
                targetAudience = "All Students",
                department = "Department of Physical Education",
                venue = "Indoor Sports Complex Court 1",
                building = "Athletics Pavilion",
                location = "South Campus",
                capacity = 120,
                dayOffset = 8,
                durationHours = 5,
                isTeam = true
            ),
            Spec(
                id = "demo_seed_09",
                title = "Applied LLM Safety & Agentic Systems Colloquium",
                description = "Guest lecture by visiting ML researchers exploring tool-use reliability, evaluation benchmarks, and guardrails for campus AI assistants.",
                category = "Guest Lecture",
                secondary = listOf("Artificial Intelligence", "Machine Learning", "Research"),
                tags = listOf(DEMO_TAG, "ai", "llm", "research", "seminar"),
                eventType = "Seminar",
                targetAudience = "All Students",
                department = "AI & Data Science",
                venue = "Lecture Theatre 101",
                building = "Science & Research Block",
                location = "North Campus",
                capacity = 180,
                dayOffset = 9,
                durationHours = 2
            ),
            Spec(
                id = "demo_seed_10",
                title = "Robotics Club Autonomous Rover Live Demo",
                description = "See the student rover team's ROS2 navigation stack, LiDAR mapping, and obstacle avoidance live on the outdoor test track.",
                category = "Club Meetup",
                secondary = listOf("Robotics", "Electronics"),
                tags = listOf(DEMO_TAG, "robotics", "ros2", "hardware", "demo"),
                eventType = "Club Meetup",
                targetAudience = "All Students",
                department = "Mechanical & Mechatronics",
                venue = "Robotics Courtyard",
                building = "Workshop Hangar",
                location = "East Campus",
                capacity = 75,
                dayOffset = 10,
                durationHours = 2,
                certificates = false
            ),
            Spec(
                id = "demo_seed_11",
                title = "Monochrome & Street Photography Exhibition",
                description = "Curated campus gallery showcasing 40 student photographs alongside a golden-hour framing walk and Lightroom editing Q&A.",
                category = "Cultural & Arts",
                secondary = listOf("Photography", "Design"),
                tags = listOf(DEMO_TAG, "photography", "exhibition", "arts", "gallery"),
                eventType = "Exhibition",
                targetAudience = "All Students",
                department = "Fine Arts & Media Society",
                venue = "Gallery Hall 2",
                building = "Student Activity Centre",
                location = "South Lawn",
                capacity = 140,
                dayOffset = 11,
                durationHours = 4,
                certificates = false
            ),
            Spec(
                id = "demo_seed_12",
                title = "Technical Resume Clinic & Mock Interviews",
                description = "One-on-one 20-minute resume reviews and behavioural + technical mock interviews conducted by placement coordinators and senior peers.",
                category = "Career & Placement",
                secondary = listOf("Career Development"),
                tags = listOf(DEMO_TAG, "resume", "interview", "career", "mentoring"),
                eventType = "Clinic",
                targetAudience = "3rd & Final Year",
                department = "Training & Placement Cell",
                venue = "Career Counselling Rooms 1-4",
                building = "Admin & Placement Wing",
                location = "Central Campus",
                capacity = 45,
                dayOffset = 12,
                durationHours = 3
            ),
            Spec(
                id = "demo_seed_13",
                title = "Dawn 5K Campus Fun Run & Mobility Session",
                description = "Start Saturday fresh with a guided warm-up, scenic 5K loop around the botanical avenue, hydration stations, and cooldown stretch.",
                category = "Sports & Fitness",
                secondary = listOf("Sports", "Wellness"),
                tags = listOf(DEMO_TAG, "running", "5k", "fitness", "wellness"),
                eventType = "Fitness Event",
                targetAudience = "All Students",
                department = "Athletics & Wellness Club",
                venue = "Main Track Starting Gate",
                building = "University Stadium",
                location = "South Campus",
                capacity = 250,
                dayOffset = 13,
                durationHours = 2,
                certificates = false
            ),
            Spec(
                id = "demo_seed_14",
                title = "Debate Society: AI & Academic Integrity Motion",
                description = "British Parliamentary exhibition debate and open-floor student forum examining generative AI policies in university coursework and research.",
                category = "Clubs & Social",
                secondary = listOf("Debate", "Research"),
                tags = listOf(DEMO_TAG, "debate", "speaking", "policy", "club"),
                eventType = "Forum",
                targetAudience = "All Students",
                department = "Literary & Debate Society",
                venue = "Humanities Seminar Room 204",
                building = "Tagore Block",
                location = "West Campus",
                capacity = 80,
                dayOffset = 14,
                durationHours = 2
            ),
            Spec(
                id = "demo_seed_15",
                title = "Undergraduate Research Symposium & Poster Showcase",
                description = "Explore 25 peer-reviewed student research posters spanning bioinformatics, sustainable materials, computer vision, and clean energy.",
                category = "Research & Seminar",
                secondary = listOf("Research", "Machine Learning"),
                tags = listOf(DEMO_TAG, "research", "posters", "symposium", "academic"),
                eventType = "Symposium",
                targetAudience = "All Students",
                department = "Office of Undergraduate Research",
                venue = "Central Library Foyer",
                building = "Knowledge Commons",
                location = "Central Campus",
                capacity = 220,
                dayOffset = 16,
                durationHours = 4
            ),
            Spec(
                id = "demo_seed_16",
                title = "Open Source & Linux Installfest Meetup",
                description = "Get help dual-booting Linux, configuring Git/SSH, and picking your first good-first-issue across student-maintained campus open-source tools.",
                category = "Technical Workshop",
                secondary = listOf("Web Development", "Cloud Computing"),
                tags = listOf(DEMO_TAG, "opensource", "linux", "git", "meetup"),
                eventType = "Meetup",
                targetAudience = "All Students",
                department = "Free & Open Source Club",
                venue = "CS Collaboration Pod",
                building = "Turing Block",
                location = "North Campus",
                capacity = 55,
                dayOffset = 18,
                durationHours = 3
            )
        )

        return specs.map { s ->
            val startAt = nowMillis + s.dayOffset * day + 10 * hour
            val endAt = startAt + s.durationHours * hour
            Event(
                id = s.id,
                title = s.title,
                description = s.description,
                category = s.category,
                venue = s.venue,
                startAt = startAt,
                endAt = endAt,
                imageUrl = null,
                communityId = communityId,
                createdBy = createdBy,
                createdAt = nowMillis,
                updatedAt = nowMillis,
                isPublished = publishDirectly,
                approvalStatus = approval,
                secondaryCategories = s.secondary,
                tags = s.tags,
                eventType = s.eventType,
                targetAudience = s.targetAudience,
                department = s.department,
                eligibleYears = listOf("1st Year", "2nd Year", "3rd Year", "4th Year"),
                capacity = s.capacity,
                registrationDeadline = startAt - 2 * hour,
                buildingName = s.building,
                campusLocation = s.location,
                accessibilityInfo = "Step-free access available",
                isTeamEvent = s.isTeam,
                minTeamSize = if (s.isTeam) 2 else 1,
                maxTeamSize = if (s.isTeam) 4 else 1,
                certificatesEnabled = s.certificates
            )
        }
    }

    /**
     * Idempotently seeds demo events into [eventRepository].
     * Checks existing events first so already-present demo IDs or genuine events are never overwritten.
     */
    suspend fun seedIfMissing(
        eventRepository: EventRepository,
        currentUser: User,
        communityId: String = currentUser.id,
        nowMillis: Long = System.currentTimeMillis()
    ): DemoSeedReport {
        val publishDirectly = currentUser.accountType == AccountType.UNIVERSITY_ADMIN
        val candidates = buildDemoEvents(
            communityId = communityId,
            createdBy = currentUser.id,
            nowMillis = nowMillis,
            publishDirectly = publishDirectly
        )

        var created = 0
        var skipped = 0
        var failed = 0

        for (event in candidates) {
            val existing = eventRepository.getEvent(event.id)
            if (existing.isSuccess) {
                skipped++
                continue
            }
            val res = eventRepository.createEvent(event)
            if (res.isSuccess) {
                created++
            } else {
                failed++
            }
        }

        return DemoSeedReport(
            createdCount = created,
            skippedExistingCount = skipped,
            failedCount = failed,
            publishedDirectly = publishDirectly
        )
    }
}
