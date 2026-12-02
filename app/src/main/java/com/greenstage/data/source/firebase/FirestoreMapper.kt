package com.greenstage.data.source.firebase

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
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
import com.greenstage.data.model.NotificationType
import com.greenstage.data.model.OrganisationType
import com.greenstage.data.model.OrganiserVerificationRequest
import com.greenstage.data.model.Registration
import com.greenstage.data.model.RegistrationStatus
import com.greenstage.data.model.ReportReason
import com.greenstage.data.model.ReportStatus
import com.greenstage.data.model.User
import com.greenstage.data.model.VerificationStatus
import java.util.Date

object FirestoreMapper {

    fun Long.toTimestamp(): Timestamp {
        return Timestamp(Date(this))
    }

    fun DocumentSnapshot.toEpochMillis(field: String): Long {
        val timestamp = getTimestamp(field)
        if (timestamp != null) {
            return timestamp.toDate().time
        }
        val longVal = getLong(field)
        if (longVal != null) {
            return longVal
        }
        error("Required timestamp field '$field' is missing or malformed.")
    }

    fun DocumentSnapshot.toOptionalEpochMillis(field: String): Long? {
        val timestamp = getTimestamp(field)
        if (timestamp != null) return timestamp.toDate().time
        return getLong(field)
    }

    private fun DocumentSnapshot.stringList(field: String): List<String> {
        @Suppress("UNCHECKED_CAST")
        return (get(field) as? List<*>)?.filterIsInstance<String>() ?: emptyList()
    }

    private fun DocumentSnapshot.stringMap(field: String): Map<String, String> {
        val raw = get(field) as? Map<*, *> ?: return emptyMap()
        return raw.entries.mapNotNull { (k, v) ->
            val ks = k as? String
            val vs = v as? String
            if (ks != null && vs != null) ks to vs else null
        }.toMap()
    }

    fun DocumentSnapshot.toUser(uid: String): User? {
        if (!exists()) return null
        val name = getString("name") ?: return null
        val email = getString("email") ?: return null
        val accountTypeStr = getString("accountType") ?: return null
        val accountType = when (accountTypeStr.lowercase()) {
            "student" -> AccountType.STUDENT
            "admin" -> AccountType.ADMIN
            "university_admin" -> AccountType.UNIVERSITY_ADMIN
            else -> return null
        }
        val interests = stringList("interests")
        val createdAt = toEpochMillis("createdAt")
        val updatedAt = toEpochMillis("updatedAt")
        val verificationStatus = when (getString("verificationStatus")?.lowercase()) {
            "verified" -> VerificationStatus.VERIFIED
            "rejected" -> VerificationStatus.REJECTED
            "suspended" -> VerificationStatus.SUSPENDED
            else -> VerificationStatus.PENDING
        }

        return User(
            id = uid,
            name = name,
            email = email,
            accountType = accountType,
            interests = interests,
            createdAt = createdAt,
            updatedAt = updatedAt,
            verificationStatus = verificationStatus,
            department = getString("department") ?: "",
            academicYear = getString("academicYear") ?: "",
            onboardingCompleted = getBoolean("onboardingCompleted") ?: false,
            personalisedRecommendationsEnabled = getBoolean("personalisedRecommendationsEnabled") ?: true,
            recommendationNotificationsEnabled = getBoolean("recommendationNotificationsEnabled") ?: true,
            eventRemindersEnabled = getBoolean("eventRemindersEnabled") ?: true,
            followedOrganisationIds = stringList("followedOrganisationIds"),
            dismissedEventIds = stringList("dismissedEventIds"),
            interestedEventIds = stringList("interestedEventIds"),
            fcmToken = getString("fcmToken"),
            idCardStatus = runCatching {
                com.greenstage.data.model.IdCardStatus.valueOf(
                    getString("idCardStatus")?.uppercase() ?: "NOT_UPLOADED"
                )
            }.getOrDefault(com.greenstage.data.model.IdCardStatus.NOT_UPLOADED),
            idCardUploadedAt = getTimestamp("idCardUploadedAt")?.toDate()?.time ?: getLong("idCardUploadedAt"),
            idCardStorageType = getString("idCardStorageType"),
            idCardImageReference = getString("idCardImageReference")
        )
    }

