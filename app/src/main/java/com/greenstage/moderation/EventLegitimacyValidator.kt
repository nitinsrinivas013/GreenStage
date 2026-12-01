package com.greenstage.moderation

import com.greenstage.data.model.Event
import com.greenstage.data.model.VerificationStatus

data class LegitimacyCheckResult(
    val isValidForSubmission: Boolean,
    val blockingIssues: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    val riskScore: Int = 0
) {
    val allFlags: List<String>
        get() = blockingIssues.map { "BLOCKING: $it" } + warnings.map { "WARNING: $it" }
}

object EventLegitimacyValidator {

    private val SUSPICIOUS_URL_PATTERNS = listOf(
        "bit.ly/", "tinyurl.com/", "t.co/", "goo.gl/", "is.gd/", "rb.gy/", "http://"
    )

    private val URL_REGEX = Regex("https?://[^\\s]+", RegexOption.IGNORE_CASE)

    fun validate(
        event: Event,
        organiserVerificationStatus: VerificationStatus,
        existingEvents: List<Event>,
        nowMillis: Long = System.currentTimeMillis()
    ): LegitimacyCheckResult {
        val blocking = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        var risk = 0

        if (event.title.trim().length < 3) {
            blocking += "Event title is too short (minimum 3 characters)."
            risk += 25
        }
        if (event.description.trim().length < 15) {
            blocking += "Event description must be at least 15 characters."
            risk += 20
        }
        if (event.category.isBlank()) {
            blocking += "Primary event category is required."
            risk += 15
        }
        if (event.venue.isBlank()) {
            blocking += "Event venue is required."
            risk += 15
        }
        if (event.endAt <= event.startAt) {
            blocking += "Event end time must be after start time."
            risk += 25
        }
        if (event.startAt < nowMillis - 300_000L) {
            blocking += "Event start time cannot be in the past."
            risk += 20
        }

        event.registrationDeadline?.let { deadline ->
            if (deadline > event.startAt) {
                blocking += "Registration deadline cannot be after the event starts."
                risk += 20
            } else if (deadline < nowMillis - 300_000L) {
                warnings += "Registration deadline is already in the past."
                risk += 10
            }
        }

        event.capacity?.let { cap ->
            if (cap <= 0) {
                blocking += "Event capacity must be greater than zero."
                risk += 15
            }
        }

        when (organiserVerificationStatus) {
            VerificationStatus.SUSPENDED -> {
                blocking += "Organiser account is currently suspended."
                risk += 50
            }
            VerificationStatus.REJECTED -> {
                warnings += "Organiser verification was previously rejected; admin review required."
                risk += 35
            }
            VerificationStatus.PENDING -> {
                warnings += "Organiser verification is still pending."
                risk += 25
            }
            VerificationStatus.VERIFIED -> Unit
        }

        val combinedText = "${event.title} ${event.description}"
        val urls = URL_REGEX.findAll(combinedText).map { it.value.lowercase() }.toList()
        val suspiciousUrls = urls.filter { url ->
            SUSPICIOUS_URL_PATTERNS.any { pattern -> url.contains(pattern) }
        }
        if (suspiciousUrls.isNotEmpty()) {
            warnings += "Contains unverified/shortened or insecure external links: ${suspiciousUrls.joinToString(", ")}"
            risk += 25
        }

        val normalizedTitle = normalize(event.title)
        val normalizedVenue = normalize(event.venue)
        val otherEvents = existingEvents.filter { it.id != event.id && !it.isCancelled }

        val duplicate = otherEvents.firstOrNull { other ->
            val titleMatch = normalize(other.title) == normalizedTitle ||
                jaccardTokens(other.title, event.title) >= 0.75
            val closeInTime = kotlin.math.abs(other.startAt - event.startAt) <= 86_400_000L
            titleMatch && closeInTime
        }
        if (duplicate != null) {
            warnings += "Potential duplicate submission of '${duplicate.title}'."
            risk += 30
        }

        val venueConflict = otherEvents.firstOrNull { other ->
            normalizedVenue.isNotBlank() &&
                normalize(other.venue) == normalizedVenue &&
                !normalizedVenue.contains("online") &&
                !normalizedVenue.contains("virtual") &&
                other.startAt < event.endAt &&
                other.endAt > event.startAt
        }
        if (venueConflict != null) {
            warnings += "Schedule conflict at '${event.venue}' with '${venueConflict.title}'."
            risk += 25
        }

        return LegitimacyCheckResult(
            isValidForSubmission = blocking.isEmpty(),
            blockingIssues = blocking,
            warnings = warnings,
            riskScore = risk.coerceIn(0, 100)
        )
    }

    private fun normalize(text: String): String =
        text.lowercase().replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()

    private fun jaccardTokens(a: String, b: String): Double {
        val ta = normalize(a).split(" ").filter { it.length > 2 }.toSet()
        val tb = normalize(b).split(" ").filter { it.length > 2 }.toSet()
        if (ta.isEmpty() || tb.isEmpty()) return 0.0
        val intersection = ta.intersect(tb).size.toDouble()
        val union = ta.union(tb).size.toDouble()
        return intersection / union
    }
}
