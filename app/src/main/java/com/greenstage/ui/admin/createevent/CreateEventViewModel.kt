package com.greenstage.ui.admin.createevent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.greenstage.ai.EventAiService
import com.greenstage.ai.LocalSemanticAiService
import com.greenstage.data.model.Event
import com.greenstage.data.model.EventApprovalStatus
import com.greenstage.data.model.VerificationStatus
import com.greenstage.data.policy.IdCardGateResult
import com.greenstage.data.policy.IdCardPolicy
import com.greenstage.data.repository.CommunityRepository
import com.greenstage.data.repository.EventRepository
import com.greenstage.data.repository.IdCardImageRepository
import com.greenstage.data.repository.UserRepository
import com.greenstage.moderation.EventLegitimacyValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class CreateEventViewModel(
    private val eventRepository: EventRepository,
    private val communityRepository: CommunityRepository,
    private val aiService: EventAiService = LocalSemanticAiService(),
    private val userRepository: UserRepository? = null,
    private val idCardImageRepository: IdCardImageRepository? = null,
    private val demoMode: Boolean = IdCardPolicy.isDemoMode()
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreateEventUiState())
    val uiState: StateFlow<CreateEventUiState> = _uiState.asStateFlow()

    fun analyzeWithAi(title: String, description: String) {
        if (title.isBlank() && description.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Enter a title or description before running AI tagging.")
            return
        }
        _uiState.value = _uiState.value.copy(isAnalyzingAi = true, errorMessage = null)
        viewModelScope.launch {
            val analysis = aiService.analyzeEvent(title, description)
            _uiState.value = _uiState.value.copy(
                isAnalyzingAi = false,
                aiAnalysis = analysis
            )
        }
    }

    /**
     * Legacy signature preserved for existing tests and callers.
     */
    fun createEvent(
        title: String,
        description: String,
        category: String,
        venue: String,
        startAt: Long,
        endAt: Long,
        isPublished: Boolean
    ) {
        createEnhancedEvent(
            title = title,
            description = description,
            category = category,
            secondaryCategories = emptyList(),
            tags = emptyList(),
            eventType = "Workshop",
            targetAudience = "All Students",
            department = "",
            eligibleYears = emptyList(),
            venue = venue,
            buildingName = null,
            campusLocation = null,
            accessibilityInfo = null,
            capacity = null,
            registrationDeadline = null,
            startAt = startAt,
            endAt = endAt,
            isTeamEvent = false,
            minTeamSize = 1,
            maxTeamSize = 4,
            certificatesEnabled = false,
            submitForApproval = isPublished
        )
    }

    fun createEnhancedEvent(
        title: String,
        description: String,
        category: String,
        secondaryCategories: List<String>,
        tags: List<String>,
        eventType: String,
        targetAudience: String,
        department: String,
        eligibleYears: List<String>,
        venue: String,
        buildingName: String?,
        campusLocation: String?,
        accessibilityInfo: String?,
        capacity: Int?,
        registrationDeadline: Long?,
        startAt: Long,
        endAt: Long,
        isTeamEvent: Boolean,
        minTeamSize: Int,
        maxTeamSize: Int,
        certificatesEnabled: Boolean,
        submitForApproval: Boolean,
        imageUrl: String? = null
    ) {
        if (title.isBlank() || description.isBlank() || category.isBlank() || venue.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "All text fields are required.")
            return
        }
        if (endAt <= startAt) {
            _uiState.value = _uiState.value.copy(errorMessage = "End time must be after start time.")
            return
        }

        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)

        viewModelScope.launch {
            val communityResult = communityRepository.getOwnedCommunity()
            if (communityResult.isFailure) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = communityResult.exceptionOrNull()?.message ?: "Failed to get owned community."
                )
                return@launch
            }

            val community = communityResult.getOrThrow()
            val user = userRepository?.getCurrentUser()?.getOrNull()
            val verStatus = user?.verificationStatus ?: community.verificationStatus

            if (verStatus == VerificationStatus.SUSPENDED) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Your organiser account is suspended and cannot create events.",
                    requiresIdCardUpload = false
                )
                return@launch
            }

            val hasLocalIdCard = if (user != null && idCardImageRepository != null) {
                idCardImageRepository.hasReadableIdCard(user.id, user.idCardImageReference)
            } else {
                false
            }
            val idGate = IdCardPolicy.checkOrganiserEventAction(
                user = user,
                hasReadableLocalImage = hasLocalIdCard,
                demoMode = demoMode
            )
            if (idGate is IdCardGateResult.Blocked) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = idGate.message,
                    requiresIdCardUpload = true
                )
                return@launch
            }

            val now = System.currentTimeMillis()
            val aiAnalysis = _uiState.value.aiAnalysis
            // Submit as SUBMITTED + isPublished = false so events enter the University Admin
            // Event Moderation -> Approvals queue before appearing on the student feed.
            val approvalStatus = if (submitForApproval) EventApprovalStatus.SUBMITTED else EventApprovalStatus.DRAFT

            val event = Event(
                id = UUID.randomUUID().toString(),
                title = title.trim(),
                description = description.trim(),
                category = category.trim(),
                venue = venue.trim(),
                startAt = startAt,
                endAt = endAt,
                imageUrl = sanitizeEventImageUrl(imageUrl),
                communityId = community.id,
                createdBy = community.createdBy,
                createdAt = now,
                updatedAt = now,
                isPublished = false,
                approvalStatus = approvalStatus,
                secondaryCategories = secondaryCategories,
                tags = tags,
                eventType = eventType,
                targetAudience = targetAudience,
                department = department,
                eligibleYears = eligibleYears,
                capacity = capacity,
                registrationDeadline = registrationDeadline,
                buildingName = buildingName?.trim()?.ifBlank { null },
                campusLocation = campusLocation?.trim()?.ifBlank { null },
                accessibilityInfo = accessibilityInfo?.trim()?.ifBlank { null },
                isTeamEvent = isTeamEvent,
                minTeamSize = minTeamSize,
                maxTeamSize = maxTeamSize,
                certificatesEnabled = certificatesEnabled,
                aiSummary = aiAnalysis?.summary,
                aiSuggestedCategories = aiAnalysis?.let { listOf(it.suggestedPrimaryCategory) + it.suggestedSecondaryCategories } ?: emptyList(),
                aiExtractedSkills = aiAnalysis?.extractedSkills ?: emptyList(),
                eventDate = com.greenstage.data.model.EventScheduleHelper.extractLocalDate(
                    Event(id = "", title = "", description = "", category = "", venue = "", startAt = startAt, endAt = endAt, imageUrl = null, communityId = "", createdBy = "", createdAt = now, updatedAt = now, isPublished = false)
                )?.let { com.greenstage.data.model.EventScheduleHelper.toEventDateString(it) },
                startTime = com.greenstage.data.model.EventScheduleHelper.extractStartTime(
                    Event(id = "", title = "", description = "", category = "", venue = "", startAt = startAt, endAt = endAt, imageUrl = null, communityId = "", createdBy = "", createdAt = now, updatedAt = now, isPublished = false)
                )?.let { com.greenstage.data.model.EventScheduleHelper.toTime24String(it) },
                endTime = com.greenstage.data.model.EventScheduleHelper.extractEndTime(
                    Event(id = "", title = "", description = "", category = "", venue = "", startAt = startAt, endAt = endAt, imageUrl = null, communityId = "", createdBy = "", createdAt = now, updatedAt = now, isPublished = false)
                )?.let { com.greenstage.data.model.EventScheduleHelper.toTime24String(it) }
            )

            val existing = eventRepository.getOwnedCommunityEvents().getOrDefault(emptyList())
            // TEMPORARY PRESENTATION DEMO BYPASS — REMOVE BEFORE RELEASE
            val effectiveVerificationForValidation = if (
                com.greenstage.data.policy.DemoBypassConfig.isDemoOrganiserAllowlisted(user?.id, demoMode)
            ) {
                VerificationStatus.VERIFIED
            } else {
                verStatus
            }
            val legitimacy = EventLegitimacyValidator.validate(
                event = event,
                organiserVerificationStatus = effectiveVerificationForValidation,
                existingEvents = existing,
                nowMillis = if (startAt > 1_000_000_000_000L) now else 0L
            )
            val flaggedEvent = event.copy(moderationFlags = legitimacy.allFlags)

            val result = eventRepository.createEvent(flaggedEvent)
            if (result.isFailure) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = result.exceptionOrNull()?.message ?: "Failed to create event."
                )
            } else {
                _uiState.value = CreateEventUiState(
                    isSuccess = true,
                    moderationWarnings = legitimacy.warnings
                )
            }
        }
    }

    fun resetState() {
        _uiState.value = CreateEventUiState()
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    companion object {
        /**
         * Accepts only valid public HTTP/HTTPS image URLs and rejects app deep-link / share URLs
         * (e.g. `greenstage://`) so event banners remain isolated per event.
         */
        fun sanitizeEventImageUrl(raw: String?): String? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isBlank()) return null
            val lower = trimmed.lowercase()
            if (!lower.startsWith("https://") && !lower.startsWith("http://")) {
                return null
            }
            if (lower.contains("greenstage://") || lower.contains("greenstage.app")) {
                return null
            }
            return trimmed
        }
    }

    class Factory(
        private val eventRepository: EventRepository,
        private val communityRepository: CommunityRepository,
        private val aiService: EventAiService = LocalSemanticAiService(),
        private val userRepository: UserRepository? = null,
        private val idCardImageRepository: IdCardImageRepository? = null,
        private val demoMode: Boolean = IdCardPolicy.isDemoMode()
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(CreateEventViewModel::class.java)) {
                return CreateEventViewModel(
                    eventRepository = eventRepository,
                    communityRepository = communityRepository,
                    aiService = aiService,
                    userRepository = userRepository,
                    idCardImageRepository = idCardImageRepository,
                    demoMode = demoMode
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