    fun DocumentSnapshot.toCommunity(communityId: String): Community? {
        if (!exists()) return null
        val name = getString("name") ?: return null
        val description = getString("description") ?: return null
        val category = getString("category") ?: return null
        val createdBy = getString("createdBy") ?: return null
        val createdAt = toEpochMillis("createdAt")
        val updatedAt = toEpochMillis("updatedAt")

        val orgType = runCatching {
            OrganisationType.valueOf(getString("organisationType") ?: OrganisationType.STUDENT_CLUB.name)
        }.getOrDefault(OrganisationType.STUDENT_CLUB)

        val verStatus = when (getString("verificationStatus")?.lowercase()) {
            "verified" -> VerificationStatus.VERIFIED
            "rejected" -> VerificationStatus.REJECTED
            "suspended" -> VerificationStatus.SUSPENDED
            else -> VerificationStatus.PENDING
        }

        return Community(
            id = communityId,
            name = name,
            description = description,
            category = category,
            createdBy = createdBy,
            createdAt = createdAt,
            updatedAt = updatedAt,
            organisationType = orgType,
            department = getString("department") ?: "",
            logoUrl = getString("logoUrl"),
            isVerified = getBoolean("isVerified") ?: false,
            verificationStatus = verStatus,
            associatedOrganiserIds = stringList("associatedOrganiserIds").ifEmpty { listOf(createdBy) },
            followerCount = getLong("followerCount") ?: 0L
        )
    }

    fun DocumentSnapshot.toEvent(id: String): Event? {
        if (!exists()) return null
        val title = getString("title") ?: return null
        val description = getString("description") ?: return null
        val category = getString("category") ?: return null
        val venue = getString("venue") ?: return null
        val startAt = toOptionalEpochMillis("startDateTime") ?: toOptionalEpochMillis("startAt") ?: 0L
        val endAt = toOptionalEpochMillis("endDateTime") ?: toOptionalEpochMillis("endAt") ?: 0L
        val imageUrl = getString("imageUrl")
        val communityId = getString("communityId") ?: return null
        val createdBy = getString("createdBy") ?: return null
        val createdAt = toEpochMillis("createdAt")
        val updatedAt = toEpochMillis("updatedAt")
        val isPublished = getBoolean("isPublished") ?: false

        val approvalStatus = runCatching {
            val raw = getString("approvalStatus")
            if (raw != null) EventApprovalStatus.valueOf(raw.uppercase())
            else if (isPublished) EventApprovalStatus.PUBLISHED else EventApprovalStatus.DRAFT
        }.getOrDefault(if (isPublished) EventApprovalStatus.PUBLISHED else EventApprovalStatus.DRAFT)

        return Event(
            id = id,
            title = title,
            description = description,
            category = category,
            venue = venue,
            startAt = startAt,
            endAt = endAt,
            imageUrl = imageUrl,
            communityId = communityId,
            createdBy = createdBy,
            createdAt = createdAt,
            updatedAt = updatedAt,
            isPublished = isPublished,
            approvalStatus = approvalStatus,
            secondaryCategories = stringList("secondaryCategories"),
            tags = stringList("tags"),
            eventType = getString("eventType") ?: "Workshop",
            targetAudience = getString("targetAudience") ?: "All Students",
            department = getString("department") ?: "",
            eligibleYears = stringList("eligibleYears"),
            capacity = getLong("capacity")?.toInt(),
            registrationDeadline = toOptionalEpochMillis("registrationDeadline"),
            buildingName = getString("buildingName"),
            campusLocation = getString("campusLocation"),
            accessibilityInfo = getString("accessibilityInfo"),
            isTeamEvent = getBoolean("isTeamEvent") ?: false,
            minTeamSize = getLong("minTeamSize")?.toInt() ?: 1,
            maxTeamSize = getLong("maxTeamSize")?.toInt() ?: 4,
            certificatesEnabled = getBoolean("certificatesEnabled") ?: false,
            moderationNotes = getString("moderationNotes"),
            moderationFlags = stringList("moderationFlags"),
            aiSummary = getString("aiSummary"),
            aiSuggestedCategories = stringList("aiSuggestedCategories"),
            aiExtractedSkills = stringList("aiExtractedSkills"),
            reviewedBy = getString("reviewedBy"),
            reviewedAt = toOptionalEpochMillis("reviewedAt"),
            viewCount = getLong("viewCount") ?: 0L,
            confirmedRegistrationCount = getLong("confirmedRegistrationCount") ?: 0L,
            waitlistedRegistrationCount = getLong("waitlistedRegistrationCount") ?: 0L,
            isCancelled = getBoolean("isCancelled") ?: false,
            eventDate = getString("eventDate"),
            startTime = getString("startTime"),
            endTime = getString("endTime")
        )
    }

