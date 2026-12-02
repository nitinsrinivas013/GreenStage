package com.greenstage.ui.events

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.greenstage.data.model.FeedbackSummary
import com.greenstage.data.model.ReportReason
import com.greenstage.data.policy.IdCardGateResult
import com.greenstage.data.policy.IdCardPolicy
import com.greenstage.data.repository.BookmarkRepository
import com.greenstage.data.repository.CertificateRepository
import com.greenstage.data.repository.CommunityRepository
import com.greenstage.data.repository.EventRepository
import com.greenstage.data.repository.FeedbackRepository
import com.greenstage.data.repository.IdCardImageRepository
import com.greenstage.data.repository.ModerationRepository
import com.greenstage.data.repository.RegistrationRepository
import com.greenstage.data.repository.UserRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class EventViewModel(
    private val eventRepository: EventRepository,
    private val registrationRepository: RegistrationRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val userRepository: UserRepository? = null,
    private val communityRepository: CommunityRepository? = null,
    private val feedbackRepository: FeedbackRepository? = null,
    private val certificateRepository: CertificateRepository? = null,
    private val moderationRepository: ModerationRepository? = null,
    private val idCardImageRepository: IdCardImageRepository? = null,
    private val demoMode: Boolean = IdCardPolicy.isDemoMode()
) : ViewModel() {

    private val _uiState = MutableStateFlow<EventUiState>(EventUiState.Loading)
    val uiState: StateFlow<EventUiState> = _uiState.asStateFlow()

    private var registrationObserverJob: kotlinx.coroutines.Job? = null

    fun loadEvent(eventId: String, recordView: Boolean = true) {
        if (_uiState.value !is EventUiState.Success) {
            _uiState.value = EventUiState.Loading
        }
        viewModelScope.launch {
            val eventResult = eventRepository.getEvent(eventId)
            if (eventResult.isFailure) {
                _uiState.value = EventUiState.Error(
                    eventResult.exceptionOrNull()?.message ?: "Failed to load event details."
                )
                return@launch
            }
            val event = eventResult.getOrThrow()
            if (recordView && event.isPublished) {
                eventRepository.incrementEventView(eventId)
            }

            val isRegisteredDeferred = async { registrationRepository.isRegistered(eventId).getOrDefault(false) }
            val isBookmarkedDeferred = async { bookmarkRepository.isBookmarked(eventId).getOrDefault(false) }
            val countDeferred = async { registrationRepository.getRegistrationCount(eventId).getOrDefault(0L) }
            val participantsDeferred = async { registrationRepository.getEventParticipants(eventId).getOrDefault(emptyList()) }
            val regDeferred = async { registrationRepository.getRegistrationForEvent(eventId).getOrNull() }
            val confirmedDeferred = async { registrationRepository.getConfirmedRegistrationCountPublic(eventId).getOrDefault(0L) }
            val commDeferred = async { communityRepository?.getCommunityById(event.communityId)?.getOrNull() }
            val feedbackDeferred = async { feedbackRepository?.getFeedbackForEvent(eventId)?.getOrDefault(emptyList()) ?: emptyList() }
            val summaryDeferred = async { feedbackRepository?.getFeedbackSummary(eventId)?.getOrDefault(FeedbackSummary()) ?: FeedbackSummary() }
            val hasFbDeferred = async { feedbackRepository?.hasUserSubmittedFeedback(eventId)?.getOrDefault(false) ?: false }
            val certDeferred = async { certificateRepository?.getStudentCertificateForEvent(eventId)?.getOrNull() }
            val userDeferred = async { userRepository?.getCurrentUser()?.getOrNull()?.id ?: "" }

            _uiState.value = EventUiState.Success(
                event = event,
                isRegistered = isRegisteredDeferred.await(),
                isBookmarked = isBookmarkedDeferred.await(),
                registrationCount = countDeferred.await(),
                participants = participantsDeferred.await(),
                community = commDeferred.await(),
                studentRegistration = regDeferred.await(),
                confirmedCount = confirmedDeferred.await(),
                feedbackList = feedbackDeferred.await(),
                feedbackSummary = summaryDeferred.await(),
                hasSubmittedFeedback = hasFbDeferred.await(),
                studentCertificate = certDeferred.await(),
                currentUserId = userDeferred.await()
            )

            registrationObserverJob?.cancel()
            registrationObserverJob = viewModelScope.launch {
                registrationRepository.observeRegistrationForEvent(eventId).collect { latestReg ->
                    val current = _uiState.value as? EventUiState.Success ?: return@collect
                    if (current.event.id == eventId) {
                        _uiState.value = current.copy(
                            studentRegistration = latestReg,
                            isRegistered = latestReg != null &&
                                latestReg.status != com.greenstage.data.model.RegistrationStatus.CANCELLED
                        )
                    }
                }
            }
        }
    }

    fun registerForEvent(eventId: String) {
        val currentState = _uiState.value as? EventUiState.Success ?: return
        _uiState.value = currentState.copy(
            isActionLoading = true,
            actionError = null,
            actionSuccess = null,
            requiresIdCardUpload = false
        )
        viewModelScope.launch {
            if (!demoMode) {
                val user = userRepository?.getCurrentUser()?.getOrNull()
                val hasLocal = if (user != null && idCardImageRepository != null) {
                    idCardImageRepository.hasReadableIdCard(user.id, user.idCardImageReference)
                } else {
                    false
                }
                val gate = IdCardPolicy.checkStudentRegistration(
                    user = user,
                    hasReadableLocalImage = hasLocal,
                    demoMode = false
                )
                if (gate is IdCardGateResult.Blocked) {
                    _uiState.value = currentState.copy(
                        isActionLoading = false,
                        actionError = gate.message,
                        requiresIdCardUpload = true
                    )
                    return@launch
                }
            }
            val result = registrationRepository.registerForEvent(eventId)
            if (result.isSuccess) {
                val countResult = registrationRepository.getRegistrationCount(eventId)
                val reg = registrationRepository.getRegistrationForEvent(eventId).getOrNull()
                val confirmed = registrationRepository.getConfirmedRegistrationCountPublic(eventId).getOrDefault(currentState.confirmedCount + 1)
                _uiState.value = currentState.copy(
                    isRegistered = true,
                    registrationCount = countResult.getOrDefault(currentState.registrationCount + 1),
                    confirmedCount = confirmed,
                    studentRegistration = reg,
                    isActionLoading = false,
                    actionSuccess = if (reg?.status?.name == "WAITLISTED") "Added to waitlist (#${reg.waitlistPosition ?: 1})." else "Registered! Your QR ticket is ready."
                )
            } else {
                _uiState.value = currentState.copy(
                    isActionLoading = false,
                    actionError = result.exceptionOrNull()?.message ?: "Failed to register."
                )
            }
        }
    }

    fun cancelRegistration(eventId: String) {
        val currentState = _uiState.value as? EventUiState.Success ?: return
        _uiState.value = currentState.copy(isActionLoading = true, actionError = null, actionSuccess = null)
        viewModelScope.launch {
            val result = registrationRepository.cancelRegistration(eventId)
            if (result.isSuccess) {
                val countResult = registrationRepository.getRegistrationCount(eventId)
                val confirmed = registrationRepository.getConfirmedRegistrationCountPublic(eventId).getOrDefault(maxOf(0L, currentState.confirmedCount - 1))
                _uiState.value = currentState.copy(
                    isRegistered = false,
                    registrationCount = countResult.getOrDefault(maxOf(0L, currentState.registrationCount - 1)),
                    confirmedCount = confirmed,
                    studentRegistration = null,
                    isActionLoading = false,
                    actionSuccess = "Registration cancelled."
                )
            } else {
                _uiState.value = currentState.copy(
                    isActionLoading = false,
                    actionError = result.exceptionOrNull()?.message ?: "Failed to cancel registration."
                )
            }
        }
    }

    fun addBookmark(eventId: String) {
        val currentState = _uiState.value as? EventUiState.Success ?: return
        _uiState.value = currentState.copy(isActionLoading = true, actionError = null)
        viewModelScope.launch {
            val result = bookmarkRepository.addBookmark(eventId)
            if (result.isSuccess) {
                _uiState.value = currentState.copy(
                    isBookmarked = true,
                    isActionLoading = false
                )
            } else {
                _uiState.value = currentState.copy(
                    isActionLoading = false,
                    actionError = result.exceptionOrNull()?.message ?: "Failed to bookmark."
                )
            }
        }
    }

    fun removeBookmark(eventId: String) {
        val currentState = _uiState.value as? EventUiState.Success ?: return
        _uiState.value = currentState.copy(isActionLoading = true, actionError = null)
        viewModelScope.launch {
            val result = bookmarkRepository.removeBookmark(eventId)
            if (result.isSuccess) {
                _uiState.value = currentState.copy(
                    isBookmarked = false,
                    isActionLoading = false
                )
            } else {
                _uiState.value = currentState.copy(
                    isActionLoading = false,
                    actionError = result.exceptionOrNull()?.message ?: "Failed to remove bookmark."
                )
            }
        }
    }

    fun reportEvent(eventId: String, reason: ReportReason, details: String) {
        val currentState = _uiState.value as? EventUiState.Success ?: return
        val repo = moderationRepository ?: return
        viewModelScope.launch {
            repo.reportEvent(eventId, reason, details).fold(
                onSuccess = {
                    _uiState.value = currentState.copy(actionSuccess = "Report submitted to University Admins.")
                },
                onFailure = {
                    _uiState.value = currentState.copy(actionError = it.message ?: "Failed to submit report.")
                }
            )
        }
    }

    fun submitFeedback(
        eventId: String,
        overallRating: Int,
        organisationRating: Int,
        relevanceRating: Int,
        comment: String
    ) {
        val currentState = _uiState.value as? EventUiState.Success ?: return
        val repo = feedbackRepository ?: return
        _uiState.value = currentState.copy(isActionLoading = true, actionError = null)
        viewModelScope.launch {
            repo.submitFeedback(eventId, overallRating, organisationRating, relevanceRating, comment).fold(
                onSuccess = {
                    loadEvent(eventId, recordView = false)
                },
                onFailure = {
                    _uiState.value = currentState.copy(
                        isActionLoading = false,
                        actionError = it.message ?: "Failed to submit feedback."
                    )
                }
            )
        }
    }

    fun reportFeedback(eventId: String, feedbackId: String, reason: String) {
        val currentState = _uiState.value as? EventUiState.Success ?: return
        val repo = feedbackRepository ?: return
        viewModelScope.launch {
            repo.reportFeedback(feedbackId, reason).fold(
                onSuccess = { _uiState.value = currentState.copy(actionSuccess = "Feedback flagged for Admin review.") },
                onFailure = { _uiState.value = currentState.copy(actionError = it.message) }
            )
        }
    }

    fun submitEventForApproval(eventId: String) {
        val currentState = _uiState.value as? EventUiState.Success ?: return
        viewModelScope.launch {
            eventRepository.submitForApproval(eventId).fold(
                onSuccess = {
                    loadEvent(eventId, recordView = false)
                },
                onFailure = {
                    _uiState.value = currentState.copy(actionError = it.message)
                }
            )
        }
    }

    fun cancelEvent(eventId: String, reason: String) {
        val currentState = _uiState.value as? EventUiState.Success ?: return
        viewModelScope.launch {
            eventRepository.cancelEvent(eventId, reason).fold(
                onSuccess = { loadEvent(eventId, recordView = false) },
                onFailure = { _uiState.value = currentState.copy(actionError = it.message) }
            )
        }
    }

    fun issueAllCertificates(eventId: String) {
        val currentState = _uiState.value as? EventUiState.Success ?: return
        val repo = certificateRepository ?: return
        viewModelScope.launch {
            repo.issueCertificatesToAllAttendees(eventId).fold(
                onSuccess = { count ->
                    _uiState.value = currentState.copy(actionSuccess = "Issued $count certificate(s) to verified attendees.")
                },
                onFailure = {
                    _uiState.value = currentState.copy(actionError = it.message ?: "Failed to issue certificates.")
                }
            )
        }
    }

    class Factory(
        private val eventRepository: EventRepository,
        private val registrationRepository: RegistrationRepository,
        private val bookmarkRepository: BookmarkRepository,
        private val userRepository: UserRepository? = null,
        private val communityRepository: CommunityRepository? = null,
        private val feedbackRepository: FeedbackRepository? = null,
        private val certificateRepository: CertificateRepository? = null,
        private val moderationRepository: ModerationRepository? = null,
        private val idCardImageRepository: IdCardImageRepository? = null,
        private val demoMode: Boolean = IdCardPolicy.isDemoMode()
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(EventViewModel::class.java)) {
                return EventViewModel(
                    eventRepository,
                    registrationRepository,
                    bookmarkRepository,
                    userRepository,
                    communityRepository,
                    feedbackRepository,
                    certificateRepository,
                    moderationRepository,
                    idCardImageRepository,
                    demoMode
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
