package com.greenstage.ui.universityadmin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.greenstage.ai.AiModerationAssessment
import com.greenstage.ai.EventAiService
import com.greenstage.data.model.AnnouncementPriority
import com.greenstage.data.model.AnnouncementTarget
import com.greenstage.data.model.CampusAnnouncement
import com.greenstage.data.model.Event
import com.greenstage.data.model.EventApprovalStatus
import com.greenstage.data.model.EventFeedback
import com.greenstage.data.model.EventModerationReport
import com.greenstage.data.model.OrganiserVerificationRequest
import com.greenstage.data.model.ReportStatus
import com.greenstage.data.model.UniversityStats
import com.greenstage.data.model.User
import com.greenstage.data.model.VerificationStatus
import com.greenstage.data.repository.AnnouncementRepository
import com.greenstage.data.repository.AuthRepository
import com.greenstage.data.repository.EventRepository
import com.greenstage.data.repository.FeedbackRepository
import com.greenstage.data.repository.ModerationRepository
import com.greenstage.data.repository.UserRepository
import com.greenstage.data.repository.VerificationRepository
import com.greenstage.moderation.EventLegitimacyValidator
import com.greenstage.moderation.LegitimacyCheckResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ModerationEventItem(
    val event: Event,
    val legitimacy: LegitimacyCheckResult,
    val aiAssessment: AiModerationAssessment
)

sealed interface UniversityAdminUiState {
    data object Loading : UniversityAdminUiState
    data class Success(
        val adminUser: User,
        val stats: UniversityStats,
        val verifications: List<OrganiserVerificationRequest>,
        val moderationEvents: List<ModerationEventItem>,
        val reports: List<EventModerationReport>,
        val reportedFeedback: List<EventFeedback>,
        val announcements: List<CampusAnnouncement>,
        val actionMessage: String? = null,
        val actionError: String? = null
    ) : UniversityAdminUiState
    data class Error(val message: String) : UniversityAdminUiState
}

class UniversityAdminViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val verificationRepository: VerificationRepository,
    private val eventRepository: EventRepository,
    private val moderationRepository: ModerationRepository,
    private val feedbackRepository: FeedbackRepository,
    private val announcementRepository: AnnouncementRepository,
    private val aiService: EventAiService
) : ViewModel() {

    private val _uiState = MutableStateFlow<UniversityAdminUiState>(UniversityAdminUiState.Loading)
    val uiState: StateFlow<UniversityAdminUiState> = _uiState.asStateFlow()

    init {
        loadAll()
    }

    fun loadAll(actionMessage: String? = null, actionError: String? = null) {
        if (_uiState.value !is UniversityAdminUiState.Success) {
            _uiState.value = UniversityAdminUiState.Loading
        }
        viewModelScope.launch {
            val userRes = userRepository.getCurrentUser()
            if (userRes.isFailure) {
                _uiState.value = UniversityAdminUiState.Error(
                    userRes.exceptionOrNull()?.message ?: "Failed to load admin profile."
                )
                return@launch
            }
            val user = userRes.getOrThrow()
            val stats = verificationRepository.getUniversityStats().getOrDefault(UniversityStats())
            val verifications = verificationRepository.getAllVerificationRequests().getOrDefault(emptyList())
            val allEvents = eventRepository.getAllEventsForAdmin().getOrDefault(emptyList())
            val reports = moderationRepository.getAllReports().getOrDefault(emptyList())
            val reportedFb = feedbackRepository.getReportedFeedback().getOrDefault(emptyList())
            val announcements = announcementRepository.getAllAnnouncements().getOrDefault(emptyList())

            val statusByOrg = verifications.associate { it.organiserUid to it.status }
            val reviewCandidates = allEvents.filter {
                it.approvalStatus == EventApprovalStatus.SUBMITTED ||
                    it.approvalStatus == EventApprovalStatus.UNDER_REVIEW ||
                    it.approvalStatus == EventApprovalStatus.NEEDS_CHANGES ||
                    it.approvalStatus == EventApprovalStatus.APPROVED
            }
            val moderationItems = reviewCandidates.map { ev ->
                // TEMPORARY PRESENTATION DEMO BYPASS — REMOVE BEFORE RELEASE
                val orgStatus = if (com.greenstage.data.policy.DemoBypassConfig.isDemoOrganiserAllowlisted(ev.createdBy)) {
                    VerificationStatus.VERIFIED
                } else {
                    statusByOrg[ev.createdBy] ?: VerificationStatus.PENDING
                }
                val deterministic = EventLegitimacyValidator.validate(ev, orgStatus, allEvents)
                val aiMod = aiService.assessModeration(ev, allEvents)
                ModerationEventItem(ev, deterministic, aiMod)
            }

            _uiState.value = UniversityAdminUiState.Success(
                adminUser = user,
                stats = stats,
                verifications = verifications,
                moderationEvents = moderationItems,
                reports = reports,
                reportedFeedback = reportedFb,
                announcements = announcements,
                actionMessage = actionMessage,
                actionError = actionError
            )
        }
    }

    fun approveOrganiser(uid: String, notes: String?) {
        viewModelScope.launch {
            verificationRepository.approveOrganiser(uid, notes).fold(
                onSuccess = { loadAll(actionMessage = "Organiser approved.") },
                onFailure = { loadAll(actionError = it.message) }
            )
        }
    }

    fun rejectOrganiser(uid: String, reason: String) {
        viewModelScope.launch {
            verificationRepository.rejectOrganiser(uid, reason).fold(
                onSuccess = { loadAll(actionMessage = "Organiser rejected.") },
                onFailure = { loadAll(actionError = it.message) }
            )
        }
    }

    fun suspendOrganiser(uid: String, reason: String) {
        viewModelScope.launch {
            verificationRepository.suspendOrganiser(uid, reason).fold(
                onSuccess = { loadAll(actionMessage = "Organiser suspended.") },
                onFailure = { loadAll(actionError = it.message) }
            )
        }
    }

    fun reinstateOrganiser(uid: String) {
        viewModelScope.launch {
            verificationRepository.reinstateOrganiser(uid).fold(
                onSuccess = { loadAll(actionMessage = "Organiser reinstated.") },
                onFailure = { loadAll(actionError = it.message) }
            )
        }
    }

    fun approveAndPublishEvent(eventId: String, notes: String? = null) {
        viewModelScope.launch {
            eventRepository.updateApprovalStatus(
                eventId = eventId,
                status = EventApprovalStatus.APPROVED,
                notes = notes,
                publishImmediately = true
            ).fold(
                onSuccess = { loadAll(actionMessage = "Event approved and published to campus feed.") },
                onFailure = { loadAll(actionError = it.message) }
            )
        }
    }

    fun requestEventChanges(eventId: String, notes: String) {
        viewModelScope.launch {
            eventRepository.updateApprovalStatus(
                eventId = eventId,
                status = EventApprovalStatus.NEEDS_CHANGES,
                notes = notes,
                publishImmediately = false
            ).fold(
                onSuccess = { loadAll(actionMessage = "Requested changes from organiser.") },
                onFailure = { loadAll(actionError = it.message) }
            )
        }
    }

    fun rejectEvent(eventId: String, reason: String) {
        viewModelScope.launch {
            eventRepository.updateApprovalStatus(
                eventId = eventId,
                status = EventApprovalStatus.REJECTED,
                notes = reason,
                publishImmediately = false
            ).fold(
                onSuccess = { loadAll(actionMessage = "Event rejected.") },
                onFailure = { loadAll(actionError = it.message) }
            )
        }
    }

    fun resolveReport(reportId: String, status: ReportStatus, note: String, cancelEventId: String? = null) {
        viewModelScope.launch {
            if (cancelEventId != null) {
                eventRepository.cancelEvent(cancelEventId, note)
            }
            moderationRepository.resolveReport(reportId, status, note).fold(
                onSuccess = { loadAll(actionMessage = "Report updated to ${status.label}.") },
                onFailure = { loadAll(actionError = it.message) }
            )
        }
    }

    fun moderateFeedback(feedbackId: String, hide: Boolean) {
        viewModelScope.launch {
            feedbackRepository.moderateFeedback(feedbackId, hide).fold(
                onSuccess = { loadAll(actionMessage = if (hide) "Feedback hidden." else "Feedback kept.") },
                onFailure = { loadAll(actionError = it.message) }
            )
        }
    }

    fun createAnnouncement(
        title: String,
        description: String,
        category: String,
        priority: AnnouncementPriority,
        daysValid: Int,
        targetAudience: AnnouncementTarget,
        targetValue: String
    ) {
        viewModelScope.launch {
            val expiresAt = System.currentTimeMillis() + (daysValid.coerceIn(1, 90) * 86_400_000L)
            announcementRepository.createAnnouncement(
                title = title,
                description = description,
                category = category,
                priority = priority,
                expiresAt = expiresAt,
                targetAudience = targetAudience,
                targetValue = targetValue
            ).fold(
                onSuccess = { loadAll(actionMessage = "Campus announcement published.") },
                onFailure = { loadAll(actionError = it.message) }
            )
        }
    }

    fun deleteAnnouncement(id: String) {
        viewModelScope.launch {
            announcementRepository.deleteAnnouncement(id).fold(
                onSuccess = { loadAll(actionMessage = "Announcement removed.") },
                onFailure = { loadAll(actionError = it.message) }
            )
        }
    }

    fun seedDemoEvents() {
        val adminUser = (_uiState.value as? UniversityAdminUiState.Success)?.adminUser ?: return
        viewModelScope.launch {
            val report = com.greenstage.data.seed.DemoEventSeeder.seedIfMissing(
                eventRepository = eventRepository,
                currentUser = adminUser
            )
            val summary = "Demo seed complete: ${report.createdCount} created, ${report.skippedExistingCount} already present" +
                if (report.failedCount > 0) ", ${report.failedCount} failed." else "."
            loadAll(actionMessage = summary)
        }
    }

    fun logout() {
        viewModelScope.launch { authRepository.logout() }
    }

    class Factory(
        private val authRepository: AuthRepository,
        private val userRepository: UserRepository,
        private val verificationRepository: VerificationRepository,
        private val eventRepository: EventRepository,
        private val moderationRepository: ModerationRepository,
        private val feedbackRepository: FeedbackRepository,
        private val announcementRepository: AnnouncementRepository,
        private val aiService: EventAiService
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return UniversityAdminViewModel(
                authRepository,
                userRepository,
                verificationRepository,
                eventRepository,
                moderationRepository,
                feedbackRepository,
                announcementRepository,
                aiService
            ) as T
        }
    }
}