    fun DocumentSnapshot.toRegistration(eventId: String): Registration? {
        if (!exists()) return null
        val regEventId = getString("eventId") ?: eventId
        val registeredAt = toEpochMillis("registeredAt")
        val status = runCatching {
            RegistrationStatus.valueOf((getString("status") ?: "CONFIRMED").uppercase())
        }.getOrDefault(RegistrationStatus.CONFIRMED)
        return Registration(
            eventId = regEventId,
            registeredAt = registeredAt,
            status = status,
            ticketToken = getString("ticketToken") ?: "",
            attended = getBoolean("attended") ?: false,
            attendedAt = toOptionalEpochMillis("attendedAt"),
            checkedInBy = getString("checkedInBy"),
            waitlistPosition = getLong("waitlistPosition")?.toInt()
        )
    }

    fun DocumentSnapshot.toBookmark(eventId: String): Bookmark? {
        if (!exists()) return null
        val savedAt = toEpochMillis("savedAt")
        return Bookmark(eventId = eventId, savedAt = savedAt)
    }

    fun DocumentSnapshot.toVerificationRequest(id: String): OrganiserVerificationRequest? {
        if (!exists()) return null
        val status = runCatching {
            VerificationStatus.valueOf((getString("status") ?: "PENDING").uppercase())
        }.getOrDefault(VerificationStatus.PENDING)
        val orgType = runCatching {
            OrganisationType.valueOf((getString("organisationType") ?: "STUDENT_CLUB").uppercase())
        }.getOrDefault(OrganisationType.STUDENT_CLUB)
        return OrganiserVerificationRequest(
            id = id,
            organiserUid = getString("organiserUid") ?: id,
            communityId = getString("communityId") ?: id,
            fullName = getString("fullName") ?: "",
            universityEmail = getString("universityEmail") ?: "",
            universityIdNumber = getString("universityIdNumber") ?: "",
            department = getString("department") ?: "",
            organisationName = getString("organisationName") ?: "",
            organisationType = orgType,
            designation = getString("designation") ?: "",
            facultyCoordinatorName = getString("facultyCoordinatorName") ?: "",
            facultyCoordinatorEmail = getString("facultyCoordinatorEmail") ?: "",
            supportingDocumentUrl = getString("supportingDocumentUrl"),
            supportingDocumentName = getString("supportingDocumentName"),
            status = status,
            adminNotes = getString("adminNotes"),
            reviewedBy = getString("reviewedBy"),
            submittedAt = toOptionalEpochMillis("submittedAt") ?: System.currentTimeMillis(),
            reviewedAt = toOptionalEpochMillis("reviewedAt")
        )
    }

    fun DocumentSnapshot.toModerationReport(id: String): EventModerationReport? {
        if (!exists()) return null
        val reason = runCatching {
            ReportReason.valueOf((getString("reason") ?: "OTHER").uppercase())
        }.getOrDefault(ReportReason.OTHER)
        val status = runCatching {
            ReportStatus.valueOf((getString("status") ?: "OPEN").uppercase())
        }.getOrDefault(ReportStatus.OPEN)
        return EventModerationReport(
            id = id,
            eventId = getString("eventId") ?: return null,
            eventTitle = getString("eventTitle") ?: "",
            reportedBy = getString("reportedBy") ?: "",
            reporterName = getString("reporterName") ?: "Student",
            reason = reason,
            details = getString("details") ?: "",
            status = status,
            resolutionNote = getString("resolutionNote"),
            createdAt = toOptionalEpochMillis("createdAt") ?: System.currentTimeMillis(),
            resolvedAt = toOptionalEpochMillis("resolvedAt"),
            resolvedBy = getString("resolvedBy")
        )
    }

