package com.greenstage.ui.organiser.verification

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.greenstage.data.model.Community
import com.greenstage.data.model.OrganisationType
import com.greenstage.data.model.OrganiserVerificationRequest
import com.greenstage.data.model.User
import com.greenstage.data.repository.CommunityRepository
import com.greenstage.data.repository.UserRepository
import com.greenstage.data.repository.VerificationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface OrganiserVerificationUiState {
    data object Loading : OrganiserVerificationUiState
    data class Ready(
        val user: User,
        val community: Community,
        val existingRequest: OrganiserVerificationRequest?,
        val isSubmitting: Boolean = false,
        val errorMessage: String? = null,
        val successMessage: String? = null
    ) : OrganiserVerificationUiState
    data class Error(val message: String) : OrganiserVerificationUiState
}

class OrganiserVerificationViewModel(
    private val userRepository: UserRepository,
    private val communityRepository: CommunityRepository,
    private val verificationRepository: VerificationRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<OrganiserVerificationUiState>(OrganiserVerificationUiState.Loading)
    val uiState: StateFlow<OrganiserVerificationUiState> = _uiState.asStateFlow()

    init {
        loadVerificationState()
    }

    fun loadVerificationState() {
        _uiState.value = OrganiserVerificationUiState.Loading
        viewModelScope.launch {
            val userRes = userRepository.getCurrentUser()
            val commRes = communityRepository.getOwnedCommunity()
            val reqRes = verificationRepository.getMyVerificationRequest()

            if (userRes.isFailure || commRes.isFailure) {
                _uiState.value = OrganiserVerificationUiState.Error(
                    userRes.exceptionOrNull()?.message
                        ?: commRes.exceptionOrNull()?.message
                        ?: "Failed to load verification details."
                )
                return@launch
            }

            _uiState.value = OrganiserVerificationUiState.Ready(
                user = userRes.getOrThrow(),
                community = commRes.getOrThrow(),
                existingRequest = reqRes.getOrNull()
            )
        }
    }

    fun submitVerification(
        fullName: String,
        universityEmail: String,
        universityIdNumber: String,
        department: String,
        organisationName: String,
        organisationType: OrganisationType,
        designation: String,
        facultyCoordinatorName: String,
        facultyCoordinatorEmail: String,
        supportingDocumentUri: Uri?,
        supportingDocumentName: String?
    ) {
        val current = _uiState.value as? OrganiserVerificationUiState.Ready ?: return
        _uiState.value = current.copy(isSubmitting = true, errorMessage = null, successMessage = null)

        viewModelScope.launch {
            val request = OrganiserVerificationRequest(
                id = current.user.id,
                organiserUid = current.user.id,
                communityId = current.community.id,
                fullName = fullName,
                universityEmail = universityEmail,
                universityIdNumber = universityIdNumber,
                department = department,
                organisationName = organisationName,
                organisationType = organisationType,
                designation = designation,
                facultyCoordinatorName = facultyCoordinatorName,
                facultyCoordinatorEmail = facultyCoordinatorEmail,
                supportingDocumentUrl = current.existingRequest?.supportingDocumentUrl,
                supportingDocumentName = supportingDocumentName ?: current.existingRequest?.supportingDocumentName,
                submittedAt = System.currentTimeMillis()
            )

            val result = verificationRepository.submitVerificationRequest(request, supportingDocumentUri)
            result.fold(
                onSuccess = { saved ->
                    _uiState.value = current.copy(
                        existingRequest = saved,
                        isSubmitting = false,
                        successMessage = "Verification request submitted for University Admin review."
                    )
                },
                onFailure = { err ->
                    _uiState.value = current.copy(
                        isSubmitting = false,
                        errorMessage = err.message ?: "Failed to submit verification request."
                    )
                }
            )
        }
    }

    class Factory(
        private val userRepository: UserRepository,
        private val communityRepository: CommunityRepository,
        private val verificationRepository: VerificationRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OrganiserVerificationViewModel(userRepository, communityRepository, verificationRepository) as T
        }
    }
}
