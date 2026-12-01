package com.greenstage.recommendation

import com.greenstage.ai.EventAiService
import com.greenstage.ai.LocalSemanticAiService
import com.greenstage.data.model.Event
import com.greenstage.data.model.EventApprovalStatus
import com.greenstage.data.model.User

data class RecommendedEvent(
    val event: Event,
    val score: Double,
    val matchReason: String,
    val matchedInterests: List<String> = emptyList(),
    val isSemanticMatch: Boolean = false
)

data class DiscoveryFeed(
    val recommended: List<RecommendedEvent> = emptyList(),
    val followedOrganisations: List<Event> = emptyList(),
    val trending: List<Event> = emptyList(),
    val upcoming: List<Event> = emptyList(),
    val allCampusEvents: List<Event> = emptyList()
)

class EventRecommendationEngine(
    private val aiService: EventAiService = LocalSemanticAiService()
) {

    fun buildDiscoveryFeed(
        events: List<Event>,
        student: User?,
        registeredEventIds: Set<String> = emptySet(),
        attendedEventIds: Set<String> = emptySet(),
        bookmarkedEventIds: Set<String> = emptySet(),
        registrationCounts: Map<String, Int> = emptyMap(),
        nowMillis: Long = System.currentTimeMillis()
    ): DiscoveryFeed {
        val visibleEvents = events.filter { event ->
            event.isPublished &&
                !event.isCancelled &&
                event.approvalStatus != EventApprovalStatus.CANCELLED &&
                event.approvalStatus != EventApprovalStatus.REJECTED
        }.sortedBy { it.startAt }

        val activeOrUpcoming = visibleEvents.filter { it.endAt > nowMillis }

        val recommended = if (student == null || !student.personalisedRecommendationsEnabled) {
            emptyList()
        } else {
            recommendEvents(
                events = activeOrUpcoming,
                student = student,
                registeredEventIds = registeredEventIds,
                attendedEventIds = attendedEventIds,
                bookmarkedEventIds = bookmarkedEventIds,
                registrationCounts = registrationCounts,
                nowMillis = nowMillis
            )
        }

        val followedIds = student?.followedOrganisationIds?.toSet() ?: emptySet()
        val followedEvents = if (followedIds.isEmpty()) {
            emptyList()
        } else {
            activeOrUpcoming.filter { it.communityId in followedIds }
        }

        val trending = activeOrUpcoming.sortedByDescending { event ->
            val regs = registrationCounts[event.id] ?: 0
            (regs * 3L) + event.viewCount
        }

        return DiscoveryFeed(
            recommended = recommended,
            followedOrganisations = followedEvents,
            trending = trending,
            upcoming = activeOrUpcoming,
            allCampusEvents = visibleEvents
        )
    }

    fun recommendEvents(
        events: List<Event>,
        student: User,
        registeredEventIds: Set<String> = emptySet(),
        attendedEventIds: Set<String> = emptySet(),
        bookmarkedEventIds: Set<String> = emptySet(),
        registrationCounts: Map<String, Int> = emptyMap(),
        nowMillis: Long = System.currentTimeMillis()
    ): List<RecommendedEvent> {
        val dismissedSet = student.dismissedEventIds.toSet()
        val interestedSet = student.interestedEventIds.toSet()
        val followedSet = student.followedOrganisationIds.toSet()

        // Learn softly from positive engagement without permanently suppressing any category
        val positiveCategoryCounts = mutableMapOf<String, Int>()
        val dismissedCategoryCounts = mutableMapOf<String, Int>()

        events.forEach { ev ->
            val catKey = ev.category.lowercase()
            if (ev.id in registeredEventIds || ev.id in attendedEventIds || ev.id in bookmarkedEventIds || ev.id in interestedSet) {
                positiveCategoryCounts[catKey] = (positiveCategoryCounts[catKey] ?: 0) + 1
            }
            if (ev.id in dismissedSet) {
                dismissedCategoryCounts[catKey] = (dismissedCategoryCounts[catKey] ?: 0) + 1
            }
        }

        return events.asSequence()
            .filter { event ->
                event.isPublished &&
                    !event.isCancelled &&
                    event.approvalStatus != EventApprovalStatus.CANCELLED &&
                    event.approvalStatus != EventApprovalStatus.COMPLETED &&
                    event.endAt > nowMillis &&
                    event.id !in dismissedSet &&
                    event.id !in registeredEventIds &&
                    isEligibleForYear(event, student.academicYear)
            }
            .map { event ->
                scoreEvent(
                    event = event,
                    student = student,
                    followedSet = followedSet,
                    interestedSet = interestedSet,
                    positiveCategoryCounts = positiveCategoryCounts,
                    dismissedCategoryCounts = dismissedCategoryCounts,
                    popularityCount = registrationCounts[event.id] ?: 0,
                    nowMillis = nowMillis
                )
            }
            .sortedByDescending { it.score }
            .toList()
    }

    private fun scoreEvent(
        event: Event,
        student: User,
        followedSet: Set<String>,
        interestedSet: Set<String>,
        positiveCategoryCounts: Map<String, Int>,
        dismissedCategoryCounts: Map<String, Int>,
        popularityCount: Int,
        nowMillis: Long
    ): RecommendedEvent {
        var score = 10.0
        val reasons = mutableListOf<String>()

        // 1. Rule-based direct category & tag overlap
        val studentInterestsLower = student.interests.map { it.lowercase() }
        val eventKeywords = (listOf(event.category) + event.secondaryCategories + event.tags + event.aiExtractedSkills)
            .map { it.lowercase() }

        val directMatches = student.interests.filter { interest ->
            val low = interest.lowercase()
            eventKeywords.any { kw -> kw == low || kw.contains(low) || low.contains(kw) }
        }
        if (directMatches.isNotEmpty()) {
            score += directMatches.size * 22.0
        }

        // 2. Semantic AI similarity (catches conceptual matches like Android Dev <-> Kotlin & Jetpack Compose)
        val semanticMatch = aiService.computeSemanticMatch(student.interests, event)
        if (semanticMatch.similarityScore > 0.15) {
            score += semanticMatch.similarityScore * 45.0
        }

        // 3. Department & Academic year relevance
        if (student.department.isNotBlank() &&
            (event.department.equals(student.department, ignoreCase = true) ||
                event.department.equals("Campus-Wide", ignoreCase = true))
        ) {
            score += 12.0
            if (event.department.equals(student.department, ignoreCase = true)) {
                reasons += "Matches your ${student.department} department"
            }
        }

        // 4. Followed organisation boost
        if (event.communityId in followedSet) {
            score += 18.0
            reasons += "From an organisation you follow"
        }

        // 5. Explicit "Interested" and historical category affinity
        if (event.id in interestedSet) {
            score += 15.0
        }
        val catAffinity = positiveCategoryCounts[event.category.lowercase()] ?: 0
        if (catAffinity > 0) {
            score += (catAffinity * 5.0).coerceAtMost(15.0)
        }
        // Soft attenuation for dismissed category (never 0 or blocked!)
        val catDismissals = dismissedCategoryCounts[event.category.lowercase()] ?: 0
        if (catDismissals > 0) {
            score -= (catDismissals * 3.0).coerceAtMost(12.0)
        }

        // 6. Freshness & timing (events happening within 7 days get an urgency boost)
        val hoursUntilStart = ((event.startAt - nowMillis) / 3_600_000.0).coerceAtLeast(0.0)
        val timingBoost = when {
            hoursUntilStart <= 24.0 -> 14.0
            hoursUntilStart <= 72.0 -> 10.0
            hoursUntilStart <= 168.0 -> 6.0
            else -> 2.0
        }
        score += timingBoost

        // 7. Popularity boost
        score += (popularityCount * 1.5 + event.viewCount * 0.2).coerceAtMost(12.0)

        val finalReason = when {
            semanticMatch.matchedConcepts.isNotEmpty() -> semanticMatch.explanation
            directMatches.isNotEmpty() -> "Recommended because you are interested in ${directMatches.take(2).joinToString(" & ")}."
            reasons.isNotEmpty() -> reasons.first()
            else -> "Trending upcoming ${event.category} event on campus."
        }

        return RecommendedEvent(
            event = event,
            score = score.coerceAtLeast(0.0),
            matchReason = finalReason,
            matchedInterests = (directMatches + semanticMatch.matchedConcepts).distinct(),
            isSemanticMatch = directMatches.isEmpty() && semanticMatch.matchedConcepts.isNotEmpty()
        )
    }

    private fun isEligibleForYear(event: Event, studentAcademicYear: String): Boolean {
        if (event.eligibleYears.isEmpty() ||
            event.eligibleYears.any { it.equals("All Years", ignoreCase = true) } ||
            studentAcademicYear.isBlank()
        ) {
            return true
        }
        return event.eligibleYears.any { it.equals(studentAcademicYear, ignoreCase = true) }
    }
}