    fun DocumentSnapshot.toFeedback(id: String): EventFeedback? {
        if (!exists()) return null
        return EventFeedback(
            id = id,
            eventId = getString("eventId") ?: return null,
            studentId = getString("studentId") ?: return null,
            studentName = getString("studentName") ?: "Attendee",
            overallRating = getLong("overallRating")?.toInt() ?: 5,
            organisationRating = getLong("organisationRating")?.toInt() ?: 5,
            relevanceRating = getLong("relevanceRating")?.toInt() ?: 5,
            comment = getString("comment") ?: "",
            isReported = getBoolean("isReported") ?: false,
            reportReason = getString("reportReason"),
            isHidden = getBoolean("isHidden") ?: false,
            createdAt = toOptionalEpochMillis("createdAt") ?: System.currentTimeMillis()
        )
    }

    fun DocumentSnapshot.toCertificate(id: String): EventCertificate? {
        if (!exists()) return null
        return EventCertificate(
            id = id,
            eventId = getString("eventId") ?: return null,
            eventTitle = getString("eventTitle") ?: "",
            organisationName = getString("organisationName") ?: "",
            studentId = getString("studentId") ?: return null,
            studentName = getString("studentName") ?: "",
            certificateCode = getString("certificateCode") ?: "",
            issuedAt = toOptionalEpochMillis("issuedAt") ?: System.currentTimeMillis(),
            issuedBy = getString("issuedBy") ?: "",
            eventDate = toOptionalEpochMillis("eventDate") ?: System.currentTimeMillis()
        )
    }

    fun DocumentSnapshot.toTeam(id: String): EventTeam? {
        if (!exists()) return null
        return EventTeam(
            id = id,
            eventId = getString("eventId") ?: return null,
            name = getString("name") ?: "",
            description = getString("description") ?: "",
            leaderId = getString("leaderId") ?: return null,
            leaderName = getString("leaderName") ?: "",
            requiredSkills = stringList("requiredSkills"),
            preferredRoles = stringList("preferredRoles"),
            memberIds = stringList("memberIds"),
            memberNames = stringMap("memberNames"),
            maxSize = getLong("maxSize")?.toInt() ?: 4,
            pendingRequestUserIds = stringList("pendingRequestUserIds"),
            pendingRequestUserNames = stringMap("pendingRequestUserNames"),
            createdAt = toOptionalEpochMillis("createdAt") ?: System.currentTimeMillis()
        )
    }

    fun DocumentSnapshot.toAnnouncement(id: String): CampusAnnouncement? {
        if (!exists()) return null
        val priority = runCatching {
            AnnouncementPriority.valueOf((getString("priority") ?: "NORMAL").uppercase())
        }.getOrDefault(AnnouncementPriority.NORMAL)
        val target = runCatching {
            AnnouncementTarget.valueOf((getString("targetAudience") ?: "ENTIRE_UNIVERSITY").uppercase())
        }.getOrDefault(AnnouncementTarget.ENTIRE_UNIVERSITY)
        return CampusAnnouncement(
            id = id,
            title = getString("title") ?: return null,
            description = getString("description") ?: "",
            category = getString("category") ?: "Campus Notice",
            priority = priority,
            publishedAt = toOptionalEpochMillis("publishedAt") ?: System.currentTimeMillis(),
            expiresAt = toOptionalEpochMillis("expiresAt") ?: (System.currentTimeMillis() + 86_400_000L),
            targetAudience = target,
            targetValue = getString("targetValue") ?: "",
            createdBy = getString("createdBy") ?: ""
        )
    }

    fun DocumentSnapshot.toNotification(id: String): AppNotification? {
        if (!exists()) return null
        val type = runCatching {
            NotificationType.valueOf((getString("type") ?: "EVENT_REMINDER").uppercase())
        }.getOrDefault(NotificationType.EVENT_REMINDER)
        return AppNotification(
            id = id,
            userId = getString("userId") ?: return null,
            eventId = getString("eventId"),
            title = getString("title") ?: "",
            message = getString("message") ?: "",
            type = type,
            createdAt = toOptionalEpochMillis("createdAt") ?: System.currentTimeMillis(),
            isRead = getBoolean("isRead") ?: false
        )
    }
}
