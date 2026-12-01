package com.greenstage.ui.events

import com.greenstage.data.model.Community
import com.greenstage.data.model.Event
import com.greenstage.data.model.EventCertificate
import com.greenstage.data.model.EventFeedback
import com.greenstage.data.model.FeedbackSummary
import com.greenstage.data.model.ParticipantInfo
import com.greenstage.data.model.Registration

sealed interface EventUiState {
    data object Loading : EventUiState
    data class Success(
        val event: Event,
        val isRegistered: Boolean = false,
        val isBookmarked: Boolean = false,
        val registrationCount: Long = 0L,
        val participants: List<ParticipantInfo> = emptyList(),
        val isActionLoading: Boolean = false,
        val actionError: String? = null,
        val community: Community? = null,
        val studentRegistration: Registration? = null,
        val confirmedCount: Long = 0L,
        val feedbackList: List<EventFeedback> = emptyList(),
        val feedbackSummary: FeedbackSummary = FeedbackSummary(),
        val hasSubmittedFeedback: Boolean = false,
        val studentCertificate: EventCertificate? = null,
        val currentUserId: String = "",
        val actionSuccess: String? = null,
        val requiresIdCardUpload: Boolean = false
    ) : EventUiState
    data class Error(val message: String) : EventUiState
}
